import Foundation

extension Strings {
    static var composerSetupStep: String { lang == .chinese ? "设置" : "Setup" }
    static var newStoryQuestion: String {
        lang == .chinese ? "今天想拍什么？" : "What do you want to film today?"
    }
    static var captionGestureHint: String {
        lang == .chinese
            ? "拖动移位置 · 两指捏大小 · 两指转角度"
            : "Drag to move · Pinch to resize · Twist to turn"
    }
    static var deleteCaptionAction: String {
        lang == .chinese ? "删除字幕" : "Delete caption"
    }
    static var captionDeleted: String { lang == .chinese ? "字幕已删除" : "Caption deleted" }
    static var undo: String { lang == .chinese ? "撤销" : "Undo" }
    static func captionTintName(_ tint: CaptionSticker.Tint) -> String {
        let zh = lang == .chinese
        return switch tint {
        case .white: zh ? "白色" : "White"
        case .black: zh ? "黑色" : "Black"
        case .blue: zh ? "蓝色" : "Blue"
        case .cyan: zh ? "青色" : "Cyan"
        case .mint: zh ? "薄荷绿" : "Mint"
        case .butter: zh ? "奶油黄" : "Butter yellow"
        case .coral: zh ? "珊瑚色" : "Coral"
        case .rose: zh ? "玫瑰色" : "Rose"
        case .lavender: zh ? "薰衣草紫" : "Lavender"
        case .violet: zh ? "紫罗兰" : "Violet"
        case .blush: zh ? "浅粉" : "Blush"
        case .ink: zh ? "墨蓝" : "Ink"
        }
    }
    static var captionResizeHandle: String {
        lang == .chinese ? "缩放和旋转字幕" : "Resize and rotate caption"
    }
    static var captionPlateSample: String { lang == .chinese ? "字" : "Aa" }
    static func captionPlateName(_ style: CaptionSticker.Style) -> String {
        switch style {
        case .outline, .headline: lang == .chinese ? "不加底" : "No backing"
        case .band: lang == .chinese ? "半透明黑底" : "Dimmed backing"
        case .solid: lang == .chinese ? "纯黑底" : "Solid backing"
        case .light: lang == .chinese ? "白底" : "Light backing"
        }
    }
    static var captionEditAction: String { lang == .chinese ? "改字幕" : "Edit caption" }
    static var chatShort: String { lang == .chinese ? "聊天" : "Chat" }
    static func avatarColourN(_ number: Int) -> String {
        lang == .chinese ? "头像颜色 \(number)" : "Avatar colour \(number)"
    }
}
