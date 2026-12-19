import Foundation
import UIKit
import UserNotifications

extension Notification.Name {
    static let roomActivityArrived = Notification.Name("roomActivityArrived")
}

enum SharedActivityNotificationService {
    private static let registrar = DeviceRegistrar()
    static let deviceTokenKey = "notifications.shared.apnsToken"
    static var isSandbox: Bool {
        #if DEBUG
        let debugBuild = true
        #else
        let debugBuild = false
        #endif
        return resolveIsSandbox(
            infoValue: Bundle.main.object(forInfoDictionaryKey: "OneDayAPNsEnvironment") as? String,
            isDebugBuild: debugBuild)
    }

    static func resolveIsSandbox(infoValue: String?, isDebugBuild: Bool) -> Bool {
        switch infoValue?.trimmingCharacters(in: .whitespacesAndNewlines).lowercased() {
        case "development", "sandbox":
            return true
        case "production":
            return false
        default:
            return isDebugBuild
        }
    }
    private static var isRunningTests: Bool {
        ProcessInfo.processInfo.environment["XCTestConfigurationFilePath"] != nil
    }

    enum ActivityKind: String, CaseIterable, Codable {
        case clip
        case comment
        case reaction
        case poke
        case everyone
    }

    struct AlertCopy: Codable, Equatable, Sendable {
        let format: String
        let args: [String]
    }

    struct RoomRegistration: Codable, Equatable, Sendable {
        let code: String
        let title: String
    }

    struct DeviceRegistration: Codable, Equatable, Sendable {
        let token: String
        let topic: String
        let sandbox: Bool
        let alerts: [String: AlertCopy]
        let rooms: [RoomRegistration]
    }

    static func alertCopy(kind: ActivityKind, showNames: Bool) -> AlertCopy {
        switch kind {
        case .clip:
            return AlertCopy(
                format: Strings.roomClipAlertFormat(named: showNames),
                args: showNames ? ["authorName"] : [])
        case .comment:
            return AlertCopy(
                format: Strings.roomMessageAlertFormat(named: showNames),
                args: showNames ? ["authorName", "text"] : ["text"])
        case .reaction:
            return AlertCopy(
                format: Strings.roomReactionAlertFormat(named: showNames),
                args: showNames ? ["authorName"] : [])
        case .poke:
            return AlertCopy(
                format: Strings.roomPokeAlertFormat(named: showNames),
                args: showNames ? ["authorName"] : [])
        case .everyone:
            return AlertCopy(format: Strings.roomEveryoneAlert, args: [])
        }
    }

    static func registration(
        token: String,
        rooms: [String: String],
        showNames: Bool = NotificationPreferences.showFriendNames,
        topic: String = Bundle.main.bundleIdentifier ?? "",
        sandbox: Bool = isSandbox
    ) -> DeviceRegistration {
        DeviceRegistration(
            token: token,
            topic: topic,
            sandbox: sandbox,
            alerts: Dictionary(
                uniqueKeysWithValues: ActivityKind.allCases.map {
                    ($0.rawValue, alertCopy(kind: $0, showNames: showNames))
                }),
            rooms: rooms.sorted { $0.key < $1.key }.map { RoomRegistration(code: $0.key, title: $0.value) })
    }

    static func didRegister(deviceToken: Data) {
        let hex = deviceToken.map { String(format: "%02x", $0) }.joined()
        UserDefaults.standard.set(hex, forKey: deviceTokenKey)
        reconcileSavedRooms()
    }

    static func reconcileSavedRooms() {
        reconcileSubscriptions(for: persistedChallenges())
    }

    static func reconcileSubscriptions(for challenges: [Challenge]) {
        guard !isRunningTests else { return }
        let rooms = NotificationPreferences.sharedEnabled ? roomTitles(for: challenges) : [:]
        Task { await registrar.reconcile(rooms: rooms) }
    }

    static func removeSubscriptions(session: AuthService.Session?) {
        guard !isRunningTests else { return }
        Task { await registrar.remove(session: session) }
    }

    static func resetRegistrationCache() {
        guard !isRunningTests else { return }
        Task { await registrar.resetCache() }
    }

    struct RemoteContext: Equatable {
        let roomCode: String
        let kind: ActivityKind?
        let day: Int
    }

    static func context(forRemote userInfo: [AnyHashable: Any]) -> RemoteContext? {
        guard let info = userInfo["oneday"] as? [String: Any],
            let code = info["roomCode"] as? String, !code.isEmpty
        else { return nil }
        let day = (info["day"] as? NSNumber)?.intValue ?? info["day"] as? Int ?? 1
        return RemoteContext(
            roomCode: code,
            kind: (info["kind"] as? String).flatMap(ActivityKind.init),
            day: max(day, 1))
    }

    static func handleRemoteNotification(_ userInfo: [AnyHashable: Any]) -> UIBackgroundFetchResult {
        guard let context = context(forRemote: userInfo) else { return .noData }
        postActivityArrived(roomCode: context.roomCode)
        return .newData
    }

    static func roomCode(forRemote userInfo: [AnyHashable: Any]) -> String? {
        context(forRemote: userInfo)?.roomCode
    }

    static func route(forRemote userInfo: [AnyHashable: Any]) -> NotificationRecordRoute? {
        guard let context = context(forRemote: userInfo) else { return nil }
        return route(roomCode: context.roomCode, day: context.day, challenges: persistedChallenges())
    }

    static func route(roomCode: String, day: Int?, challenges: [Challenge]) -> NotificationRecordRoute? {
        guard let challenge = challenges.first(where: { $0.roomCode == roomCode }) else { return nil }
        return NotificationRecordRoute(challengeID: challenge.id, day: max(day ?? 1, 1))
    }

    static func postActivityArrived(roomCode: String) {
        DispatchQueue.main.async {
            NotificationCenter.default.post(
                name: .roomActivityArrived, object: nil, userInfo: ["roomCode": roomCode])
        }
    }

    private static func roomTitles(for challenges: [Challenge]) -> [String: String] {
        var titles: [String: String] = [:]
        for challenge in challenges {
            guard let code = challenge.roomCode else { continue }
            titles[code] = ChallengePresenter(challenge: challenge).displayTitle
        }
        return titles
    }

    private static func persistedChallenges() -> [Challenge] {
        guard
            let data = UserDefaults.standard.data(
                forKey: UserDefaultsChallengeRepository.defaultsKey),
            let challenges = try? JSONDecoder().decode([Challenge].self, from: data)
        else { return [] }
        return challenges
    }

    actor DeviceRegistrar {
        struct Dependencies: Sendable {
            var deviceToken: @Sendable () -> String?
            var signedInUserID: @Sendable () -> String?
            var isAuthorized: @Sendable () async -> Bool
            var isRoomMuted: @Sendable (String) -> Bool
            var buildRegistration: @Sendable (String, [String: String]) -> DeviceRegistration
            var putDevice: @Sendable (DeviceRegistration) async throws -> Void
            var deleteDevice: @Sendable (String, AuthService.Session) async throws -> Void

            static var live: Dependencies {
                Dependencies(
                    deviceToken: {
                        UserDefaults.standard.string(forKey: SharedActivityNotificationService.deviceTokenKey)
                    },
                    signedInUserID: {
                        guard let session = OneDayAPI.shared.keychain.load(), session.expiresAt > .now else {
                            return nil
                        }
                        return session.userId
                    },
                    isAuthorized: {
                        let settings = await UNUserNotificationCenter.current().notificationSettings()
                        return settings.authorizationStatus == .authorized
                            || settings.authorizationStatus == .provisional
                            || settings.authorizationStatus == .ephemeral
                    },
                    isRoomMuted: { NotificationPreferences.isRoomMuted($0) },
                    buildRegistration: { token, rooms in
                        SharedActivityNotificationService.registration(token: token, rooms: rooms)
                    },
                    putDevice: { registration in
                        try await OneDayAPI.shared.send("PUT", ["push", "device"], json: registration)
                    },
                    deleteDevice: { token, session in
                        struct Body: Encodable { let token: String }
                        var api = OneDayAPI.shared
                        api.fixedSession = session
                        try await api.send("DELETE", ["push", "device"], json: Body(token: token))
                    })
            }
        }

        private let deps: Dependencies
        private var lastSent: DeviceRegistration?
        private var lastUserID: String?

        init(dependencies: Dependencies = .live) {
            self.deps = dependencies
        }

        func resetCache() {
            lastSent = nil
            lastUserID = nil
        }

        func remove(session: AuthService.Session?) async {
            // Clear cached registration before DELETE so re-signing in with the same rooms never skips PUT.
            lastSent = nil
            lastUserID = nil
            guard let session, let token = deps.deviceToken() else { return }
            do {
                try await deps.deleteDevice(token, session)
            } catch {
                Log.sync.error("notifications: device removal failed: \(String(describing: error))")
            }
        }

        func reconcile(rooms: [String: String]) async {
            guard let token = deps.deviceToken() else {
                Log.sync.info("notifications: skipped reconcile (no APNs token yet)")
                return
            }
            guard let userID = deps.signedInUserID() else {
                Log.sync.info("notifications: skipped reconcile (not signed in)")
                return
            }
            if lastUserID != userID {
                lastSent = nil
            }
            let allowed = await deps.isAuthorized()
            let desired = allowed ? rooms.filter { !deps.isRoomMuted($0.key) } : [:]
            let registration = deps.buildRegistration(token, desired)
            guard registration != lastSent else { return }
            do {
                try await deps.putDevice(registration)
                lastSent = registration
                lastUserID = userID
                Log.sync.info(
                    "notifications: registered device rooms=\(registration.rooms.count) sandbox=\(registration.sandbox)"
                )
            } catch {
                Log.sync.error("notifications: device registration failed: \(String(describing: error))")
            }
        }
    }
}
