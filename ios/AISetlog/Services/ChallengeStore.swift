import Foundation
import Observation

@MainActor
@Observable
final class ChallengeStore {
    var challenges: [Challenge] = [] {
        didSet {
            repository.saveChallenges(challenges)
            effects.reconcileReminders(challenges)
            let oldRooms = Set(oldValue.compactMap(\.roomCode))
            let newRooms = Set(challenges.compactMap(\.roomCode))
            for code in newRooms.subtracting(oldRooms) {
                roomSync.restoreCachedContent(code: code)
            }
            if oldRooms != newRooms {
                effects.reconcileSubscriptions(challenges)
            }
        }
    }

    var account: AccountStore?
    var myRoomProfile: @MainActor () -> MyRoomProfile? = { nil }
    var adoptAvatar: @MainActor (URL) -> Void = { _ in }
    var forgetAvatar: @MainActor () -> Void = {}
    var forgetMoods: @MainActor () -> Void = {}
    var onFriendInteractionReceived: @MainActor () -> Void = {}
    @ObservationIgnored var observedFriendInteractions: [UUID: Set<String>] = [:]

    let roomSync: RoomSyncService

    private let repository: ChallengeRepository
    let fileStore: ClipFileStore
    let effects: ChallengeStoreEffects

    init(
        repository: ChallengeRepository? = nil,
        fileStore: ClipFileStore = DiskClipFileStore(),
        roomSync: RoomSyncService? = nil,
        effects: ChallengeStoreEffects = .live
    ) {
        self.effects = effects
        self.fileStore = fileStore
        self.repository = repository ?? UserDefaultsChallengeRepository(fileStore: fileStore)
        self.roomSync = roomSync ?? RoomSyncService(fileStore: fileStore)
        challenges = self.repository.loadChallenges()
        for code in Set(challenges.compactMap(\.roomCode)) {
            self.roomSync.restoreCachedContent(code: code)
        }
    }

    var syncing: Set<String> { roomSync.syncing }

    func syncError(for challengeID: UUID) -> String? {
        guard let code = challenge(challengeID)?.roomCode else { return nil }
        return roomSync.lastError[code]
    }

    func challenge(_ id: UUID) -> Challenge? {
        challenges.first { $0.id == id }
    }

    func updatePlan(_ id: UUID, title: String, momentTitles: [String]) {
        guard let index = challenges.firstIndex(where: { $0.id == id }) else { return }
        var updated = challenges[index]
        updated.title = title
        updated.momentTitles = momentTitles
        challenges[index] = updated
    }

    func replacePlan(_ id: UUID, items: [(title: String, fromSlot: Int?)]) {
        guard let index = challenges.firstIndex(where: { $0.id == id }), !items.isEmpty else { return }
        var updated = challenges[index]
        let old = Dictionary(updated.cards.map { ($0.day, $0) }, uniquingKeysWith: { first, _ in first })
        updated.cards = items.enumerated().map { offset, item in
            var card = item.fromSlot.flatMap { old[$0] } ?? DayCard(day: offset + 1)
            card.day = offset + 1
            return card
        }
        updated.momentTitles = items.map(\.title)
        challenges[index] = updated
    }

    @discardableResult
    func create(
        title: String,
        mode: Challenge.Mode = .sevenDay,
        clipLength: Challenge.ClipLength = .tiny,
        orientation: Challenge.Orientation = .portrait,
        cameraStyle: CameraStyle? = nil,
        templateName: String? = nil,
        momentTitles: [String]? = nil,
        startDate: Date = .now
    ) -> Challenge {
        let challenge = Challenge(
            id: UUID(),
            title: title,
            startDate: startDate,
            cards: (1...cardCount(for: momentTitles)).map { DayCard(day: $0) },
            mode: mode,
            clipLength: clipLength,
            orientation: orientation,
            cameraStyle: cameraStyle,
            templateName: templateName,
            momentTitles: momentTitles
        )
        challenges.insert(challenge, at: 0)
        return challenge
    }

    @discardableResult
    func createQuickStart() -> Challenge {
        create(
            title: Strings.quickStartTitle,
            mode: .oneDay,
            clipLength: .tiny,
            orientation: .portrait,
            templateName: Challenge.timeOnlyTemplateName,
            momentTitles: nil)
    }

    @ObservationIgnored var roomRestoration: (userID: String, revision: UInt64, request: UUID)?

    func todaysPlan(now: Date = .now, calendar: Calendar = .current) -> Challenge? {
        plan(on: now, calendar: calendar)
    }

    func plan(on day: Date, calendar: Calendar = .current) -> Challenge? {
        let now = day
        return challenges.first {
            !$0.isShared && !$0.isTimeOnly && $0.momentTitles?.isEmpty == false
                && calendar.isDate($0.startDate, inSameDayAs: now)
        }
    }

    static let roomCapacity = 6

    func members(for challengeID: UUID) -> [(id: String, name: String)] {
        guard let challenge = challenge(challengeID), let code = challenge.roomCode else { return [] }
        var seen: [String: String] = [:]
        if let ownerName = challenge.ownerName {
            seen[challenge.ownerID ?? ownerName] = ownerName
        }
        for member in (roomSync.remoteMembers[code] ?? [:]).values
        where !member.displayName.isEmpty || seen[member.userID] == nil {
            seen[member.userID] = member.displayName
        }
        for clip in roomSync.remoteClips[code] ?? [] where !clip.authorName.isEmpty || seen[clip.authorID] == nil {
            seen[clip.authorID] = clip.authorName
        }
        if let me = account?.account { seen[me.id] = me.displayName }
        if challenge.ownerID == nil, let ownerName = challenge.ownerName,
            seen.contains(where: { $0.key != ownerName && $0.value == ownerName })
        {
            seen.removeValue(forKey: ownerName)
        }
        return seen.map { (id: $0.key, name: $0.value) }.sorted {
            $0.name == $1.name ? $0.id < $1.id : $0.name < $1.name
        }
    }

    func delete(_ id: UUID) {
        fileStore.deleteClips(challengeID: id)
        if let code = challenge(id)?.roomCode {
            if effects.allowsCloudRoomManagement, let me = account?.account {
                let sync = roomSync
                Task { @MainActor in await sync.leaveRemotely(code: code, authorID: me.id) }
            }
            roomSync.clearRoom(code)
        }
        challenges.removeAll { $0.id == id }
    }

    func cardCount(for momentTitles: [String]?) -> Int {
        guard let count = momentTitles?.count, count > 0 else { return 7 }
        return count
    }
}
