import Foundation

extension Strings {
    static var rerecord: String { lang == .chinese ? "重录这一天" : "Re-record this day" }
    static var rerecordShort: String { lang == .chinese ? "重拍" : "Retake" }
    static var addTakeShort: String { lang == .chinese ? "再拍一段" : "Add take" }
    static func roomOf(_ name: String) -> String {
        lang == .chinese ? "\(name) 的房间" : "\(name)'s room"
    }
    static func roomOfPeople(_ names: [String]) -> String {
        guard let last = names.last, names.count > 1 else { return roomOf(names.first ?? "") }
        let rest = names.dropLast()
        return lang == .chinese
            ? "\(rest.joined(separator: "、")) 和 \(last)"
            : "\(rest.joined(separator: ", ")) and \(last)"
    }
    static var roomNobodyFilmed: String { lang == .chinese ? "还没人拍" : "Nobody's filmed yet" }
    static var thisMoment: String { lang == .chinese ? "这个瞬间" : "This moment" }
    static var captureThisMoment: String {
        lang == .chinese ? "拍下这一刻" : "Capture this moment"
    }
    static func filmNamedMoment(_ title: String) -> String {
        lang == .chinese ? "拍「\(title)」" : "Film \(title)"
    }
    static var notYetFilmed: String { lang == .chinese ? "还没拍" : "Not yet" }
    static var addReaction: String { lang == .chinese ? "加个表情" : "Add a reaction" }
    static func theMoments(_ count: Int) -> String {
        lang == .chinese ? "\(count) 个瞬间" : "The moments · \(count)"
    }
    static var reviewMoments: String { lang == .chinese ? "查看/编辑" : "Review" }
    static var hideMoments: String { lang == .chinese ? "收起" : "Hide" }
    static var addMoment: String { lang == .chinese ? "加一个瞬间" : "Add a moment" }
    static var writeYourOwn: String { lang == .chinese ? "写自己的" : "Write your own" }
    static var useTheseMoments: String { lang == .chinese ? "就用这些" : "Use these" }
    static var guidedHeading: String {
        lang == .chinese ? "想拍什么，由你来写" : "Write what you might want to film"
    }
    static var guidedNamePlaceholder: String {
        lang == .chinese ? "给这一天起个名字…" : "Name this day…"
    }
    static var storyNameNeeded: String {
        lang == .chinese ? "先给选题起个名字" : "Give the topic a name first"
    }

    static var intentHeading: String {
        lang == .chinese ? "说说今天要干嘛" : "What's today for?"
    }
    static var intentPlaceholder: String {
        lang == .chinese ? "比如：今天要搬家" : "For example: moving house today"
    }
    static var suggestPrompts: String { lang == .chinese ? "出题目" : "Suggest prompts" }
    static var suggestingPrompts: String { lang == .chinese ? "生成中…" : "Generating…" }
    static var suggestAnotherSet: String { lang == .chinese ? "换一批" : "Try another set" }
    static var retry: String { lang == .chinese ? "重试" : "Retry" }
    static func useTheseMomentsCount(_ count: Int) -> String {
        lang == .chinese ? "就用这些（\(count) 个）" : "Use these (\(count))"
    }
    static var suggestFailed: String {
        lang == .chinese ? "没连上" : "Couldn't connect"
    }
    static var suggestRateLimited: String {
        lang == .chinese ? "等一分钟再试" : "Try again in a minute"
    }
    static var suggestSignInRequired: String {
        lang == .chinese ? "登录后就能帮你出主意" : "Sign in to get suggestions"
    }

    static var yourPrompts: String { lang == .chinese ? "想拍的画面" : "Scenes to film" }
    static var chooseFromPromptLibrary: String {
        lang == .chinese ? "从提示库里选" : "Choose from the prompt library"
    }
    static func customPromptPlaceholder(_ index: Int) -> String {
        let chineseExamples = ["例如：出门前", "例如：今天这一餐", "例如：回家以后"]
        let englishExamples = ["For example: before leaving", "For example: today's meal", "For example: back home"]
        let examples = lang == .chinese ? chineseExamples : englishExamples
        return examples[(index - 1) % examples.count]
    }
}
