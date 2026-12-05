import Foundation

extension Strings {
    static var skinTitle: String { lang == .chinese ? "皮肤" : "Theme" }
    static var skinCream: String { lang == .chinese ? "奶油黄" : "Cream" }
    static var skinBlue: String { lang == .chinese ? "经典蓝" : "Classic blue" }
    static var appearance: String { lang == .chinese ? "外观" : "Appearance" }
    static var systemAppearance: String { lang == .chinese ? "跟随系统" : "System" }
    static var lightAppearance: String { lang == .chinese ? "浅色" : "Light" }
    static var darkAppearance: String { lang == .chinese ? "深色" : "Dark" }
    static var displayAndLanguage: String {
        lang == .chinese ? "显示与语言" : "Display & Language"
    }
}
