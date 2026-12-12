package io.github.khaled97sh.soundstickers.video

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.RectF
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import io.github.khaled97sh.soundstickers.image.StickerImage
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.math.max
import kotlin.math.min

/** Turns a part of a video into an animated WebP sticker that fits WhatsApp's 500 KB / 10 s rules. */
object StickerVideo {
    /** 10 frames a second: the best look that still fits 500 KB for a few seconds. */
    const val FRAME_MS = 100
    const val MIN_MS = 500L
    const val SIZE = StickerImage.SIZE

    class Meta(val durationMs: Long, val hasAudio: Boolean)

    fun meta(ctx: Context, uri: Uri): Meta {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val d = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
            val a = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_HAS_AUDIO) == "yes"
            return Meta(d, a)
        } finally { r.release() }
    }

    /** One 512x512 picture (centre-cropped) from the video at [ms], for previews. */
    fun frameAt(ctx: Context, uri: Uri, ms: Long): Bitmap? {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            return grab(r, ms)?.let(::square)
        } finally { r.release() }
    }

    /**
     * Saves the frames of [startMs, startMs + count * FRAME_MS) as JPEG files in [dir].
     * Files, not bitmaps, so a 10 s clip never fills the memory.
     */
    fun extract(ctx: Context, uri: Uri, startMs: Long, count: Int, dir: File, onProgress: (Int) -> Unit): List<File> {
        dir.mkdirs()
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            val files = ArrayList<File>(count)
            var last: Bitmap? = null
            for (i in 0 until count) {
                val frame = grab(r, startMs + i * FRAME_MS.toLong())?.let(::square) ?: last ?: error("could not read the video")
                last = frame
                val f = File(dir, "f%03d.jpg".format(i))
                f.outputStream().use { frame.compress(Bitmap.CompressFormat.JPEG, 94, it) }
                files += f
                onProgress(i + 1)
            }
            return files
        } finally { r.release() }
    }

    private fun grab(r: MediaMetadataRetriever, ms: Long): Bitmap? {
        val w = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 0
        val h = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 0
        val rot = r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_VIDEO_ROTATION)?.toIntOrNull() ?: 0
        val (dw, dh) = if (rot == 90 || rot == 270) h to w else w to h
        val t = ms * 1000
        if (dw <= 0 || dh <= 0) return r.getFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST)
        val s = max(1f, min(dw, dh) / SIZE.toFloat())   // shrink so the short side is about 512
        return r.getScaledFrameAtTime(t, MediaMetadataRetriever.OPTION_CLOSEST, (dw / s).toInt(), (dh / s).toInt())
    }

    /** Centre-crops to a 512x512 square, so the video fills the whole sticker. */
    private fun square(src: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(SIZE, SIZE, Bitmap.Config.ARGB_8888)
        val s = max(SIZE.toFloat() / src.width, SIZE.toFloat() / src.height)
        val w = src.width * s; val h = src.height * s
        Canvas(out).drawBitmap(src, null, RectF((SIZE - w) / 2, (SIZE - h) / 2, (SIZE + w) / 2, (SIZE + h) / 2), Paint(Paint.FILTER_BITMAP_FLAG))
        return out
    }

    /** How many frames a cut of [ms] milliseconds gives (at least 2, never past 10 s). */
    fun frameCount(ms: Long): Int = (ms / FRAME_MS).toInt().coerceIn(2, (AnimatedWebp.MAX_MS / FRAME_MS).toInt())

    // Tries the best-looking settings first: full frame rate with falling quality, then every 2nd frame, then every 3rd...
    private val TIERS = listOf(
        1 to 72, 1 to 58, 1 to 45, 1 to 34,
        2 to 58, 2 to 45, 2 to 34, 2 to 24,
        3 to 45, 3 to 34, 3 to 24, 3 to 16, 3 to 10,
    )

    /** Picks the best setting that fits in 500 KB, or fails with a plain message to cut a shorter part. */
    fun encode(files: List<File>, tooBig: () -> Throwable, onTier: (Int) -> Unit = {}): ByteArray {
        val sample = listOf(0, files.size / 2, files.lastIndex).distinct().map { BitmapFactory.decodeFile(files[it].path) }
        TIERS.forEachIndexed { n, (every, q) ->
            val kept = (files.indices step every).count()
            val per = sample.map { webp(it, q).size }.average()
            // The sample tells us which settings are hopeless, so we skip them without a full pass.
            if (per * kept * 0.97 > AnimatedWebp.MAX_BYTES * 1.3) return@forEachIndexed
            onTier(n)
            val stills = (files.indices step every).map { webp(BitmapFactory.decodeFile(files[it].path), q) }
            if (stills.size < 2) return@forEachIndexed
            val out = AnimatedWebp.mux(stills, List(stills.size) { FRAME_MS * every }, SIZE, SIZE)
            if (out.size <= AnimatedWebp.MAX_BYTES) return out
        }
        throw tooBig()
    }

    @Suppress("DEPRECATION")
    private fun webp(b: Bitmap, q: Int): ByteArray = ByteArrayOutputStream().also {
        b.compress(if (Build.VERSION.SDK_INT >= 30) Bitmap.CompressFormat.WEBP_LOSSY else Bitmap.CompressFormat.WEBP, q, it)
    }.toByteArray()
}
