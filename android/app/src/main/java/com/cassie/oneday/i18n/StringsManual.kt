package com.cassie.oneday.i18n

import com.cassie.oneday.api.ApiFailure
import com.cassie.oneday.model.Mood
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

// Hand-ported from Strings+*.swift: bodies that use Swift control flow the generator can't translate.
// Enum parameters take the iOS raw value, matching how model/Models.kt stores them.
// check-strings.py still compares every literal here against iOS.

private fun Strings.sound(zh: String, en: String): String = pick(zh, en)

private fun Strings.named(name: String?): String? = name?.takeIf { it.isNotEmpty() }

private fun Strings.nameList(names: List<String>, overflow: Int): String {
    val parts = names.toMutableList()
    if (overflow > 0) {
        parts.add(
            if (isChinese) "另外 ${overflow} 人"
            else (if (overflow == 1) "1 other" else "${overflow} others"))
    }
    if (parts.size <= 1) return parts.firstOrNull() ?: ""
    val last = parts.removeAt(parts.lastIndex)
    val head = parts.joinToString(if (isChinese) "、" else ", ")
    return if (isChinese) "${head}和${last}" else "${head} and ${last}"
}

fun Strings.captureState(recording: Boolean, secondsLabel: String): String {
    if (isChinese) return if (recording) "拍摄中 · ${secondsLabel}" else "轻点拍摄"
    return if (recording) "Recording · ${secondsLabel}" else "Tap to capture"
}

fun Strings.captionTintName(tint: String): String =
    when (tint) {
        "black" -> if (isChinese) "黑色" else "Black"
        "blue" -> if (isChinese) "蓝色" else "Blue"
        "cyan" -> if (isChinese) "青色" else "Cyan"
        "mint" -> if (isChinese) "薄荷绿" else "Mint"
        "butter" -> if (isChinese) "奶油黄" else "Butter yellow"
        "coral" -> if (isChinese) "珊瑚色" else "Coral"
        "rose" -> if (isChinese) "玫瑰色" else "Rose"
        "lavender" -> if (isChinese) "薰衣草紫" else "Lavender"
        "violet" -> if (isChinese) "紫罗兰" else "Violet"
        "blush" -> if (isChinese) "浅粉" else "Blush"
        "ink" -> if (isChinese) "墨蓝" else "Ink"
        else -> if (isChinese) "白色" else "White"
    }

fun Strings.captionPlateName(style: String): String =
    when (style) {
        "band" -> if (isChinese) "半透明黑底" else "Dimmed backing"
        "solid" -> if (isChinese) "纯黑底" else "Solid backing"
        "light" -> if (isChinese) "白底" else "Light backing"
        else -> if (isChinese) "不加底" else "No backing"
    }

fun Strings.chatClipEvent(name: String, moment: String?): String {
    val base = if (isChinese) "${name} 拍了一段" else "${name} filmed a clip"
    if (moment.isNullOrEmpty()) return base
    return "${base} · ${moment}"
}

fun Strings.unitName(oneDay: Boolean): String {
    if (isChinese) return if (oneDay) "个瞬间" else "天"
    return if (oneDay) "moment" else "day"
}

fun Strings.unitNamePlural(oneDay: Boolean): String {
    if (isChinese) return if (oneDay) "个瞬间" else "天"
    return if (oneDay) "moments" else "days"
}

fun Strings.storyLabel(oneDay: Boolean): String {
    if (isChinese) return if (oneDay) "一日影片" else "七日挑战"
    return if (oneDay) "1-day film" else "7-day challenge"
}

fun Strings.dayPlanTitle(date: Date): String {
    val cal = Calendar.getInstance().apply { time = date }
    return if (isChinese) {
        "${cal.get(Calendar.MONTH) + 1}月${cal.get(Calendar.DAY_OF_MONTH)}日的计划"
    } else {
        SimpleDateFormat("MMM d", Locale.ENGLISH).format(date) + " plan"
    }
}

fun Strings.moodDayLine(mood: Mood): String =
    when (mood) {
        Mood.HAPPY -> if (isChinese) "这天你很开心" else "You were happy this day"
        Mood.CALM -> if (isChinese) "这天你挺平静" else "You were calm this day"
        Mood.TIRED -> if (isChinese) "这天你有点累" else "You were tired this day"
        Mood.SAD -> if (isChinese) "这天你有点难过" else "You were sad this day"
        Mood.ANGRY -> if (isChinese) "这天你有点生气" else "You were angry this day"
    }

fun Strings.remindersAdd(count: Int): String {
    if (count == 0) return if (isChinese) "加入" else "Add"
    return if (isChinese) "加入 ${count} 项" else "Add ${count}"
}

fun Strings.byTimeTitle(date: Date): String {
    val pattern = if (isChinese) "M月d日" else "MMMM d"
    return SimpleDateFormat(pattern, if (isChinese) Locale.SIMPLIFIED_CHINESE else Locale.ENGLISH).format(date)
}

fun Strings.titlePrompt(oneDay: Boolean): String {
    if (isChinese) return if (oneDay) "我的选题…" else "我的七日目标…"
    return if (oneDay) "My 1-day story..." else "My 7-day goal..."
}

fun Strings.defaultRoomName(existingTitles: List<String>): String {
    val base = if (isChinese) "一起的日常" else "Our everyday"
    val existing = existingTitles.map { it.trim() }.toSet()
    if (base !in existing) return base
    var number = 2
    while ("${base} ${number}" in existing) number += 1
    return "${base} ${number}"
}

fun Strings.inviteCardHeadline(inviter: String?): String {
    if (inviter == null) return if (isChinese) "来 1Day 一起拍" else "Come film with me on 1Day"
    return if (isChinese) "${inviter} 邀请你一起拍" else "${inviter} invited you to film together"
}

fun Strings.inviteCardAccessibility(title: String, code: String, inviter: String?): String {
    val spelled = code.toList().joinToString(" ")
    val head = inviteCardHeadline(inviter)
    return if (isChinese) "${head}。房间「${title}」，邀请码 ${spelled}"
    else "${head}. Room “${title}”, code ${spelled}"
}

fun Strings.roomClipActivity(name: String?): String {
    if (isChinese) return named(name)?.let { "${it} 刚拍了一段" } ?: "有人刚拍了一段"
    return named(name)?.let { "${it} just filmed a clip" } ?: "Someone just filmed a clip"
}

fun Strings.roomCommentActivity(name: String?): String {
    if (isChinese) return named(name)?.let { "${it} 评论了你们的片段。" } ?: "有人评论了你们的片段。"
    return named(name)?.let { "${it} commented on your shared film." }
        ?: "Someone commented on your shared film."
}

fun Strings.roomPokeActivity(name: String?): String {
    if (isChinese) return named(name)?.let { "${it} 拍了拍你" } ?: "有人拍了拍你"
    return named(name)?.let { "${it} poked you — come film something" }
        ?: "Someone poked you — come film something"
}

fun Strings.roomReactionActivity(name: String?): String {
    if (isChinese) return named(name)?.let { "${it} 回应了" } ?: "有人回应了"
    return named(name)?.let { "${it} reacted to your shared film." }
        ?: "Someone reacted to your shared film."
}

fun Strings.roomClipAlertFormat(named: Boolean): String {
    if (isChinese) return if (named) "%1$@ 刚拍了一段" else "有人刚拍了一段"
    return if (named) "%1$@ just filmed a clip" else "Someone just filmed a clip"
}

fun Strings.roomPokeAlertFormat(named: Boolean): String {
    if (isChinese) return if (named) "%1$@ 拍了拍你" else "有人拍了拍你"
    return if (named) "%1$@ poked you — come film something"
    else "Someone poked you — come film something"
}

fun Strings.roomMessageAlertFormat(named: Boolean): String {
    if (isChinese) return if (named) "%1$@：%2$@" else "%1$@"
    return if (named) "%1$@: %2$@" else "%1$@"
}

fun Strings.roomReactionAlertFormat(named: Boolean): String {
    if (isChinese) return if (named) "%1$@ 回应了你们的片段。" else "有人回应了你们的片段。"
    return if (named) "%1$@ reacted to your shared film." else "Someone reacted to your shared film."
}

fun Strings.roomPersonOnlyDay(today: Boolean): String {
    if (isChinese) return if (today) "只看今天的" else "只看这天的"
    return if (today) "Only today" else "Only this day"
}

fun Strings.momentFilmedBy(title: String, names: List<String>): String {
    val who = nameList(names.take(3), maxOf(names.size - 3, 0))
    return if (isChinese) "${title}，${who}拍的" else "${title}, filmed by ${who}"
}

fun Strings.peopleInRoom(count: Int): String {
    if (count <= 1) return if (isChinese) "只有你在这个房间" else "Just you in this room"
    return if (isChinese) "${count} 人在这个房间" else "${count} people in this room"
}

fun Strings.roomReminderBody(prompt: String?): String {
    if (prompt.isNullOrEmpty()) return if (isChinese) "房间在等你拍一段" else "Your room is waiting for a clip"
    return if (isChinese) "${prompt} — 来拍一段" else "${prompt} — film a clip"
}

fun Strings.roomWhoFilmed(names: List<String>, overflow: Int, mineToo: Boolean): String {
    if (names.isEmpty() && overflow <= 0) {
        return if (mineToo) (if (isChinese) "只有你拍了" else "You're the only one so far")
        else (if (isChinese) "还没有人拍" else "Nobody has filmed yet")
    }
    val who = nameList(names, overflow)
    if (mineToo) return if (isChinese) "你和${who}拍了" else "You and ${who} have filmed"
    return if (isChinese) "${who}拍了，就差你" else "${who} filmed — just you left"
}

fun Strings.roomWaitingOn(names: List<String>, overflow: Int): String {
    val who = nameList(names, overflow)
    return if (isChinese) "在等 ${who}" else "Waiting on ${who}"
}

fun Strings.greeting(name: String?, hour: Int): String {
    val part =
        when (hour) {
            in 0 until 5 -> if (isChinese) "夜深了" else "Still up"
            in 5 until 12 -> if (isChinese) "早上好" else "Good morning"
            in 12 until 18 -> if (isChinese) "下午好" else "Good afternoon"
            else -> if (isChinese) "晚上好" else "Good evening"
        }
    if (name.isNullOrEmpty()) return part
    return if (isChinese) "${part}，${name}" else "${part}, ${name}"
}

fun Strings.storyCardCaption(open: String, isComplete: Boolean): String {
    if (isComplete) return if (isChinese) "影片已经准备好了" else "Your film is ready"
    return openMomentLabel(open)
}

fun Strings.fileToCount(count: Int): String {
    if (isChinese) return if (count <= 1) "存进去" else "存进 ${count} 个"
    return if (count <= 1) "File it" else "File to ${count}"
}

fun Strings.filedToCount(count: Int): String {
    if (isChinese) return "已存进 ${count} 个选题"
    return if (count == 1) "Filed to 1 story" else "Filed to ${count} stories"
}

fun Strings.orientationName(orientation: String): String =
    when (orientation) {
        "portrait" -> if (isChinese) "竖屏" else "portrait"
        "landscape" -> if (isChinese) "横屏" else "landscape"
        else -> if (isChinese) "正方形" else "square"
    }

fun Strings.noMatchingPlan(orientation: String): String =
    if (isChinese) "还没有能放这段的计划，先创建一个" else "No plan fits this clip yet — create one first"

fun Strings.noPlaceForDraft(orientation: String): String {
    val kind = orientationName(orientation)
    return if (isChinese) "还没有${kind}的选题能放这段" else "No ${kind} story can take this yet"
}

fun Strings.noStoryOfThisFrameYet(orientation: String): String {
    val kind = orientationName(orientation)
    return if (isChinese) {
        "归档是把这段放进一个同画幅的选题里。你还没有${kind}的选题——在「${surfacePlans}」页点「＋ ${surfaceCompose}」建一个，这段就能归档了。"
    } else {
        "Filing puts the clip into a story shot the same way round, and you don't have a ${kind} one yet. Tap + ${surfaceCompose} on ${surfacePlans} to make one, and this clip can go in."
    }
}

fun Strings.everyStoryOfThisFrameIsFull(orientation: String): String {
    val kind = orientationName(orientation)
    return if (isChinese) {
        "你的${kind}选题每个瞬间都拍满了，再放就会盖掉已有的片段。新建一个${kind}选题，或者在已有的选题里删掉一段，这段就有位置了。"
    } else {
        "Every moment in your ${kind} stories is already filmed, and filing here would have to overwrite one. Make another ${kind} story, or clear a moment in one of them, and this clip has somewhere to go."
    }
}

// iOS ByteCountFormatter(.file) uses decimal units (1 MB = 1,000,000 bytes) and only KB/MB here.
fun Strings.draftSize(bytes: Long): String {
    if (bytes < 1_000_000) return "${maxOf(bytes / 1000, 1)} KB"
    val mb = bytes / 1_000_000.0
    val text = if (mb < 10) String.format(Locale.US, "%.1f", mb) else mb.toLong().toString()
    return "$text MB"
}

fun Strings.roomOfPeople(names: List<String>): String {
    if (names.size <= 1) return roomOf(names.firstOrNull() ?: "")
    val last = names.last()
    val rest = names.dropLast(1)
    return if (isChinese) "${rest.joinToString("、")} 和 ${last}"
    else "${rest.joinToString(", ")} and ${last}"
}

fun Strings.customPromptPlaceholder(index: Int): String {
    val chineseExamples = listOf("例如：出门前", "例如：今天这一餐", "例如：回家以后")
    val englishExamples =
        listOf("For example: before leaving", "For example: today's meal", "For example: back home")
    val examples = if (isChinese) chineseExamples else englishExamples
    return examples[Math.floorMod(index - 1, examples.size)]
}

fun Strings.deleteStoryWarning(clipCount: Int): String {
    if (isChinese) {
        return if (clipCount > 0) "已经拍的 ${clipCount} 段视频会一起删掉，找不回来。"
        else "这个选题会从这台设备上删掉，找不回来。"
    }
    return if (clipCount > 0) {
        "The ${clipCount} clip${if (clipCount == 1) "" else "s"} you filmed will be deleted too. This can't be undone."
    } else {
        "This story will be deleted from this device. This can't be undone."
    }
}

fun Strings.lockedSlot(oneDay: Boolean, day: Int): String {
    if (isChinese) return if (oneDay) "第 ${day} 个瞬间" else "第 ${day} 天"
    return if (oneDay) "Moment ${day}" else "Day ${day}"
}

fun Strings.soundTrackName(id: String): String =
    when (id) {
        "sunny" -> sound("晴天", "Sunny")
        "spark" -> sound("火花", "Spark")
        "breeze" -> sound("微风", "Breeze")
        "drift" -> sound("慢慢", "Drift")
        "rain" -> sound("下雨天", "Rainy day")
        else -> sound("胶片", "Film")
    }

fun Strings.signInFailure(error: Throwable): String {
    if (error == ApiFailure.Unavailable) return errorNetwork
    return signInFailed
}
