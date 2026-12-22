package com.cassie.oneday.data.avatar

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Rect
import android.graphics.RectF
import android.net.Uri
import java.io.ByteArrayOutputStream
import kotlin.math.min

// iOS cuts the head out on device; Android has no built-in equivalent without ML Kit, so this
// keeps the same sticker look (round face, white rim, transparent outside) from a centre crop.
object AvatarMaker {
    private const val SIDE = 512
    private const val RIM = 0.05f

    fun fromUri(context: Context, uri: Uri): ByteArray {
        val source = ImageDecoder.createSource(context.contentResolver, uri)
        val photo = ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val scale = SIDE * 2f / min(info.size.width, info.size.height)
            if (scale < 1f) decoder.setTargetSize((info.size.width * scale).toInt(), (info.size.height * scale).toInt())
        }
        return sticker(photo)
    }

    private fun sticker(photo: Bitmap): ByteArray {
        val out = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
        val radius = SIDE / 2f
        paint.color = android.graphics.Color.WHITE
        canvas.drawCircle(radius, radius, radius, paint)

        val inset = SIDE * RIM
        val face = RectF(inset, inset, SIDE - inset, SIDE - inset)
        canvas.save()
        canvas.clipPath(Path().apply { addOval(face, Path.Direction.CW) })
        val side = min(photo.width, photo.height)
        val crop = Rect((photo.width - side) / 2, (photo.height - side) / 2, (photo.width + side) / 2, (photo.height + side) / 2)
        canvas.drawBitmap(photo, crop, face, paint)
        canvas.restore()

        return ByteArrayOutputStream().use { stream ->
            out.compress(Bitmap.CompressFormat.PNG, 100, stream)
            stream.toByteArray()
        }
    }
}
