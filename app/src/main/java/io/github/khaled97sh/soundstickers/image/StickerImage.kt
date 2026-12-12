package io.github.khaled97sh.soundstickers.image

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ImageDecoder
import android.graphics.Paint
import android.graphics.Rect
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import java.io.ByteArrayOutputStream

/** Turns photos and text into stickers that pass WhatsApp's image rules. */
object StickerImage {
    const val SIZE = 512
    const val MAX_WEBP = 100 * 1024
    private const val MARGIN = 16
    private const val TRAY = 96
    private const val MAX_TRAY = 50 * 1024

    /** Loads any picked image, already scaled down near sticker size. */
    fun load(ctx: Context, uri: Uri): Bitmap {
        val src = ImageDecoder.createSource(ctx.contentResolver, uri)
        return ImageDecoder.decodeBitmap(src) { dec, info, _ ->
            dec.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            val w = info.size.width; val h = info.size.height
            val scale = maxOf(1, minOf(w, h) / (SIZE * 2))
            if (scale > 1) dec.setTargetSize(w / scale, h / scale)
        }
    }

    /** Fits the image inside a transparent 512x512 square with a small margin. */
    fun fit(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val box = SIZE - 2 * MARGIN
        val s = minOf(box.toFloat() / src.width, box.toFloat() / src.height)
        val w = src.width * s; val h = src.height * s
        val dst = RectF((SIZE - w) / 2, (SIZE - h) / 2, (SIZE + w) / 2, (SIZE + h) / 2)
        Canvas(out).drawBitmap(src, Rect(0, 0, src.width, src.height), dst, Paint(Paint.FILTER_BITMAP_FLAG or Paint.ANTI_ALIAS_FLAG))
        return out
    }

    /** Big outlined text or emoji on a transparent square, auto-sized to fill it. */
    fun text(text: String, color: Int): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val box = SIZE - 2 * MARGIN - 16
        val fill = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { this.color = color; typeface = Typeface.DEFAULT_BOLD }
        var size = 220f
        var layout: StaticLayout
        while (true) {
            fill.textSize = size
            layout = StaticLayout.Builder.obtain(text, 0, text.length, fill, box).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
            val widest = (0 until layout.lineCount).maxOfOrNull { layout.getLineWidth(it) } ?: 0f
            if ((layout.height <= box && widest <= box) || size <= 24f) break
            size *= 0.9f
        }
        val stroke = TextPaint(fill).apply {
            style = Paint.Style.STROKE; strokeWidth = size / 7; strokeJoin = Paint.Join.ROUND
            this.color = if (Color.luminance(color) > 0.5f) Color.BLACK else Color.WHITE
        }
        val outline = StaticLayout.Builder.obtain(text, 0, text.length, stroke, box).setAlignment(Layout.Alignment.ALIGN_CENTER).build()
        val c = Canvas(out)
        c.translate((SIZE - box) / 2f, (SIZE - layout.height) / 2f)
        outline.draw(c)
        layout.draw(c)
        return out
    }

    /** WebP at the best quality that still fits in 100 KB. */
    fun webp(bmp: Bitmap): ByteArray {
        var q = 92
        while (true) {
            val bytes = compress(bmp, webpFormat(), q)
            if (bytes.size <= MAX_WEBP || q <= 10) return bytes
            q -= 8
        }
    }

    /** tray.png for the pack: 96x96 PNG under 50 KB. */
    fun tray(webp: ByteArray): ByteArray {
        val src = BitmapFactory.decodeByteArray(webp, 0, webp.size)
        var side = TRAY
        while (true) {
            val bytes = compress(Bitmap.createScaledBitmap(src, side, side, true), Bitmap.CompressFormat.PNG, 100)
            if (bytes.size <= MAX_TRAY || side <= 32) return bytes
            side -= 16
        }
    }

    @Suppress("DEPRECATION")
    private fun webpFormat() = if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP

    private fun compress(b: Bitmap, f: Bitmap.CompressFormat, q: Int) =
        ByteArrayOutputStream().also { b.compress(f, q, it) }.toByteArray()
}
