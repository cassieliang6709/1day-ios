import Foundation

extension Strings {
    static var meTitle: String { lang == .chinese ? "设置" : "Settings" }
    static var signedInWithApple: String {
        lang == .chinese ? "已用 Apple ID 登录" : "Signed in with Apple"
    }
    static var signedInWithGoogle: String {
        lang == .chinese ? "已用 Google 登录" : "Signed in with Google"
    }
    static func signedInWith(provider: AuthService.Provider) -> String {
        switch provider {
        case .apple: signedInWithApple
        case .google: signedInWithGoogle
        }
    }
    static var statStories: String { lang == .chinese ? "选题" : "Topics" }
    static var statMoments: String { lang == .chinese ? "瞬间" : "Moments" }
    static var statFinished: String { lang == .chinese ? "拍完了" : "Finished" }
    static var captionAction: String { lang == .chinese ? "加字幕" : "Caption" }
    static var comments: String { lang == .chinese ? "评论" : "Comments" }
    static var firstComment: String {
        lang == .chinese ? "抢个沙发，说点什么吧。" : "Be the first to say something."
    }
    static var addComment: String { lang == .chinese ? "写评论…" : "Add a comment…" }
    static var account: String { lang == .chinese ? "账号" : "Account" }
    static var about: String { lang == .chinese ? "关于" : "About" }
    static var version: String { lang == .chinese ? "版本" : "Version" }
    static var privacyPolicy: String { lang == .chinese ? "隐私政策" : "Privacy Policy" }
    static var yourNamePlaceholder: String {
        lang == .chinese ? "朋友看到的名字" : "What friends see"
    }
    static var defaultMemberName: String { lang == .chinese ? "朋友" : "Friend" }
    static var notSignedIn: String {
        lang == .chinese ? "未登录" : "Not signed in"
    }
    static var signIn: String { lang == .chinese ? "登录" : "Sign in" }
    static var signOut: String { lang == .chinese ? "退出登录" : "Sign out" }
    static var signOutConfirmTitle: String {
        lang == .chinese ? "退出登录？" : "Sign out?"
    }
    static var signOutConfirmMessage: String {
        lang == .chinese
            ? "房间会先隐藏，重新登录就回来"
            : "Shared rooms will be hidden on this device until you sign back in. Your own stories stay put."
    }
    static var avatarColourLabel: String { lang == .chinese ? "头像颜色" : "Avatar colour" }
    static var editNameHint: String { lang == .chinese ? "修改名字" : "Edit name" }
    static var deleteAccount: String { lang == .chinese ? "删除账号" : "Delete account" }
    static var deleteAccountTitle: String {
        lang == .chinese ? "删除账号和所有内容？" : "Delete your account and everything in it?"
    }
    static var deleteAccountWarning: String {
        lang == .chinese
            ? "这会永久删除这台设备上的全部选题和片段，以及你在共享房间里上传的片段、回应和评论。朋友们自己的片段会保留，但你的名字会被移除。此操作无法撤销。"
            : "This permanently removes every story and clip on this device, plus the clips, reactions and comments you added to shared rooms. Your friends keep their own clips, but your name is removed. This cannot be undone."
    }
    static var deleteAccountConfirm: String {
        lang == .chinese ? "永久删除" : "Delete permanently"
    }
    static var deletingAccount: String { lang == .chinese ? "正在删除…" : "Deleting…" }
    static var deleteAccountFailedTitle: String {
        lang == .chinese ? "没有删干净" : "Not fully deleted"
    }
    static var deleteAccountFailedMessage: String {
        lang == .chinese
            ? "还有一部分没删掉，连上网再试一次会接着删"
            : "The connection dropped and some of your records are still in the cloud. Nothing on this device has been touched. Try again when you're back online and it will pick up where it stopped."
    }
    static var deletedMemberName: String {
        lang == .chinese ? "已注销的用户" : "A former member"
    }
}
