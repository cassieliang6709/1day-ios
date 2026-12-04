import Foundation

extension Strings {
    static func continueDayLabel(_ day: Int) -> String {
        lang == .chinese ? "接着拍 · 第 \(day) 天" : "Continue · Day \(day)"
    }
    static var deleteMoment: String { lang == .chinese ? "删除这个瞬间" : "Delete this moment" }
    static func catchUpDayLabel(day: Int, moment: String) -> String {
        lang == .chinese ? "补第 \(day) 天 · \(moment)" : "Catch up day \(day) · \(moment)"
    }

    static var openSystemSettings: String {
        lang == .chinese ? "打开系统设置" : "Open Settings"
    }

    static var coverFromClips: String {
        lang == .chinese ? "从拍好的片段里选" : "From what you filmed"
    }
    static func nextReminderAt(_ when: String) -> String {
        lang == .chinese ? "下一次提醒：\(when)" : "Next reminder: \(when)"
    }
    static var reminderNothingToNudge: String {
        lang == .chinese
            ? "今天没有要提醒的选题 —— 建一个就会排上"
            : "Nothing to remind you about yet — start a story and it'll queue up"
    }
    static var reminderBlocked: String {
        lang == .chinese
            ? "系统里关掉了通知，到「设置 › 通知 › 1Day」打开"
            : "Notifications are off in iOS Settings › Notifications › 1Day"
    }
    static var followPrompts: String {
        lang == .chinese ? "跟着题目拍" : "Follow prompts"
    }
    static var recordByTime: String {
        lang == .chinese ? "按时间拍" : "Record by time"
    }
    static var rackByTime: String {
        lang == .chinese ? "按时间" : "By time"
    }
    static var rackCustom: String {
        lang == .chinese ? "自己写" : "Your own"
    }
    static var storySettingsTitle: String {
        lang == .chinese ? "选题设置" : "Topic settings"
    }
    static var startFilmingCTA: String {
        lang == .chinese ? "拍出今天的一天" : "Film today"
    }
    static var noCustomTemplatesYet: String {
        lang == .chinese
            ? "还没有自己写的题目。写一组，它就留在这里。"
            : "No prompt sets of your own yet. Write one and it stays here."
    }
    static var customPromptsTitle: String {
        lang == .chinese ? "自己写题目" : "Write your own prompts"
    }
    static var customPromptsLead: String {
        lang == .chinese
            ? "写一句今天的安排，自动列出要拍的瞬间"
            : "Describe today in a line and get a list of shots"
    }
    static var timeOnlySetupTitle: String {
        lang == .chinese ? "只记录时间" : "Time only"
    }
    static var timeOnlyMoment: String {
        lang == .chinese ? "拍下这一刻" : "Film this moment"
    }
    static var timeOnlyReminder: String {
        lang == .chinese
            ? "现在的你在做什么？留两秒给这一刻。"
            : "What are you doing right now? Keep two seconds of it."
    }
    static var next: String { lang == .chinese ? "下一步" : "Next" }
    static var back: String { lang == .chinese ? "返回" : "Back" }
    static var whoIsFilming: String { lang == .chinese ? "谁来拍" : "Who's filming" }
    static var createByYourself: String { lang == .chinese ? "自己来" : "By yourself" }
    static var createByYourselfCaption: String {
        lang == .chinese ? "只在这台设备上" : "Stays on this device"
    }
    static var createWithFriendsCaption: String {
        lang == .chinese ? "分享邀请码一起拍" : "Share a code, film together"
    }
    static var storyNameLabel: String { lang == .chinese ? "选题名字" : "Topic name" }
}
