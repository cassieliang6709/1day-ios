import Foundation

extension Strings {
    private static var zh: Bool { AppLanguage.effective.resolved == .chinese }

    static var libraryDraftQuestion: String { zh ? "这段只有你看得到" : "Only you can see this clip" }
    static var libraryFileIntoStory: String { zh ? "发到房间" : "Send to a room" }
    static var libraryOpenStory: String { zh ? "打开选题" : "Open topic" }
    static var libraryAddCaption: String { zh ? "加字幕" : "Add caption" }
    static var libraryEditCaption: String { zh ? "改字幕" : "Edit caption" }
    static var libraryCaptionPlaceholder: String { zh ? "这一段想说什么" : "Say something about this clip" }
    static var libraryCaptionSave: String { zh ? "好了" : "Done" }

    static var libraryFilmToday: String { zh ? "拍一段" : "Film a clip" }
    static var filmReminderTitle: String { zh ? "今天还没拍" : "Nothing filmed today" }
    static var filmReminderBody: String { zh ? "拍几秒，留住今天" : "Film a few seconds of today" }
    static func libraryMakeVlog(count: Int) -> String {
        zh ? "生成 · \(count) 段" : english(count, one: "Make · 1 clip", other: "Make · \(count) clips")
    }
    static var libraryMakeVlogCTA: String { zh ? "生成 vlog" : "Make vlog" }

    static var vlogArrangeTitle: String { zh ? "排顺序" : "Order" }
    static var vlogReorderAction: String { zh ? "换顺序" : "Reorder" }
    static var toolAdjust: String { zh ? "调整" : "Adjust" }

    static var todayKeepFilming: String { zh ? "继续拍" : "Film" }
    static var todayWatch: String { zh ? "看成片" : "Watch" }

    static var draftNoPlace: String { zh ? "还没有房间" : "No rooms yet" }
    static var draftNoStoryYet: String {
        zh
            ? "这段还没有能放进去的选题。在「\(surfacePlans)」页点「＋ \(surfaceCompose)」建一个，就能放进去了。"
            : "There's no story this clip can go into yet. Tap + \(surfaceCompose) on \(surfacePlans) to make one, and it can go in."
    }
    static var draftEveryStoryFull: String {
        zh
            ? "能放这段的选题都拍满了，再放会盖掉已有的片段。新建一个选题，或者在已有的选题里删掉一段，就有位置了。"
            : "Every story this clip could go into is full, and filing would overwrite a clip. Make a new story, or clear a moment in one, and it has somewhere to go."
    }
    static var saveToMine: String { lang == .chinese ? "存到我的" : "Save to Mine" }
    static var libraryGrid: String { lang == .chinese ? "网格" : "Grid" }
    static var libraryToday: String { lang == .chinese ? "今天" : "Today" }
    static var libraryYesterday: String { lang == .chinese ? "昨天" : "Yesterday" }
    static func libraryClipCount(_ n: Int) -> String {
        lang == .chinese ? "\(n) 段" : english(n, one: "1 clip", other: "\(n) clips")
    }
    static var libraryAllDays: String { lang == .chinese ? "看全部日期" : "All dates" }
    static var libraryEmpty: String {
        lang == .chinese ? "还没有片段。点下面的圆按钮，拍第一段。" : "No clips yet. Tap the round button below to film one."
    }
    static var libraryNothingHere: String {
        lang == .chinese ? "这里没有片段。" : "Nothing here."
    }
    static var libraryUnfiled: String { lang == .chinese ? "未归档" : "Unfiled" }
    static func makeVlog(_ count: Int) -> String {
        lang == .chinese ? "用 \(count) 段生成 vlog" : "Make a vlog from \(count)"
    }
    static var vlogTitle: String { lang == .chinese ? "我的 vlog" : "My vlog" }
    static var vlogMaking: String { lang == .chinese ? "正在生成 vlog…" : "Making your vlog…" }
    static var vlogFailed: String {
        lang == .chinese ? "生成失败，再试一次。" : "Couldn't make the vlog. Try again."
    }
    static var vlogRetry: String { lang == .chinese ? "重新生成" : "Try again" }
    static var saveVlogToPhotos: String { lang == .chinese ? "存到相册" : "Save to Photos" }
    static var vlogShape: String { lang == .chinese ? "画幅" : "Shape" }
    static var freeformSlot: String { lang == .chinese ? "自由拍摄" : "Free-form" }
    static var fileToPlan: String { lang == .chinese ? "放进选题" : "Add to a topic" }
    static var fileThisClipTo: String { lang == .chinese ? "把这段视频存入…" : "File this clip to…" }
    static func fileToCount(_ count: Int) -> String {
        if lang == .chinese { return count <= 1 ? "存进去" : "存进 \(count) 个" }
        return count <= 1 ? "File it" : "File to \(count)"
    }
    static func landsIn(_ moment: String) -> String {
        lang == .chinese ? "放进「\(moment)」" : "Lands in \(moment)"
    }
    static func filedToCount(_ count: Int) -> String {
        if lang == .chinese { return "已存进 \(count) 个选题" }
        return count == 1 ? "Filed to 1 story" : "Filed to \(count) stories"
    }
    static var pickAtLeastOneStory: String {
        lang == .chinese ? "选一个地方放" : "Pick somewhere to put it"
    }
    static var makePlanFirst: String { lang == .chinese ? "先建一个选题" : "Start a topic first" }
    static func filedTo(_ title: String) -> String {
        lang == .chinese ? "已存入「\(title)」" : "Filed to “\(title)”"
    }
    static func orientationName(_ orientation: Challenge.Orientation) -> String {
        switch orientation {
        case .portrait: lang == .chinese ? "竖屏" : "portrait"
        case .landscape: lang == .chinese ? "横屏" : "landscape"
        case .square: lang == .chinese ? "正方形" : "square"
        }
    }

    static func noMatchingPlan(_ orientation: Challenge.Orientation) -> String {
        _ = orientation
        return lang == .chinese ? "还没有能放这段的计划，先创建一个" : "No plan fits this clip yet — create one first"
    }

    static var saveAsDraft: String { lang == .chinese ? "先存起来" : "Keep it for now" }
    static var createStoryNow: String { lang == .chinese ? "现在就建个选题" : "Start a topic now" }
    static var noPlaceYet: String { lang == .chinese ? "这段还没有地方放" : "Nowhere to put this yet" }
    static var keepClipQuestion: String { lang == .chinese ? "这段还没归档" : "This clip isn't filed yet" }
    static var keepClip: String { lang == .chinese ? "保留" : "Keep" }
    static var discardClip: String { lang == .chinese ? "丢弃" : "Discard" }
    static var keepClipFootnote: String {
        lang == .chinese
            ? "「保留」会存进「我的」，只有你看得到，之后可以放进选题或发到房间。「丢弃」之后这段就找不回来了。"
            : "Keep puts it in Mine, seen only by you, to send on later. Discard means it's gone."
    }
    static var draftSaveFailed: String {
        lang == .chinese ? "这段没保住，再试一次？" : "Couldn't keep this clip. Try again?"
    }
    static var draftKept: String { lang == .chinese ? "已存进我的" : "Kept in Me" }
    static var draftKeptSeeIt: String { lang == .chinese ? "查看" : "View" }

    static func draftsPending(_ count: Int) -> String {
        lang == .chinese ? "\(count) 段只有我看得到" : "\(count) only you can see"
    }
    static var draftsTitle: String { lang == .chinese ? "只有我" : "Only me" }
    static var draftsEmpty: String {
        lang == .chinese
            ? "没有待归档的片子。录完找不到地方放的时候，会先存到这里。"
            : "Nothing waiting. Clips with nowhere to go get kept here."
    }
    static var archiveDraft: String { lang == .chinese ? "归档到…" : "File to…" }
    static var deleteDraft: String { lang == .chinese ? "删除" : "Delete" }
    static var deleteDraftQuestion: String {
        lang == .chinese ? "删掉这段？删了就找不回来了" : "Delete this clip? It can't be recovered."
    }
    static var draftArchiveFailed: String {
        lang == .chinese ? "没归档成功，片子还在这儿" : "Couldn't file it. The clip is still here."
    }
    static var storyIsFull: String {
        lang == .chinese ? "这个选题满了，没有空位" : "That story is full — no slot left."
    }
    static func noPlaceForDraft(_ orientation: Challenge.Orientation) -> String {
        let kind = orientationName(orientation)
        return lang == .chinese
            ? "还没有\(kind)的选题能放这段"
            : "No \(kind) story can take this yet"
    }
    static func noStoryOfThisFrameYet(_ orientation: Challenge.Orientation) -> String {
        let kind = orientationName(orientation)
        return lang == .chinese
            ? "归档是把这段放进一个同画幅的选题里。你还没有\(kind)的选题——在「\(surfacePlans)」页点「＋ \(surfaceCompose)」建一个，这段就能归档了。"
            : "Filing puts the clip into a story shot the same way round, and you don't have a \(kind) one yet. Tap + \(surfaceCompose) on \(surfacePlans) to make one, and this clip can go in."
    }
    static func everyStoryOfThisFrameIsFull(_ orientation: Challenge.Orientation) -> String {
        let kind = orientationName(orientation)
        return lang == .chinese
            ? "你的\(kind)选题每个瞬间都拍满了，再放就会盖掉已有的片段。新建一个\(kind)选题，或者在已有的选题里删掉一段，这段就有位置了。"
            : "Every moment in your \(kind) stories is already filmed, and filing here would have to overwrite one. Make another \(kind) story, or clear a moment in one of them, and this clip has somewhere to go."
    }
    static func draftSize(_ bytes: Int64) -> String {
        let formatter = ByteCountFormatter()
        formatter.allowedUnits = [.useMB, .useKB]
        formatter.countStyle = .file
        return formatter.string(fromByteCount: bytes)
    }
    static var draftsTotalSize: String {
        lang == .chinese ? "共占用" : "Using"
    }
}
