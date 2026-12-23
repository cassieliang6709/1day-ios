import Foundation

extension Strings {
    private static var isChinese: Bool { AppLanguage.effective.resolved == .chinese }

    static var composerWhatToFilm: String { isChinese ? "今天拍什么" : "What to film today" }
    static var composerWriteList: String { isChinese ? "写今天的清单" : "Write today's list" }
    static var composerWriteListLead: String {
        isChinese ? "自己写，或者让 AI 帮你写" : "Type it, or let AI draft it"
    }
    static var composerByTimeTitle: String { isChinese ? "不写，按时间拍" : "No list, by time" }
    static var composerByTimeLead: String {
        isChinese ? "看到什么拍什么，自动记下时间" : "Film what happens, timed for you"
    }
    static var composerHowManyDays: String { isChinese ? "拍几天" : "How many days" }
    static var composerPlanOneDay: String { isChinese ? "一日计划" : "One-day plan" }
    static var composerPlanOneDayLead: String {
        isChinese ? "今天拍完，当天剪成一支片" : "Film it today, one film tonight"
    }
    static var composerPlanSevenDay: String { isChinese ? "7 日计划" : "7-day plan" }
    static var composerPlanSevenDayLead: String {
        isChinese ? "每天拍一段，七天连成一支片" : "One a day, seven days, one film"
    }
    static var todaysPlanTitle: String { isChinese ? "今天的计划" : "Today's plan" }
    static func dayPlanTitle(_ date: Date) -> String {
        isChinese
            ? "\(Calendar.current.component(.month, from: date))月\(Calendar.current.component(.day, from: date))日的计划"
            : date.formatted(.dateTime.month(.abbreviated).day()) + " plan"
    }
    static var makeDayRecap: String { isChinese ? "生成这天的回顾" : "Make this day's recap" }
    static func moodDayLine(_ mood: Mood) -> String {
        switch mood {
        case .happy: return isChinese ? "这天你很开心" : "You were happy this day"
        case .calm: return isChinese ? "这天你挺平静" : "You were calm this day"
        case .tired: return isChinese ? "这天你有点累" : "You were tired this day"
        case .sad: return isChinese ? "这天你有点难过" : "You were sad this day"
        case .angry: return isChinese ? "这天你有点生气" : "You were angry this day"
        }
    }
    static var planAhead: String { isChinese ? "提前写计划" : "Plan this day" }
    static var composerName: String { isChinese ? "名字" : "Name" }
    static func composerListSummary(_ count: Int) -> String {
        isChinese ? "清单 · \(count) 项" : "List · \(count) items"
    }
    static var composerListEmpty: String { isChinese ? "清单 · 还没写" : "List · not written yet" }
    static var composerFilmSolo: String { isChinese ? "自己拍" : "Just me" }
    static var composerFilmTogether: String { isChinese ? "和朋友一起拍" : "With friends" }

    static var listIntentPlaceholder: String {
        remote(.listIntentPlaceholder, isChinese ? "今天想做什么？" : "What's today for?")
    }
    static var listHelpWrite: String { isChinese ? "帮我写" : "Draft it" }
    static var listHelpAgain: String { isChinese ? "换一批" : "Another" }
    static var listHelpWorking: String { isChinese ? "写着呢…" : "Drafting…" }
    static var listSection: String { isChinese ? "清单" : "List" }
    static var listAddRow: String { isChinese ? "加一项" : "Add item" }
    static func listUseCount(_ count: Int) -> String {
        isChinese ? "用这 \(count) 项" : "Use these \(count)"
    }

    static var remindersImport: String { isChinese ? "从提醒事项导入" : "From Reminders" }
    static var remindersTitle: String { isChinese ? "提醒事项" : "Reminders" }
    static func remindersAdd(_ count: Int) -> String {
        if count == 0 { return isChinese ? "加入" : "Add" }
        return isChinese ? "加入 \(count) 项" : "Add \(count)"
    }
    static var remindersNoAccess: String { isChinese ? "没有提醒事项权限" : "No access to Reminders" }
    static var remindersEmpty: String { isChinese ? "没有未完成的提醒" : "No open reminders" }

    static func byTimeTitle(_ date: Date) -> String {
        date.formatted(.dateTime.month().day().locale(AppLanguage.effective.locale))
    }
    static func titlePrompt(oneDay: Bool) -> String {
        if lang == .chinese { return oneDay ? "我的选题…" : "我的七日目标…" }
        return oneDay ? "My 1-day story..." : "My 7-day goal..."
    }
    static var modeOneDay: String { lang == .chinese ? "一日" : "1-Day" }
    static var modeSevenDay: String { lang == .chinese ? "七日" : "7-Day" }
    static var clipLengthHeader: String { lang == .chinese ? "片段时长" : "CLIP LENGTH" }
    static var withFriends: String { lang == .chinese ? "和朋友一起" : "With friends" }
    static var createRoom: String { lang == .chinese ? "创建房间" : "Create room" }
    static func promptN(_ number: Int) -> String {
        lang == .chinese ? "第 \(number) 个拍摄标题" : "Capture title \(number)"
    }
    static var byTimeEntryTitle: String { lang == .chinese ? "按时间拍" : "Film by time" }
    static var byTimeEntryLead: String {
        lang == .chinese ? "不用想题目，看到什么拍什么，按时间排成一支片" : "No prompts. Film what happens; it lines up by time."
    }
    static var writeOwnTitle: String { lang == .chinese ? "自己写" : "Write your own" }
    static var writeOwnLead: String { lang == .chinese ? "列出今天想拍的几件事" : "List what you want to film today" }
    static var aiWriteTitle: String { lang == .chinese ? "AI 帮我写" : "Let AI write it" }
    static var aiWriteLead: String { lang == .chinese ? "说一句今天干嘛，自动列好" : "Say what today is; get a shot list" }
    static var roomNamePlaceholder: String { lang == .chinese ? "给房间起个名字" : "Name this room" }
    static var editPlan: String { lang == .chinese ? "编辑计划" : "Edit plan" }
    static var editRoom: String { lang == .chinese ? "编辑房间" : "Edit room" }
    static var planTitle: String { lang == .chinese ? "计划名称" : "Plan name" }
    static var captureTitles: String { lang == .chinese ? "拍摄标题" : "Capture titles" }

    static var saveToTemplateLibrary: String {
        lang == .chinese ? "存进我的模板库" : "Save to my template library"
    }
}
