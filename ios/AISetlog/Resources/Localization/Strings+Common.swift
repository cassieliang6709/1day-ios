import Foundation

extension Strings {
    static var ok: String { lang == .chinese ? "好" : "OK" }
    static var cancel: String { lang == .chinese ? "取消" : "Cancel" }
    static var done: String { lang == .chinese ? "完成" : "Done" }
    static var save: String { lang == .chinese ? "保存" : "Save" }
    static var apply: String { lang == .chinese ? "应用" : "Apply" }
    static var delete: String { lang == .chinese ? "删除" : "Delete" }
    static var paste: String { lang == .chinese ? "粘贴" : "Paste" }
    static var settings: String { lang == .chinese ? "设置" : "Settings" }
    static var language: String { lang == .chinese ? "语言" : "Language" }
    static var systemLanguage: String { lang == .chinese ? "跟随系统" : "System" }

    static var play: String { lang == .chinese ? "播放" : "Play" }
    static var pause: String { lang == .chinese ? "暂停" : "Pause" }
    static var fullScreen: String { lang == .chinese ? "全屏" : "Full screen" }
    static var playbackPosition: String { lang == .chinese ? "播放进度" : "Playback position" }
    static var close: String { lang == .chinese ? "关闭" : "Close" }
    static func dayN(_ day: Int) -> String {
        lang == .chinese ? "第 \(day) 天" : "Day \(day)"
    }
    static func seconds(_ value: Int) -> String {
        lang == .chinese ? "\(value) 秒" : "\(value)s"
    }

    static func unitName(oneDay: Bool) -> String {
        if lang == .chinese { return oneDay ? "个瞬间" : "天" }
        return oneDay ? "moment" : "day"
    }

    static func unitNamePlural(oneDay: Bool) -> String {
        if lang == .chinese { return oneDay ? "个瞬间" : "天" }
        return oneDay ? "moments" : "days"
    }

    static func momentWord(_ count: Int) -> String {
        lang == .chinese ? "个瞬间" : english(count, one: "moment", other: "moments")
    }

    static func storyLabel(oneDay: Bool) -> String {
        if lang == .chinese { return oneDay ? "一日影片" : "七日挑战" }
        return oneDay ? "1-day film" : "7-day challenge"
    }
}
