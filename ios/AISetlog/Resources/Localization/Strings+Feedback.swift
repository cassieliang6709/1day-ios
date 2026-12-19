import Foundation

extension Strings {
    static var helpAndFeedback: String {
        lang == .chinese ? "帮助与反馈" : "Help & Feedback"
    }
    static var reportAProblem: String {
        lang == .chinese ? "遇到问题？告诉我" : "Report a Problem"
    }
    static var suggestAFeature: String {
        lang == .chinese ? "想要新功能？来许愿" : "Suggest a Feature"
    }
    static var joinBetaCommunity: String {
        lang == .chinese ? "加入内测群" : "Join the Beta Community"
    }
    static var feedbackLink: String {
        lang == .chinese ? "反馈" : "Feedback"
    }
    static var feedbackSheetTitle: String {
        lang == .chinese ? "发送反馈" : "Send Feedback"
    }
    static var feedbackHeaderCopy: String {
        lang == .chinese
            ? "直接说，不用客气。我会在 24–48 小时内回复。"
            : "Say it straight — I read everything and reply within 24–48h."
    }
    static var feedbackCategoryLabel: String {
        lang == .chinese ? "类型" : "Category"
    }
    static var feedbackCategoryBug: String { "Bug" }
    static var feedbackCategoryIdea: String {
        lang == .chinese ? "建议" : "Idea"
    }
    static var feedbackCategoryOther: String {
        lang == .chinese ? "其他" : "Other"
    }
    static var feedbackMessageLabel: String {
        lang == .chinese ? "想说什么（选填）" : "Message (optional)"
    }
    static var feedbackMessagePlaceholder: String {
        lang == .chinese
            ? "遇到了什么问题，或者希望 1Day 加上什么功能…"
            : "What went wrong, or what do you wish 1Day could do…"
    }
    static var feedbackSendEmail: String {
        lang == .chinese ? "发邮件给 Cassie" : "Email Cassie"
    }
    static var feedbackCopyDiagnostics: String {
        lang == .chinese ? "复制诊断信息" : "Copy Diagnostics"
    }
    static var feedbackCopied: String {
        lang == .chinese ? "已复制" : "Copied"
    }
    static var feedbackDiagnosticsTitle: String {
        lang == .chinese ? "将附带的诊断信息" : "Diagnostic info attached"
    }
    static var feedbackDiagnosticsHint: String {
        lang == .chinese
            ? "仅包含版本、机型和状态开关，不含视频或令牌值。"
            : "Version, model, and status flags only — never videos or raw tokens."
    }
    static var feedbackMailUnavailableTitle: String {
        lang == .chinese ? "未配置系统邮件" : "Mail App Unavailable"
    }
    static var feedbackMailUnavailableBody: String {
        lang == .chinese
            ? "这台设备上没有打开邮件 App。你可以复制内容，直接发到 cassie@cassieliang.com。"
            : "No Mail app is configured on this device. Copy your message and send it to cassie@cassieliang.com."
    }
    static var feedbackCopyFullEmail: String {
        lang == .chinese ? "复制邮箱和内容" : "Copy Email & Message"
    }
    static var feedbackCommunityButton: String {
        lang == .chinese ? "去内测群聊聊" : "Visit Beta Community"
    }
}
