import Darwin
import Foundation

enum FeedbackCategory: String, CaseIterable, Identifiable, Sendable {
    case bug
    case idea
    case other

    var id: String { rawValue }

    func label(chinese: Bool) -> String {
        switch self {
        case .bug: "Bug"
        case .idea: chinese ? "建议" : "Idea"
        case .other: chinese ? "其他" : "Other"
        }
    }
}

enum FeedbackNotificationStatus: String, Equatable, Sendable {
    case authorized
    case denied
    case notDetermined
    case provisional
    case ephemeral
    case unknown

    func label(chinese: Bool) -> String {
        switch self {
        case .authorized: chinese ? "已允许" : "Authorized"
        case .denied: chinese ? "已拒绝" : "Denied"
        case .notDetermined: chinese ? "未询问" : "Not determined"
        case .provisional: chinese ? "临时允许" : "Provisional"
        case .ephemeral: chinese ? "临时会话" : "Ephemeral"
        case .unknown: chinese ? "未知" : "Unknown"
        }
    }
}

enum FeedbackAccountMode: Equatable, Sendable {
    case localOnly
    case signedIn(provider: String)

    func label(chinese: Bool) -> String {
        switch self {
        case .localOnly:
            chinese ? "仅本地模式" : "Local-only"
        case .signedIn(let provider):
            chinese ? "已登录（\(provider)）" : "Signed in (\(provider))"
        }
    }
}

struct FeedbackDiagnostics: Equatable, Sendable {
    static let recipientEmail = "cassie@cassieliang.com"

    let appVersion: String
    let buildNumber: String
    let iosVersion: String
    let deviceModel: String
    let notificationStatus: FeedbackNotificationStatus
    let hasAPNsToken: Bool
    let accountMode: FeedbackAccountMode
    let localeIdentifier: String
    let timeZoneIdentifier: String

    // Only convert the raw APNs token to presence so raw tokens can never enter diagnostics.
    static func hasNonEmptyToken(_ rawToken: String?) -> Bool {
        guard let rawToken else { return false }
        return !rawToken.trimmingCharacters(in: .whitespacesAndNewlines).isEmpty
    }

    static func hardwareModelIdentifier() -> String {
        var systemInfo = utsname()
        uname(&systemInfo)
        let mirror = Mirror(reflecting: systemInfo.machine)
        let identifier = mirror.children.reduce(into: "") { result, element in
            guard let value = element.value as? Int8, value != 0 else { return }
            result.append(Character(UnicodeScalar(UInt8(value))))
        }
        return identifier.isEmpty ? "Unknown" : identifier
    }

    func rows(chinese: Bool) -> [(label: String, value: String)] {
        let tokenValue = hasAPNsToken ? (chinese ? "有" : "Yes") : (chinese ? "无" : "No")
        return [
            (chinese ? "App 版本" : "App Version", "\(appVersion) (\(buildNumber))"),
            (chinese ? "iOS 版本" : "iOS Version", iosVersion),
            (chinese ? "设备型号" : "Device Model", deviceModel),
            (chinese ? "通知权限" : "Notifications", notificationStatus.label(chinese: chinese)),
            (chinese ? "本地 APNs 令牌" : "Local APNs Token", tokenValue),
            (chinese ? "使用模式" : "Mode", accountMode.label(chinese: chinese)),
            (chinese ? "语言" : "Language", localeIdentifier),
            (chinese ? "时区" : "Timezone", timeZoneIdentifier),
        ]
    }

    func formatted(chinese: Bool) -> String {
        rows(chinese: chinese)
            .map { "\($0.label): \($0.value)" }
            .joined(separator: "\n")
    }

    static func subject(
        category: FeedbackCategory,
        appVersion: String,
        buildNumber: String,
        chinese: Bool
    ) -> String {
        let tag = category.label(chinese: chinese)
        return "[1Day \(appVersion) (\(buildNumber))] \(tag)"
    }

    static func emailBody(
        message: String,
        diagnostics: FeedbackDiagnostics?,
        chinese: Bool
    ) -> String {
        let trimmed = message.trimmingCharacters(in: .whitespacesAndNewlines)
        let intro =
            trimmed.isEmpty
            ? (chinese ? "（请在这里写下你的反馈）" : "(Write your feedback here)")
            : trimmed
        guard let diagnostics else { return intro }
        let heading = chinese ? "--- 诊断信息 ---" : "--- Diagnostics ---"
        return "\(intro)\n\n\(heading)\n\(diagnostics.formatted(chinese: chinese))"
    }

    static func mailtoURL(
        category: FeedbackCategory,
        message: String,
        diagnostics: FeedbackDiagnostics?,
        appVersion: String,
        buildNumber: String,
        chinese: Bool
    ) -> URL? {
        var components = URLComponents()
        components.scheme = "mailto"
        components.path = recipientEmail
        components.queryItems = [
            URLQueryItem(
                name: "subject",
                value: subject(
                    category: category,
                    appVersion: appVersion,
                    buildNumber: buildNumber,
                    chinese: chinese)),
            URLQueryItem(
                name: "body",
                value: emailBody(
                    message: message,
                    diagnostics: diagnostics,
                    chinese: chinese)),
        ]
        return components.url
    }
}
