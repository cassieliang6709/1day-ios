import Foundation

extension Strings {
    static var everyonesMoments: String {
        lang == .chinese ? "大家的瞬间" : "Everyone's moments"
    }
    static var tapToFilm: String { lang == .chinese ? "点一下开拍" : "Tap to film" }
    static var clipLengthRow: String { lang == .chinese ? "每段最长" : "Longest clip" }
    static var orientationRow: String { lang == .chinese ? "画面方向" : "Frame" }
    static var inviteLabel: String { lang == .chinese ? "邀请" : "Invite" }
    static var sendTheCodeTitle: String {
        lang == .chinese ? "把邀请码发出去" : "Send the code out"
    }
    static var sendTheCodeNow: String {
        lang == .chinese ? "现在发" : "Send it now"
    }
    static var sendTheCodeLater: String {
        lang == .chinese ? "待会儿" : "Later"
    }
    static var stitchingMoment: String {
        lang == .chinese ? "正在拼接这个瞬间…" : "Stitching this moment…"
    }
    static var inviteCodeLabel: String { lang == .chinese ? "邀请码" : "Invite code" }
    static var noCodeOnClipboard: String {
        lang == .chinese ? "剪贴板里没有邀请码" : "No invite code on the clipboard"
    }
    static func previewTheFilm(_ count: Int) -> String {
        lang == .chinese ? "预览 · \(count) 个瞬间" : "Preview · \(count) \(momentWord(count))"
    }
}
