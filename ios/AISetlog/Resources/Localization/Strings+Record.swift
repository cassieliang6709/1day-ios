import Foundation

extension Strings {
    static var friend: String { lang == .chinese ? "朋友" : "Friend" }
    static func shareMessageCaptured(first: String, title: String, code: String) -> String {
        let link = InviteCode.universalLinkString(for: code)
        return lang == .chinese
            ? "来 1Day 和我一起拍「\(title)」。邀请码 \(code)\n\(link)"
            : "Film “\(title)” with me on 1Day. Code \(code)\n\(link)"
    }
    static func shareMessageInvite(title: String, code: String) -> String {
        let link = InviteCode.universalLinkString(for: code)
        return lang == .chinese
            ? "来 1Day 和我一起拍「\(title)」。邀请码 \(code)\n\(link)"
            : "Film “\(title)” with me on 1Day. Code \(code)\n\(link)"
    }
    static func recordedProgress(
        _ recorded: Int,
        total: Int,
        secondsLabel: String,
        unitPlural: String
    ) -> String {
        lang == .chinese
            ? "\(total) \(unitPlural)中已录 \(recorded) 段（每段最长 \(secondsLabel)）"
            : "\(recorded) of \(total) \(unitPlural) recorded · up to \(secondsLabel) each"
    }
    static func momentCount(_ total: Int) -> String {
        lang == .chinese ? "24 小时，\(total) 个瞬间" : "\(total) \(momentWord(total)) in 24 hours"
    }
    static var record: String { lang == .chinese ? "拍摄" : "Record" }
    static func lockedSlot(oneDay: Bool, day: Int) -> String {
        if lang == .chinese { return oneDay ? "第 \(day) 个瞬间" : "第 \(day) 天" }
        return oneDay ? "Moment \(day)" : "Day \(day)"
    }

    static var retake: String { lang == .chinese ? "重拍" : "Retake" }
    static var useClip: String { lang == .chinese ? "使用这段" : "Use clip" }
    static var unusedClipQuestion: String {
        lang == .chinese ? "这段还没用上" : "You haven't used this clip yet"
    }
    static var recordingFailed: String {
        lang == .chinese ? "没拍成" : "Didn't record"
    }
    static var noSoundOpenSettings: String {
        lang == .chinese ? "没有声音 · 去设置" : "No sound · Settings"
    }
    static var closeCamera: String { lang == .chinese ? "关闭相机" : "Close camera" }
    static var surfacePlans: String { lang == .chinese ? "我的" : "Mine" }
    static var surfaceFriends: String { lang == .chinese ? "房间" : "Rooms" }
    static var surfaceCompose: String { lang == .chinese ? "新建" : "New" }
    static var surfaceCamera: String { lang == .chinese ? "相机" : "Camera" }
}
