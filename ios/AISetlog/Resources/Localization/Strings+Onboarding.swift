import Foundation

extension Strings {
    static var startToday: String { lang == .chinese ? "开始今天" : "Start today" }
    static var enterInviteCode: String { lang == .chinese ? "输入邀请码" : "Enter invite code" }
    static var newStory: String { lang == .chinese ? "新建选题" : "New topic" }
    static var couldntJoin: String { lang == .chinese ? "无法加入" : "Couldn't join" }
    static var leaveRoom: String { lang == .chinese ? "退出房间" : "Leave room" }
    static var deleteChallenge: String { lang == .chinese ? "删除选题" : "Delete topic" }

    static func deleteStoryTitle(_ name: String) -> String {
        lang == .chinese ? "删除《\(name)》？" : "Delete “\(name)”?"
    }
    static func deleteStoryWarning(_ clipCount: Int) -> String {
        if lang == .chinese {
            return clipCount > 0
                ? "已经拍的 \(clipCount) 段视频会一起删掉，找不回来。"
                : "这个选题会从这台设备上删掉，找不回来。"
        }
        return clipCount > 0
            ? "The \(clipCount) clip\(clipCount == 1 ? "" : "s") you filmed will be deleted too. This can't be undone."
            : "This story will be deleted from this device. This can't be undone."
    }
    static func leaveRoomTitle(_ name: String) -> String {
        lang == .chinese ? "退出《\(name)》？" : "Leave “\(name)”?"
    }
    static var leaveRoomWarning: String {
        lang == .chinese
            ? "你拍的片段会从房间里删掉，找不回来"
            : "Your clips will be deleted from the room for good"
    }
    static var history: String { lang == .chinese ? "历史" : "HISTORY" }
    static var joining: String { lang == .chinese ? "加入中…" : "Joining…" }
    static var joinTimedOut: String {
        lang == .chinese ? "一直没连上，再试一次？" : "Still no answer — try again?"
    }
    static var creatingRoom: String { lang == .chinese ? "正在建房间…" : "Creating the room…" }
    static var couldNotCreateRoom: String {
        lang == .chinese ? "房间没建起来" : "Couldn't create the room"
    }
    static var joinShort: String { lang == .chinese ? "加入" : "Join" }
    static var firstRunHeadline: String {
        remote(.firstRunHeadline, lang == .chinese ? "日日是好日" : "Every day is a good day")
    }
    static var firstRunGuide: String {
        remote(
            .firstRunGuide,
            lang == .chinese
                ? "按住拍几段，自动拼成一支片"
                : "Hold to film a few clips. They become one film.")
    }
    static var firstRunStart: String {
        lang == .chinese ? "开始" : "Start"
    }
    static var firstRunStartHint: String {
        lang == .chinese ? "创建一支包含三个瞬间的个人短片。" : "Creates a personal film with three moments."
    }
    static var firstRunTakeYou: String { lang == .chinese ? "你" : "You" }
    static var firstRunAnimationAccessibility: String {
        lang == .chinese
            ? "你和两个朋友各拍一段，拼成同一个画面一起播放"
            : "You and two friends each film a take, and they play together in one frame"
    }
    static var firstRunSoloFirst: String {
        lang == .chinese ? "先自己拍拍看" : "Try it on my own first"
    }
    static var firstRunHaveAccount: String {
        lang == .chinese ? "已有账号？登录" : "Have an account? Sign in"
    }
    static var signInFailed: String {
        lang == .chinese ? "没登上，再试一次" : "Couldn't sign in. Try again."
    }
    static var firstRunJoin: String {
        lang == .chinese ? "有邀请码？加入朋友" : "Have an invite? Join friends"
    }
    static var quickStartTitle: String { remote(.quickStartTitle, lang == .chinese ? "我的一天" : "My day") }
    static var inviteCodeFormatHint: String {
        lang == .chinese
            ? "可以直接粘贴整段邀请文字。"
            : "Paste the whole invite if you have it."
    }
    static var joinRoomButton: String { lang == .chinese ? "加入房间" : "Join room" }

    static func oneDayProgress(
        _ recorded: Int,
        total: Int,
        secondsLabel: String
    ) -> String {
        lang == .chinese
            ? "\(recorded)/\(total) 个瞬间 · 每段最长 \(secondsLabel) · 24 小时影片"
            : "\(recorded)/\(total) \(secondsLabel) \(momentWord(total)) · 24-hour film"
    }
}
