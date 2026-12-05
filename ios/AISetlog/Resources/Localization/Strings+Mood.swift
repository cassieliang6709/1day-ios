import Foundation

extension Strings {
    static var moodSectionTitle: String { AppLanguage.effective.resolved == .chinese ? "今天的心情" : "Today's mood" }
    static var moodPrompt: String {
        AppLanguage.effective.resolved == .chinese ? "今天感觉怎么样？" : "How are you feeling today?"
    }
    static var moodNotePlaceholder: String {
        AppLanguage.effective.resolved == .chinese ? "写一句话（可选）" : "One line about today (optional)"
    }

    static var moodHappy: String { AppLanguage.effective.resolved == .chinese ? "开心" : "Happy" }
    static var moodCalm: String { AppLanguage.effective.resolved == .chinese ? "平静" : "Calm" }
    static var moodTired: String { AppLanguage.effective.resolved == .chinese ? "累" : "Tired" }
    static var moodSad: String { AppLanguage.effective.resolved == .chinese ? "难过" : "Sad" }
    static var moodAngry: String { AppLanguage.effective.resolved == .chinese ? "生气" : "Angry" }

    private static func mood(_ zh: String, _ en: String) -> String {
        AppLanguage.effective.resolved == .chinese ? zh : en
    }

    static var moodPromptAfterFilming: String { mood("刚拍完，此刻感觉怎么样？", "Just filmed. How are you feeling?") }
    static func moodPromptAfterGap(days: Int) -> String {
        mood("已经 \(days) 天没记生活了，今天怎么样？", "\(days) days since your last clip. How's today?")
    }

    static var moodSaved: String { mood("今天记下了", "Saved for today") }
    static var moodEdit: String { mood("改", "Edit") }
    static var moodDone: String { mood("记下了", "Save") }
    static var moodEditFaceHint: String { mood("点一下改心情", "Tap to change") }

    static var moodMicStart: String { mood("语音输入", "Dictate") }
    static var moodMicStop: String { mood("停止语音输入", "Stop dictation") }
    static var moodMicListening: String { mood("在听…再点一下停止", "Listening… tap again to stop") }
    static var moodMicDenied: String { mood("需要麦克风和语音识别权限才能语音输入", "Dictation needs mic and speech access") }
    static var moodMicUnavailable: String { mood("这会儿用不了语音输入", "Dictation isn't available right now") }
    static var moodOpenSettings: String { mood("去设置", "Settings") }
}
