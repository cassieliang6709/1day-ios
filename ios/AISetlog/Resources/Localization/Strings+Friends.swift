import Foundation

extension Strings {
    private static var zh: Bool { AppLanguage.effective.resolved == .chinese }

    static var signedOutTitle: String { zh ? "还没登录" : "Not signed in" }
    static var signInWithGoogle: String { zh ? "通过 Google 登录" : "Sign in with Google" }
    static var signedOutRoomsTitle: String { zh ? "没登录" : "Not signed in" }
    static var signedOutRoomsBody: String {
        zh ? "朋友的新片段不会同步过来" : "Friends' new clips won't come through"
    }
    static var signedOutRoomBody: String {
        zh ? "没登录，看不到朋友的片段" : "Sign in to see your friends' clips"
    }
    static var signedOutFrame: String { zh ? "登录后看得到" : "Sign in to see" }

    static var inviteSheetTitle: String { zh ? "把邀请码发给朋友" : "Send the code to a friend" }
    static func defaultRoomName(existingTitles: [String]) -> String {
        let base = zh ? "一起的日常" : "Our everyday"
        let existing = Set(existingTitles.map { $0.trimmingCharacters(in: .whitespacesAndNewlines) })
        if !existing.contains(base) { return base }
        var number = 2
        while existing.contains("\(base) \(number)") { number += 1 }
        return "\(base) \(number)"
    }
    static var pickRoomTitle: String { zh ? "邀请朋友进哪个房间？" : "Which room to invite to?" }
    static var newRoomRow: String { zh ? "新建房间" : "New room" }
    static var roomsGuideTitle: String { zh ? "和朋友一起拍" : "Film with friends" }
    static var roomsGuideSteps: [String] {
        zh
            ? [
                "点「新建房间」，把邀请码发给朋友",
                "朋友点「加入」，输入邀请码",
                "每个人拍的片段都会出现在房间里",
                "点「做 vlog」，把大家的片段拼成一支片",
            ]
            : [
                "Tap \u{201C}New room\u{201D} and send the code to friends",
                "Friends tap \u{201C}Join\u{201D} and enter the code",
                "Everyone's clips show up in the room",
                "Tap \u{201C}Make vlog\u{201D} to put them into one film",
            ]
    }
    static var roomHasNew: String { zh ? "有新片段" : "New clips" }
    static var copyCode: String { zh ? "复制邀请码" : "Copy code" }
    static var copyInviteLink: String { zh ? "复制邀请链接" : "Copy invite link" }
    static var codeCopied: String { zh ? "已复制" : "Copied" }
    static var shareCode: String { zh ? "发给朋友" : "Share" }
    static func memberCount(_ n: Int) -> String { zh ? "\(n) 人" : english(n, one: "1 person", other: "\(n) people") }
    static func inviteCodeLine(_ code: String) -> String { zh ? "邀请码 \(code)" : "Code \(code)" }

    static func inviteCardHeadline(inviter: String?) -> String {
        guard let inviter else { return zh ? "来 1Day 一起拍" : "Come film with me on 1Day" }
        return zh ? "\(inviter) 邀请你一起拍" : "\(inviter) invited you to film together"
    }
    static var inviteCardCodeLabel: String { zh ? "邀请码" : "INVITE CODE" }
    static var inviteCardSteps: String {
        zh ? "打开 1Day → 加入房间 → 输入邀请码" : "Open 1Day → Join a room → Enter the code"
    }
    static func inviteCardAccessibility(title: String, code: String, inviter: String?) -> String {
        let spelled = code.map(String.init).joined(separator: " ")
        let head = inviteCardHeadline(inviter: inviter)
        return zh
            ? "\(head)。房间「\(title)」，邀请码 \(spelled)"
            : "\(head). Room “\(title)”, code \(spelled)"
    }

    static var signInRequiredTitle: String { zh ? "需要先登录" : "Sign in first" }

    #if DEBUG
    static var debugTestRoomFailedTitle: String { zh ? "测试房间没建成" : "Couldn't create test room" }
    static var debugSection: String { zh ? "调试" : "Debug" }
    static var debugCreateTestRoom: String { zh ? "创建测试房间" : "Create test room" }
    static var debugCreatingTestRoom: String { zh ? "正在创建测试房间…" : "Creating test room…" }
    static var debugTestRoomCaption: String {
        zh
            ? "在 CloudKit 开发环境建一个真房间（连正式库时不可用），放进小红和小明的假视频"
            : "Real room in the CloudKit development database, with fake clips from two friends (not on Production)"
    }
    static var debugTestRoomTitle: String { zh ? "测试房间" : "Test room" }
    static var debugTestRoomCreated: String { zh ? "测试房间已创建，在「房间」里" : "Test room created — see Rooms" }
    static var debugTestRoomNeedsSignIn: String {
        zh ? "需要先登录（上方头像处），才能创建测试房间。" : "Sign in first (at the top) to create a test room."
    }
    static var debugTestRoomNeedsDevelopment: String {
        zh
            ? "现在连的是正式库，不写假视频。要用这个按钮，先把 project.yml 里 Debug 的 CLOUDKIT_ENVIRONMENT 改成 Development。"
            : "This build uses the Production database, so no fake clips. Set Debug's CLOUDKIT_ENVIRONMENT to Development in project.yml first."
    }
    #endif
    static var notifications: String { lang == .chinese ? "通知" : "Notifications" }
    static var eveningReminder: String {
        lang == .chinese ? "晚间拍摄提醒" : "Evening capture reminder"
    }
    static var reminderTime: String { lang == .chinese ? "提醒时间" : "Reminder time" }
    static var friendActivity: String { lang == .chinese ? "好友动态" : "Friend activity" }
    static var showFriendNames: String {
        lang == .chinese ? "在通知中显示好友名字" : "Show friend names in notifications"
    }
    static var sharedRooms: String { lang == .chinese ? "共享挑战" : "Shared challenges" }
    static var allRoomsOn: String { lang == .chinese ? "都开着" : "All on" }
    static func roomsMuted(_ count: Int) -> String {
        lang == .chinese ? "静音了 \(count) 个" : "\(count) muted"
    }
    static var notificationPermissionDenied: String {
        lang == .chinese
            ? "系统通知已关闭。请到 iPhone 设置中允许 1Day 通知。"
            : "Notifications are off in iPhone Settings. Allow notifications for 1Day to use this."
    }
    static var openSettings: String { lang == .chinese ? "打开系统设置" : "Open Settings" }
    static var notificationPrimerTitle: String {
        lang == .chinese ? "留住今天的瞬间？" : "Keep today’s moment?"
    }
    static var notificationPrimerFootnote: String {
        lang == .chinese
            ? "你可以随时在“设置”中关闭或改时间。"
            : "You can turn this off or change the time in Settings anytime."
    }
    static var enableEveningReminder: String {
        lang == .chinese ? "开启晚间提醒" : "Enable evening reminder"
    }
    static var recordNow: String { lang == .chinese ? "现在拍摄" : "Record now" }
    static var remindInOneHour: String {
        lang == .chinese ? "1 小时后提醒" : "Remind me in 1 hour"
    }
    static func eveningOneDayReminder(remaining: Int) -> String {
        lang == .chinese
            ? "今天还差 \(remaining) 个瞬间，留一个给此刻吧。"
            : "\(remaining) moment\(remaining == 1 ? "" : "s") left today. Save one for now."
    }
    private static func named(_ name: String?) -> String? {
        guard let name, !name.isEmpty else { return nil }
        return name
    }

    static func roomClipActivity(name: String?) -> String {
        if lang == .chinese {
            return named(name).map { "\($0) 刚拍了一段" } ?? "有人刚拍了一段"
        }
        return named(name).map { "\($0) just filmed a clip" } ?? "Someone just filmed a clip"
    }
    static func roomCommentActivity(name: String?) -> String {
        if lang == .chinese {
            return named(name).map { "\($0) 评论了你们的片段。" } ?? "有人评论了你们的片段。"
        }
        return named(name).map { "\($0) commented on your shared film." }
            ?? "Someone commented on your shared film."
    }
    static func roomPokeActivity(name: String?) -> String {
        if lang == .chinese {
            return named(name).map { "\($0) 拍了拍你" } ?? "有人拍了拍你"
        }
        return named(name).map { "\($0) poked you — come film something" }
            ?? "Someone poked you — come film something"
    }

    static func roomReactionActivity(name: String?) -> String {
        if lang == .chinese {
            return named(name).map { "\($0) 回应了" } ?? "有人回应了"
        }
        return named(name).map { "\($0) reacted to your shared film." }
            ?? "Someone reacted to your shared film."
    }

    static func roomClipAlertFormat(named: Bool) -> String {
        if lang == .chinese { return named ? "%1$@ 刚拍了一段" : "有人刚拍了一段" }
        return named ? "%1$@ just filmed a clip" : "Someone just filmed a clip"
    }
    static func roomPokeAlertFormat(named: Bool) -> String {
        if lang == .chinese { return named ? "%1$@ 拍了拍你" : "有人拍了拍你" }
        return named ? "%1$@ poked you — come film something" : "Someone poked you — come film something"
    }
    static func roomMessageAlertFormat(named: Bool) -> String {
        if lang == .chinese { return named ? "%1$@：%2$@" : "%1$@" }
        return named ? "%1$@: %2$@" : "%1$@"
    }
    static func roomReactionAlertFormat(named: Bool) -> String {
        if lang == .chinese { return named ? "%1$@ 回应了你们的片段。" : "有人回应了你们的片段。" }
        return named ? "%1$@ reacted to your shared film." : "Someone reacted to your shared film."
    }
    static var roomFeedFilm: String { lang == .chinese ? "拍一段" : "Film a clip" }
    static var roomFeedEmpty: String {
        lang == .chinese ? "还没有人拍。你来拍第一段。" : "Nobody's filmed yet. Be the first."
    }
    static var roomTileNotToday: String { lang == .chinese ? "今天还没拍" : "Not filmed today" }
    static var roomTileNeverFilmed: String { lang == .chinese ? "还没拍过" : "Hasn't filmed yet" }
    static func roomTileLastFilmed(daysAgo: Int) -> String {
        lang == .chinese ? "\(daysAgo) 天没拍了" : "Last filmed \(daysAgo)d ago"
    }
    static var roomTilePoke: String { lang == .chinese ? "拍一拍" : "Poke" }
    static func roomPersonOnlyDay(today: Bool) -> String {
        if lang == .chinese { return today ? "只看今天的" : "只看这天的" }
        return today ? "Only today" : "Only this day"
    }
    static var roomPersonSeeAll: String { lang == .chinese ? "看 TA 的全部" : "See all of theirs" }
    static var reactLabel: String { lang == .chinese ? "回个表情" : "React" }
    static var roomTilePoked: String { lang == .chinese ? "已拍一拍" : "Poked" }
    static var roomPeekLocked: String { lang == .chinese ? "拍一段就能看" : "Film one to see" }
    static var dayIsFull: String { lang == .chinese ? "这一天拍满了" : "The day is full" }
    static var everyoneFilmedToday: String { lang == .chinese ? "大家今天都拍了" : "Everyone filmed today" }
    static var roomEveryoneAlert: String { lang == .chinese ? "大家今天都拍了，来看今天的片" : "Everyone filmed today — come watch" }
    static var watchTheFilm: String { lang == .chinese ? "看成片" : "See the film" }
    static func filmFromMoments(_ moments: Int) -> String {
        lang == .chinese
            ? "\(moments) 个瞬间，一支片"
            : "\(moments) \(momentWord(moments)), one film"
    }
    static func momentFilmedBy(_ title: String, names: [String]) -> String {
        let who = nameList(Array(names.prefix(3)), overflow: max(names.count - 3, 0))
        return lang == .chinese ? "\(title)，\(who)拍的" : "\(title), filmed by \(who)"
    }
    static func slotPosition(_ slot: Int, of total: Int) -> String {
        lang == .chinese ? "第 \(slot) 个，共 \(total) 个" : "\(slot) of \(total)"
    }
    static var chatLabel: String { lang == .chinese ? "聊天" : "Chat" }
    static var startHere: String { lang == .chinese ? "先拍这个？" : "Start here?" }
    static var filmThisOne: String { lang == .chinese ? "开拍" : "Film it" }
    static var addYourTake: String { lang == .chinese ? "加上你的" : "Add yours" }
    static var watchThisMoment: String {
        lang == .chinese ? "看这个瞬间" : "Watch this moment"
    }
    static var retrySync: String { lang == .chinese ? "重新同步" : "Retry sync" }
    static var moreLabel: String { lang == .chinese ? "更多" : "More" }
    static func peopleInRoom(_ count: Int) -> String {
        guard count > 1 else {
            return lang == .chinese ? "只有你在这个房间" : "Just you in this room"
        }
        return lang == .chinese ? "\(count) 人在这个房间" : "\(count) people in this room"
    }

    static func roomReminderBody(prompt: String?) -> String {
        guard let prompt, !prompt.isEmpty else {
            return lang == .chinese ? "房间在等你拍一段" : "Your room is waiting for a clip"
        }
        return lang == .chinese ? "\(prompt) — 来拍一段" : "\(prompt) — film a clip"
    }

    static func roomWhoFilmed(_ names: [String], overflow: Int, mineToo: Bool) -> String {
        guard !names.isEmpty || overflow > 0 else {
            return mineToo
                ? (lang == .chinese ? "只有你拍了" : "You're the only one so far")
                : (lang == .chinese ? "还没有人拍" : "Nobody has filmed yet")
        }
        let who = nameList(names, overflow: overflow)
        if mineToo {
            return lang == .chinese ? "你和\(who)拍了" : "You and \(who) have filmed"
        }
        return lang == .chinese ? "\(who)拍了，就差你" : "\(who) filmed — just you left"
    }

    static func roomWaitingOn(_ names: [String], overflow: Int) -> String {
        let who = nameList(names, overflow: overflow)
        return lang == .chinese ? "在等 \(who)" : "Waiting on \(who)"
    }

    private static func nameList(_ names: [String], overflow: Int) -> String {
        var parts = names
        if overflow > 0 {
            parts.append(
                lang == .chinese
                    ? "另外 \(overflow) 人"
                    : (overflow == 1 ? "1 other" : "\(overflow) others"))
        }
        guard parts.count > 1 else { return parts.first ?? "" }
        let last = parts.removeLast()
        let head = parts.joined(separator: lang == .chinese ? "、" : ", ")
        return lang == .chinese ? "\(head)和\(last)" : "\(head) and \(last)"
    }
}
