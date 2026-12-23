import Foundation

extension Strings {
    // 服务器只能覆盖 RemoteCopyKey 白名单里的句子；没下发或这种语言为空时用 App 自带的那句。
    static func remote(_ key: RemoteCopyKey, _ fallback: String) -> String {
        RemoteConfigSnapshot.current.copyText(key, chinese: lang == .chinese) ?? fallback
    }

    static var updateRequiredTitle: String { lang == .chinese ? "请更新 1Day" : "Update 1Day" }
    static var updateRequiredBody: String {
        lang == .chinese ? "这个版本已经停用了" : "This version no longer works"
    }
    static var updateNow: String { lang == .chinese ? "去更新" : "Update" }
    static var updateLater: String { lang == .chinese ? "以后" : "Later" }
    static func updateAvailable(_ version: String) -> String {
        lang == .chinese ? "\(version) 版可以更新了" : "Version \(version) is out"
    }
    static var dismissBanner: String { lang == .chinese ? "关掉" : "Dismiss" }
    static var topicIdeas: String { lang == .chinese ? "灵感" : "Ideas" }
}
