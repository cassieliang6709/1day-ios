package com.cassie.oneday.screens

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import com.cassie.oneday.api.Ids
import com.cassie.oneday.model.ClipBody
import com.cassie.oneday.model.ClipsBody
import com.cassie.oneday.model.CommentBody
import com.cassie.oneday.model.CommentsBody
import com.cassie.oneday.model.InteractionsBody
import com.cassie.oneday.model.MemberBody
import com.cassie.oneday.model.MembersBody
import com.cassie.oneday.model.MyRoomsBody
import com.cassie.oneday.model.ReactionBody
import com.cassie.oneday.model.RoomBody
import kotlinx.serialization.json.Json
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import java.io.ByteArrayOutputStream
import java.io.File
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

// A four-person room served from memory, so the room, chat and person pages can be drawn with
// real-looking data. It answers every request locally; nothing leaves the test JVM.
class FakeRoomBackend(val code: String, private val zone: ZoneId = ZoneId.systemDefault()) {
    val me = "google:me"
    private val amy = "google:amy"
    private val leo = "google:leo"
    private val kiki = "google:kiki"
    val myName = "小悦"

    private val now = System.currentTimeMillis()
    private val today = LocalDate.now(zone)
    private val todayStart = today.atStartOfDay(zone).toInstant().toEpochMilli()
    private val start = today.minusDays(3).atStartOfDay(zone).toInstant().toEpochMilli()

    // Keeps "today" clips on today's date even when the tests run just after midnight.
    private fun minutesAgo(m: Int) = maxOf(todayStart + 60_000L, now - m * 60_000L)
    private fun daysAgo(d: Long, hour: Int) = today.minusDays(d).atTime(hour, 10).atZone(zone).toInstant().toEpochMilli()
    private fun dayOf(at: Long) = Ids.dayIndex(start, Instant.ofEpochMilli(at), zone)

    val room = RoomBody(code = code, title = "一周早餐", startDate = start, ownerID = me, ownerName = myName)

    val members = listOf(
        MemberBody(me, myName, avatarKey = "avatars/me.png"),
        MemberBody(amy, "阿美", avatarKey = "avatars/amy.png", moodKind = "happy", moodDay = todayStart),
        MemberBody(leo, "小林"),
        MemberBody(kiki, "Kiki", avatarKey = "avatars/kiki.png"),
    )

    val clips = listOf(
        clip(me, minutesAgo(25), "煎饼果子加两个蛋"),
        clip(amy, minutesAgo(70), "楼下新开的面包店"),
        clip(leo, minutesAgo(140), null),
        clip(me, daysAgo(1, 8), null),
        clip(amy, daysAgo(1, 9), "燕麦和蓝莓"),
        clip(kiki, daysAgo(1, 7), "赶地铁"),
        clip(amy, daysAgo(2, 8), null),
        clip(leo, daysAgo(2, 10), "周末早午餐"),
    )

    private val amyToday = clips[1]

    private val interactions = InteractionsBody(
        reactions = listOf(
            ReactionBody(amyToday.day, "❤️", leo, "小林", amy, minutesAgo(60)),
            ReactionBody(amyToday.day, "❤️", me, myName, amy, minutesAgo(50)),
            ReactionBody(amyToday.day, "😋", kiki, "Kiki", amy, minutesAgo(45)),
        ),
        comments = listOf(comment("m1", leo, "小林", "这家店我也想去", minutesAgo(55), amyToday.day, amy)),
    )

    val chatProbe = "我起晚了"

    private val chat = listOf(
        comment("c1", amy, "阿美", "早上好！今天大家吃什么", minutesAgo(90), null, null),
        comment("c2", me, myName, "煎饼果子，刚拍完", minutesAgo(24), null, null),
        comment("c3", leo, "小林", "$chatProbe，只来得及买个包子", minutesAgo(20), null, null),
        comment("c4", amy, "阿美", "看起来好好吃", minutesAgo(15), dayOf(minutesAgo(25)), me),
        comment("c5", me, myName, "明天一起去那家面包店？", minutesAgo(5), null, null),
    )

    private fun clip(author: String, at: Long, overlay: String?) = ClipBody(
        id = "clip-${author.substringAfter(':')}-${dayOf(at)}", day = dayOf(at), authorID = author,
        authorName = members.first { it.userID == author }.displayName, recordedAt = at,
        videoKey = "clips/${author.substringAfter(':')}-${dayOf(at)}.mp4", overlayText = overlay,
    )

    private fun comment(id: String, author: String, name: String, text: String, at: Long, day: Int?, target: String?) =
        CommentBody(id, code, day, text, author, name, target, at)

    private val json = Json { encodeDefaults = true; explicitNulls = false }

    // RoomClipSync downloads the videos, which Robolectric can't decode, so each clip gets a
    // ready-made cover next to where its video will land, dated later so it counts as fresh.
    fun drawImages(filesDir: File) {
        avatars = AVATARS.mapValues { (_, palette) -> picture(240, 240, palette, Bitmap.CompressFormat.PNG) }
        val dir = File(filesDir, "rooms/$code").apply { mkdirs() }
        clips.forEachIndexed { i, c ->
            val out = File(dir, "${c.id}_thumb.jpg")
            out.writeBytes(picture(360, 640, COVERS[i % COVERS.size], Bitmap.CompressFormat.JPEG))
            out.setLastModified(now + 365L * 24 * 3600 * 1000)
        }
    }

    val interceptor = Interceptor { chain ->
        val request = chain.request()
        val (type, bytes) = answer(request.method, request.url.pathSegments)
        Response.Builder().request(request).protocol(Protocol.HTTP_1_1).code(200).message("OK")
            .body(bytes.toResponseBody(type.toMediaType())).build()
    }

    private fun answer(method: String, path: List<String>): Pair<String, ByteArray> {
        if (path.firstOrNull() == "media") return media(path.drop(1).joinToString("/"))
        if (method != "GET") return JSON to "{}".toByteArray()
        val body = when (path) {
            listOf("me", "rooms") -> json.encodeToString(MyRoomsBody.serializer(), MyRoomsBody(owned = listOf(room), displayName = myName))
            listOf("rooms", code) -> json.encodeToString(RoomBody.serializer(), room)
            listOf("rooms", code, "members") -> json.encodeToString(MembersBody.serializer(), MembersBody(members))
            listOf("rooms", code, "clips") -> json.encodeToString(ClipsBody.serializer(), ClipsBody(clips))
            listOf("rooms", code, "interactions") -> json.encodeToString(InteractionsBody.serializer(), interactions)
            listOf("rooms", code, "comments") -> json.encodeToString(CommentsBody.serializer(), CommentsBody(chat))
            else -> "{}"
        }
        return JSON to body.toByteArray()
    }

    // Drawn up front on the test thread: Robolectric's native graphics froze the whole JVM when
    // OkHttp threads encoded several bitmaps at once.
    private var avatars: Map<String, ByteArray> = emptyMap()

    private fun media(key: String): Pair<String, ByteArray> {
        val png = avatars[key] ?: return "video/mp4" to ByteArray(16)
        return "image/png" to png
    }

    private fun picture(w: Int, h: Int, colors: IntArray, format: Bitmap.CompressFormat): ByteArray {
        val bitmap = Bitmap.createBitmap(w, h, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)
        paint.shader = LinearGradient(0f, 0f, w.toFloat(), h.toFloat(), colors[0], colors[1], Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, w.toFloat(), h.toFloat(), paint)
        paint.shader = null
        paint.color = colors[2]
        canvas.drawCircle(w * 0.5f, h * 0.58f, minOf(w, h) * 0.3f, paint)
        paint.color = 0x55FFFFFF
        canvas.drawCircle(w * 0.42f, h * 0.52f, minOf(w, h) * 0.12f, paint)
        return ByteArrayOutputStream().also { bitmap.compress(format, 90, it) }.toByteArray()
    }

    private companion object {
        const val JSON = "application/json"
        val COVERS = listOf(
            intArrayOf(0xFFF6C177.toInt(), 0xFFE07A5F.toInt(), 0xFFFFF1D6.toInt()),
            intArrayOf(0xFFB5D99C.toInt(), 0xFF5E8C61.toInt(), 0xFFF4E9CD.toInt()),
            intArrayOf(0xFF9AD1D4.toInt(), 0xFF3D5A80.toInt(), 0xFFF2CC8F.toInt()),
            intArrayOf(0xFFF2A9B8.toInt(), 0xFF9B5DE5.toInt(), 0xFFFFE5EC.toInt()),
        )
        val AVATARS = mapOf(
            "avatars/me.png" to intArrayOf(0xFFFFD6A5.toInt(), 0xFFFFADAD.toInt(), 0xFFFFF4E6.toInt()),
            "avatars/amy.png" to intArrayOf(0xFFCAFFBF.toInt(), 0xFF9BF6FF.toInt(), 0xFFFFFFFF.toInt()),
            "avatars/kiki.png" to intArrayOf(0xFFBDB2FF.toInt(), 0xFFFFC6FF.toInt(), 0xFFFFFFFF.toInt()),
        )
    }
}
