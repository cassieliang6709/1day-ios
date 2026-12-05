import Foundation

extension Strings {
    static var chatSignInToJoin: String {
        lang == .chinese ? "登录并加入房间后才能聊天。" : "Sign in and join the room to chat."
    }
    static var chatLocalDemoBanner: String {
        lang == .chinese ? "本地演示 · 不会发送给朋友" : "Local demo · Nothing is sent to friends"
    }
    static var chatEmpty: String {
        lang == .chinese ? "在这里聊聊今天拍的" : "Talk about your story here"
    }
    static var chatTitle: String { lang == .chinese ? "聊天" : "Chat" }
    static func chatClipEvent(name: String, moment: String?) -> String {
        let base = lang == .chinese ? "\(name) 拍了一段" : "\(name) filmed a clip"
        guard let moment, !moment.isEmpty else { return base }
        return "\(base) · \(moment)"
    }
    static var chatDeleteTitle: String { lang == .chinese ? "删除这条消息？" : "Delete this message?" }
    static var chatDeleteMessage: String { lang == .chinese ? "删除消息" : "Delete message" }
    static var chatDeleteForEveryone: String {
        lang == .chinese ? "大家那边也会删掉" : "It'll be removed for everyone"
    }
    static var chatSending: String { lang == .chinese ? "发送中" : "Sending" }
    static var chatDeleting: String { lang == .chinese ? "正在删除" : "Deleting" }
    static var chatFailedRetry: String { lang == .chinese ? "发送失败 · 重试" : "Failed · Retry" }
    static func chatAbout(_ moment: String) -> String {
        lang == .chinese ? "在说：\(moment)" : "About: \(moment)"
    }
    static var chatRemoveContext: String { lang == .chinese ? "取消引用" : "Remove context" }
    static var chatPlaceholder: String { lang == .chinese ? "发消息…" : "Message…" }
    static var chatSayPlaceholder: String { lang == .chinese ? "说点什么…" : "Say something…" }
    static var chatSend: String { lang == .chinese ? "发送" : "Send" }
    static var chatErrorStorage: String {
        lang == .chinese ? "聊天记录没存上，再试一次" : "Couldn't save the chat. Try again."
    }
    static var chatErrorFetch: String {
        lang == .chinese ? "没连上" : "Couldn't connect"
    }
    static var chatErrorSend: String {
        lang == .chinese ? "有消息没发出去，点它下面的重试" : "A message didn't send. Tap Retry under it."
    }
    static var chatErrorDelete: String {
        lang == .chinese ? "没删掉" : "Couldn't delete"
    }
    static func chatErrorTooLong(_ limit: Int) -> String {
        lang == .chinese
            ? "最多 \(limit) 字"
            : "Messages max out at \(limit) characters. Your text is still here."
    }
}
