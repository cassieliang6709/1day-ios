import Foundation

enum RemoteFeature: String {
    case promptSuggestions
    case clipPick
}

enum RemoteParam: String {
    case promptSuggestTimeout
    case clipPickTimeout
}

enum RemoteCopyKey: String, CaseIterable {
    case firstRunHeadline
    case firstRunGuide
    case startTodayCTA
    case mineEmptyTitle
    case listIntentPlaceholder
    case quickStartTitle
}

struct RemoteConfig: Codable, Equatable, Sendable {
    struct Pair: Codable, Equatable, Sendable {
        var zh: String
        var en: String

        func text(chinese: Bool) -> String { chinese ? zh : en }
    }

    struct Update: Codable, Equatable, Sendable {
        var minimum: String?
        var recommended: String?
        var storeURL: URL?
    }

    struct Feature: Codable, Equatable, Sendable {
        var enabled: Bool
        var minVersion: String?
        var maxVersion: String?
    }

    struct Banner: Codable, Equatable, Sendable, Identifiable {
        var id: String
        var zh: String
        var en: String
        var url: URL?
        var minVersion: String?
        var maxVersion: String?
        var start: String?
        var end: String?

        func text(chinese: Bool) -> String { chinese ? zh : en }
    }

    struct Topic: Codable, Equatable, Sendable, Identifiable {
        struct Words: Codable, Equatable, Sendable {
            var title: String
            var prompts: [String]
        }
        var id: String
        var zh: Words
        var en: Words
        var minVersion: String?
        var maxVersion: String?
        var start: String?
        var end: String?

        func words(chinese: Bool) -> Words { chinese ? zh : en }
    }

    struct Track: Codable, Equatable, Sendable, Identifiable {
        var id: String
        var path: String
        var bytes: Int
        var moods: [String]
        var name: Pair
        var minVersion: String?
        var maxVersion: String?
    }

    var schema: Int
    var update: Update?
    var features: [String: Feature]?
    var params: [String: Double]?
    var banner: Banner?
    var topics: [Topic]?
    var copy: [String: Pair]?
    var tracks: [Track]?

    static let empty = RemoteConfig(schema: 1)
}

struct AppVersion: Comparable, Sendable {
    let parts: [Int]

    init?(_ text: String?) {
        guard let text, !text.isEmpty else { return nil }
        let parts = text.split(separator: ".").map { Int($0) }
        guard !parts.contains(nil), (1...3).contains(parts.count) else { return nil }
        self.parts = parts.compactMap { $0 } + Array(repeating: 0, count: 3 - parts.count)
    }

    static func < (lhs: AppVersion, rhs: AppVersion) -> Bool {
        lhs.parts.lexicographicallyPrecedes(rhs.parts)
    }

    static var installed: AppVersion? {
        AppVersion(Bundle.main.object(forInfoDictionaryKey: "CFBundleShortVersionString") as? String)
    }
}

enum UpdateNeed: Equatable {
    case none
    case recommended(String)
    case required
}

// 版本范围和日期窗口都当参数传进来，不读 Bundle 和 .now，规则才能钉住。
extension RemoteConfig {
    static func applies(minVersion: String?, maxVersion: String?, to version: AppVersion?) -> Bool {
        guard let version else { return minVersion == nil && maxVersion == nil }
        if let low = AppVersion(minVersion), version < low { return false }
        if let high = AppVersion(maxVersion), high < version { return false }
        return true
    }

    static func dayString(_ date: Date, calendar: Calendar = .current) -> String {
        let parts = calendar.dateComponents([.year, .month, .day], from: date)
        return String(format: "%04d-%02d-%02d", parts.year ?? 0, parts.month ?? 0, parts.day ?? 0)
    }

    static func within(start: String?, end: String?, day: String) -> Bool {
        if let start, day < start { return false }
        if let end, day > end { return false }
        return true
    }

    func isEnabled(_ feature: RemoteFeature, version: AppVersion?) -> Bool {
        guard let rule = features?[feature.rawValue],
            Self.applies(minVersion: rule.minVersion, maxVersion: rule.maxVersion, to: version)
        else { return true }
        return rule.enabled
    }

    func seconds(_ param: RemoteParam, default fallback: TimeInterval) -> TimeInterval {
        guard let value = params?[param.rawValue], (1...60).contains(value) else { return fallback }
        return value
    }

    func updateNeed(version: AppVersion?) -> UpdateNeed {
        guard let version else { return .none }
        if let minimum = AppVersion(update?.minimum), version < minimum { return .required }
        if let text = update?.recommended, let recommended = AppVersion(text), version < recommended {
            return .recommended(text)
        }
        return .none
    }

    func banner(version: AppVersion?, day: String, dismissed: Set<String>) -> Banner? {
        guard let banner, !dismissed.contains(banner.id),
            Self.applies(minVersion: banner.minVersion, maxVersion: banner.maxVersion, to: version),
            Self.within(start: banner.start, end: banner.end, day: day)
        else { return nil }
        return banner
    }

    func topics(version: AppVersion?, day: String) -> [Topic] {
        (topics ?? []).filter {
            Self.applies(minVersion: $0.minVersion, maxVersion: $0.maxVersion, to: version)
                && Self.within(start: $0.start, end: $0.end, day: day)
        }
    }

    func tracks(version: AppVersion?) -> [Track] {
        (tracks ?? []).filter { Self.applies(minVersion: $0.minVersion, maxVersion: $0.maxVersion, to: version) }
    }

    func copyText(_ key: RemoteCopyKey, chinese: Bool) -> String? {
        guard let pair = copy?[key.rawValue] else { return nil }
        let text = pair.text(chinese: chinese).trimmingCharacters(in: .whitespacesAndNewlines)
        return text.isEmpty ? nil : text
    }
}
