import Foundation

extension Strings {
    static var recordTogether: String { lang == .chinese ? "一起记录" : "Record together" }
    static var signInBody: String {
        lang == .chinese
            ? "登录后朋友就能看到每段视频是谁拍的。\n我们只使用你的名字。"
            : "Sign in so friends can see who filmed each clip.\nWe only use your name."
    }
    static var notNow: String { lang == .chinese ? "先不了" : "Not now" }

    static var errorSignInFirst: String {
        lang == .chinese
            ? "先用 Apple 登录，才能和朋友一起拍摄。"
            : "Sign in with Apple first to record with friends."
    }
    static var errorSignedOut: String {
        lang == .chinese
            ? "登录已失效，请重新登录后再和朋友一起拍。"
            : "You're signed out. Sign in again to film with friends."
    }
    static func signInFailure(_ error: Error) -> String {
        if (error as? AuthService.Failure) == .unavailable { return errorNetwork }
        return signInFailed
    }
    static var errorNoRoom: String {
        lang == .chinese
            ? "没有这个邀请码的房间，请和朋友确认一下。"
            : "No room with that code. Double-check it with your friend."
    }
    static var errorNetwork: String {
        lang == .chinese
            ? "连不上 iCloud，检查一下网络再试。"
            : "Can't reach iCloud. Check your connection and try again."
    }
    static var errorRoomCreateFailed: String {
        lang == .chinese
            ? "房间没建起来，过一会儿再试一次。也可以先选自己来。"
            : "Couldn't create the room. Try again in a moment, or record on your own."
    }
    static var sentToRooms: String { lang == .chinese ? "已发送" : "Sent" }
    static var permissionCamera: String { lang == .chinese ? "相机" : "Camera" }
    static var permissionNotifications: String { lang == .chinese ? "通知" : "Notifications" }
    static var errorRoomFull: String { lang == .chinese ? "房间满了，最多 6 人" : "This room is full (6 people max)" }
    static var errorRoomJoinFailed: String {
        lang == .chinese
            ? "进不去这个房间，过一会儿再试一次。"
            : "Couldn't join that room. Try again in a moment."
    }
}
