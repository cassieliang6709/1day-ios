package com.cassie.oneday.ui.social

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import android.text.TextUtils
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import com.cassie.oneday.R
import com.cassie.oneday.i18n.Strings
import com.cassie.oneday.i18n.inviteCardCodeLabel
import com.cassie.oneday.i18n.inviteCardHeadline
import com.cassie.oneday.i18n.inviteCardSteps
import com.cassie.oneday.ui.design.SharedFiles
import com.cassie.oneday.ui.theme.OneDayColors
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

data class InviteCardContent(val title: String, val code: String, val inviter: String?, val inviterAvatar: File?) {
    val headline: String get() = Strings.inviteCardHeadline(inviter?.trim()?.ifEmpty { null })
}

// iOS RoomInviteShareLink: the card goes out as a picture with the invite text beside it, so a chat
// that drops the text still shows the code.
suspend fun shareInviteCard(context: Context, content: InviteCardContent, message: String, colors: OneDayColors) {
    val uri = withContext(Dispatchers.Default) {
        val file = SharedFiles.cacheFile(context, "invite", "card.png")
        val bitmap = InviteCardRenderer.render(context, content, colors)
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        bitmap.recycle()
        SharedFiles.uri(context, file)
    }
    val send = Intent(Intent.ACTION_SEND).apply {
        type = "image/png"
        putExtra(Intent.EXTRA_STREAM, uri)
        putExtra(Intent.EXTRA_TEXT, message)
        putExtra(Intent.EXTRA_SUBJECT, content.headline)
        clipData = ClipData.newRawUri(content.headline, uri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    context.startActivity(Intent.createChooser(send, null))
}

// Port of iOS RoomInviteCardView at its 360×450 point size, drawn at 3× like RoomInviteCardRenderer.
// Always the light look, as iOS forces .light on the card.
object InviteCardRenderer {
    private const val SCALE = 3f
    private const val W = 360f
    private const val H = 450f
    private const val PAD = 26f
    private val Navy = 0xFF0F2E6B.toInt()
    private val Slate = 0xFF5B7099.toInt()
    private val Butter = 0xFFFFCE73.toInt()
    private val ButterInk = 0xFF7A5200.toInt()

    fun render(context: Context, content: InviteCardContent, colors: OneDayColors): Bitmap {
        val bitmap = Bitmap.createBitmap((W * SCALE).toInt(), (H * SCALE).toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        canvas.scale(SCALE, SCALE)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG)
        fill.shader = LinearGradient(0f, 0f, W, H, colors.brand.toArgb(), colors.brandLight.toArgb(), Shader.TileMode.CLAMP)
        canvas.drawRect(0f, 0f, W, H, fill)
        fill.shader = null

        val inner = W - PAD * 2
        var y = PAD
        if (drawFace(canvas, content, y)) y += 72f + 4f + 6f
        val onBrand = colors.onBrand
        y += drawText(canvas, "1Day", text(17f, 900, onBrand.copy(alpha = 0.85f)), inner, y, 1) + 6f
        val headerBottom = y + drawText(canvas, content.headline, text(24f, 800, onBrand), inner, y, 2)

        val panelInner = inner - 36f
        val title = layout(content.title, text(18f, 800, Color(Navy)), panelInner, 2)
        val label = layout(Strings.inviteCardCodeLabel, text(12f, 700, Color(Slate), spacing = 1.5f), panelInner, 1)
        val code = layout(content.code, text(46f, 800, colors.brandText, spacing = 8f, mono = true), panelInner, 1)
        val steps = layout(Strings.inviteCardSteps, text(13f, 600, Color(Slate)), panelInner, 4)
        val parts = listOf(title, label, code, steps)
        val panelHeight = 48f + parts.sumOf { it.height } + 12f * (parts.size - 1)
        val footerTop = H - PAD - 34f
        val panelTop = headerBottom + (footerTop - headerBottom - panelHeight) / 2
        fill.color = android.graphics.Color.WHITE
        canvas.drawRoundRect(RectF(PAD, panelTop, W - PAD, panelTop + panelHeight), 24f, 24f, fill)
        var py = panelTop + 24f
        parts.forEach { part ->
            canvas.save()
            canvas.translate(PAD + 18f, py)
            part.draw(canvas)
            canvas.restore()
            py += part.height + 12f
        }

        BitmapFactory.decodeResource(context.resources, R.drawable.mascot_cream)?.let { mascot ->
            drawCircleImage(canvas, mascot, W / 2, footerTop + 17f, 17f, 1f)
            mascot.recycle()
        }
        return bitmap
    }

    private fun drawFace(canvas: Canvas, content: InviteCardContent, top: Float): Boolean {
        val cx = W / 2
        val cy = top + 36f
        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = android.graphics.Color.WHITE }
        val photo = content.inviterAvatar?.takeIf { it.exists() }?.let { BitmapFactory.decodeFile(it.absolutePath) }
        if (photo != null) {
            canvas.drawCircle(cx, cy, 36f, ring)
            drawCircleImage(canvas, photo, cx, cy, 36f, 1.12f)
            photo.recycle()
        } else {
            val name = content.inviter?.trim()?.ifEmpty { null } ?: return false
            canvas.drawCircle(cx, cy, 36f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Butter })
            val initial = layout(name.take(1).uppercase(), text(30f, 800, Color(ButterInk)), 72f, 1)
            canvas.save()
            canvas.translate(cx - 36f, cy - initial.height / 2f)
            initial.draw(canvas)
            canvas.restore()
        }
        ring.style = Paint.Style.STROKE
        ring.strokeWidth = 3f
        canvas.drawCircle(cx, cy, 34.5f, ring)
        return true
    }

    // Fits the image inside the circle, then enlarges it a little, as iOS scaledToFit + scaleEffect does.
    private fun drawCircleImage(canvas: Canvas, image: Bitmap, cx: Float, cy: Float, radius: Float, zoom: Float) {
        canvas.save()
        canvas.clipPath(Path().apply { addCircle(cx, cy, radius, Path.Direction.CW) })
        val fit = minOf(radius * 2 / image.width, radius * 2 / image.height) * zoom
        val w = image.width * fit
        val h = image.height * fit
        canvas.drawBitmap(image, null, RectF(cx - w / 2, cy - h / 2, cx + w / 2, cy + h / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        canvas.restore()
    }

    private fun text(size: Float, weight: Int, color: Color, spacing: Float = 0f, mono: Boolean = false) =
        TextPaint(Paint.ANTI_ALIAS_FLAG).apply {
            textSize = size
            this.color = color.toArgb()
            typeface = Typeface.create(if (mono) Typeface.MONOSPACE else Typeface.SANS_SERIF, weight, false)
            letterSpacing = spacing / size
        }

    private fun layout(text: String, paint: TextPaint, width: Float, maxLines: Int): StaticLayout {
        // iOS minimumScaleFactor: a long title or code shrinks (to 60%) before it gets cut off.
        val base = paint.textSize
        while (paint.measureText(text) > width * maxLines && paint.textSize > base * 0.6f) paint.textSize -= 1f
        return StaticLayout.Builder.obtain(text, 0, text.length, paint, width.toInt())
            .setAlignment(Layout.Alignment.ALIGN_CENTER)
            .setMaxLines(maxLines)
            .setEllipsize(TextUtils.TruncateAt.END)
            .build()
    }

    private fun drawText(canvas: Canvas, text: String, paint: TextPaint, width: Float, top: Float, maxLines: Int): Float {
        val l = layout(text, paint, width, maxLines)
        canvas.save()
        canvas.translate(PAD, top)
        l.draw(canvas)
        canvas.restore()
        return l.height.toFloat()
    }
}
