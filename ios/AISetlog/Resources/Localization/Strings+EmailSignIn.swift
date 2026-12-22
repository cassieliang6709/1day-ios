import Foundation

extension Strings {
    private static var zh: Bool { AppLanguage.effective.resolved == .chinese }

    static var signInWithEmail: String { zh ? "用邮箱登录" : "Continue with email" }
    static var emailPlaceholder: String { zh ? "邮箱地址" : "Email address" }
    static var sendCode: String { zh ? "发送验证码" : "Send code" }
    static var enterEmailCode: String { zh ? "输入验证码" : "Enter the code" }
    static func codeSentTo(_ email: String) -> String { zh ? "已发到 \(email)" : "Sent to \(email)" }
    static var emailCodeLabel: String { zh ? "6 位验证码" : "6-digit code" }
    static var resendCode: String { zh ? "重新发送" : "Resend" }
    static func resendCode(in seconds: Int) -> String {
        zh ? "\(seconds) 秒后可重新发送" : "Resend in \(seconds)s"
    }
    static var changeEmail: String { zh ? "换个邮箱" : "Change email" }

    static func emailSignInFailure(_ error: Error) -> String {
        guard let failure = error as? AuthService.EmailFailure else { return signInFailed }
        switch failure {
        case .badEmail:
            return zh ? "邮箱地址不对，检查一下" : "That email doesn't look right"
        case .tooSoon(let seconds):
            return zh ? "\(seconds) 秒后再试" : "Try again in \(seconds)s"
        case .tooMany:
            return zh ? "试的次数太多了，明天再来" : "Too many tries. Try again tomorrow"
        case .wrongCode(let left?):
            return zh ? "验证码不对，还能试 \(left) 次" : "Wrong code. \(left) tries left"
        case .wrongCode(nil):
            return zh ? "验证码不对" : "Wrong code"
        case .expired:
            return zh ? "验证码过期了，重新发送一个" : "Code expired. Send a new one"
        case .unavailable:
            return zh ? "连不上服务器，检查一下网络再试" : "Can't connect. Check your connection and try again"
        }
    }
}
