import Foundation

extension Strings {
    static var sequence: String { lang == .chinese ? "顺序" : "Sequence" }
    static var saving: String { lang == .chinese ? "保存中…" : "Saving…" }
    static var filmSessionEnded: String {
        lang == .chinese ? "演示已经结束了，这支片子不在了。" : "The demo ended, so this film is gone."
    }
    static var stitchFailed: String { lang == .chinese ? "合成失败" : "Stitching failed" }
    static var yourFilmIsHere: String { lang == .chinese ? "你的影片来了" : "Your film is here" }
    static func reminderBody(_ day: Int) -> String {
        lang == .chinese ? "第 \(day) 天到了，来记录今天的瞬间" : "Day \(day) is here — capture today's moment"
    }
    static func reminderBodyWithPrompt(_ day: Int, _ prompt: String) -> String {
        lang == .chinese ? "第 \(day) 天 · \(prompt) — 来记录今天" : "Day \(day) · \(prompt) — time to capture it"
    }
    static var stitching: String {
        lang == .chinese ? "正在把你的片段合在一起…" : "Stitching your week together…"
    }
    static var photosDenied: String {
        lang == .chinese ? "没有相册权限" : "No Photos access"
    }
    static var savedToPhotos: String { lang == .chinese ? "已保存" : "Saved" }
    static var saveFailed: String {
        lang == .chinese ? "没存进相册，再试一次" : "Couldn't save to Photos. Try again."
    }
    static func titleCardSubtitleOneDay(_ recorded: Int, _ total: Int, secondsLabel: String) -> String {
        lang == .chinese
            ? "一日影片 · \(recorded)/\(total) 个瞬间 · 每段 \(secondsLabel)"
            : "1-day film · \(recorded) of \(total) \(momentWord(total)) · \(secondsLabel) each"
    }
    static var overlays: String { lang == .chinese ? "叠层" : "Overlays" }
    static var openingTitleCard: String { lang == .chinese ? "开场标题卡" : "Opening title card" }
    static var dayCaptions: String { lang == .chinese ? "日期字幕" : "Day captions" }
    static var transition: String { lang == .chinese ? "转场" : "Transition" }
    static var cut: String { lang == .chinese ? "直接切" : "Cut" }
    static var hardCutsFooter: String {
        lang == .chinese ? "0 = 直接切换" : "0 = straight cuts"
    }
    static var adjust: String { lang == .chinese ? "调整" : "Adjust" }
    static var generatingTitle: String {
        lang == .chinese ? "正在做片子" : "Making your film"
    }
    static func mergedProgress(_ done: Int, total: Int) -> String {
        lang == .chinese ? "已合成 \(done)/\(total) 个瞬间" : "\(done) of \(total) moments merged"
    }
    static var stepCollecting: String {
        lang == .chinese ? "收集瞬间" : "Collecting moments"
    }
    static var stepTransitions: String {
        lang == .chinese ? "加入转场" : "Adding transitions"
    }
    static var stepFinishing: String {
        lang == .chinese ? "导出" : "Exporting"
    }
    static var filmAdjustTitle: String { lang == .chinese ? "调整成片" : "Adjust the film" }
    static var filmAdjustSummary: String { lang == .chinese ? "声音、谁在里面、画面" : "Sound, who's in it, look" }
    static var filmLookRow: String { lang == .chinese ? "画面：柔和度、亮度、暖度" : "Look: softness, brightness, warmth" }
    static var filmFailedTryAgain: String {
        lang == .chinese ? "没做出来" : "Couldn't make the film"
    }
    static var savedLabel: String { lang == .chinese ? "已保存" : "Saved" }
    static var sampleCantSaveOrShare: String {
        lang == .chinese ? "示例里不能保存和分享" : "Saving and sharing are off in the sample"
    }
    static var wholeDayHeader: String { lang == .chinese ? "完整的一天" : "The whole day" }
    static var saveAction: String { lang == .chinese ? "保存" : "Save" }
    static var shareAction: String { lang == .chinese ? "分享" : "Share" }
    static var durationLabel: String { lang == .chinese ? "时长" : "Duration" }
    static var momentsLabel: String { lang == .chinese ? "瞬间" : "Moments" }
    static var peopleLabel: String { lang == .chinese ? "参与者" : "People" }
    static var rebuildFilm: String { lang == .chinese ? "重新生成" : "Rebuild film" }
}
