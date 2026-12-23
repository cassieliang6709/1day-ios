import Foundation

extension Strings {
    static func greeting(name: String?, hour: Int) -> String {
        let part: String
        switch hour {
        case 0..<5: part = lang == .chinese ? "夜深了" : "Still up"
        case 5..<12: part = lang == .chinese ? "早上好" : "Good morning"
        case 12..<18: part = lang == .chinese ? "下午好" : "Good afternoon"
        default: part = lang == .chinese ? "晚上好" : "Good evening"
        }
        guard let name, !name.isEmpty else { return part }
        return lang == .chinese ? "\(part)，\(name)" : "\(part), \(name)"
    }
    static var todaysStory: String { lang == .chinese ? "我的选题" : "My topics" }
    static var resumeStory: String { lang == .chinese ? "接着拍" : "Pick it back up" }
    static var startTodayLabel: String { lang == .chinese ? "今天" : "Today" }
    static var startTodayBody: String {
        lang == .chinese ? "今天还没开始拍" : "Today's story hasn't started"
    }
    static var startTodayCTA: String {
        remote(.startTodayCTA, lang == .chinese ? "今天想拍什么" : "What to film today")
    }
    static var yourStories: String { lang == .chinese ? "你的选题" : "Your topics" }
    static var todayLabel: String { lang == .chinese ? "今天" : "Today" }
    static var yesterdayLabel: String { lang == .chinese ? "昨天" : "Yesterday" }
    static var continueTodaysStory: String {
        lang == .chinese ? "继续拍" : "Continue today's story"
    }
    static var watchYourFilm: String { lang == .chinese ? "看看你的影片" : "Watch your film" }
    static var startTodaysStory: String {
        lang == .chinese ? "今天想拍什么" : "What to film today"
    }
    static var guideTitle: String { lang == .chinese ? "怎么用 1Day" : "How 1Day works" }
    static var mineTodayHeader: String { lang == .chinese ? "今天" : "Today" }
    static var librarySelectDay: String { lang == .chinese ? "全选" : "Select all" }
    static var libraryDeselectDay: String { lang == .chinese ? "取消全选" : "Deselect all" }
    static var libraryRandomPick: String { lang == .chinese ? "帮我挑" : "Pick for me" }
    static var mineEmptyTitle: String {
        remote(.mineEmptyTitle, lang == .chinese ? "今天还没拍" : "Nothing filmed today")
    }
    static var dayMakeVlog: String { lang == .chinese ? "做 vlog" : "Make vlog" }
    static var guideSteps: [String] {
        lang == .chinese
            ? [
                "点相机，拍几秒",
                "拍的都在这里，可以挑几段做 vlog",
                "去「房间」建房间，发邀请码",
            ]
            : [
                "Tap the camera below and film a few seconds.",
                "Everything you film lands in Mine — pick a few clips to make a vlog.",
                "To film with friends, open a room in Rooms and send them the code.",
            ]
    }
    static var sharedLabel: String { lang == .chinese ? "共享" : "Shared" }
    static func momentsShort(_ total: Int) -> String {
        lang == .chinese ? "\(total) 个瞬间" : "\(total) \(momentWord(total))"
    }
    static func templateRuntime(count: Int, secondsLabel: String) -> String {
        lang == .chinese ? "每段 \(secondsLabel)" : "\(secondsLabel) each"
    }
    static var youLabel: String { lang == .chinese ? "你" : "You" }
    static var yoursLabel: String { lang == .chinese ? "自建" : "Yours" }
    static func openMomentLabel(_ moment: String) -> String {
        lang == .chinese ? "还没拍：\(moment)" : "Still open: \(moment)"
    }
    static func storyCardCaption(open: String, isComplete: Bool) -> String {
        if isComplete { return lang == .chinese ? "影片已经准备好了" : "Your film is ready" }
        return openMomentLabel(open)
    }
    static func filmReadySubtitle(duration: String) -> String {
        lang == .chinese ? "影片完成 · \(duration)" : "Film ready · \(duration)"
    }
    static var noPrompts: String { lang == .chinese ? "无题目" : "No prompts" }
}
