package io.github.khaled97sh.soundstickers.provider

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri

/** Everything about talking to WhatsApp (consumer and Business). */
object WhatsApp {
    const val CONSUMER = "com.whatsapp"
    const val BUSINESS = "com.whatsapp.w4b"
    private val APPS = listOf(CONSUMER, BUSINESS)

    /** First versions that play sticker sounds (WhatsApp's sticker README). */
    private const val SOUND_MIN_ANDROID = "2.26.48.10"

    fun installed(ctx: Context): List<String> = APPS.filter { pkg ->
        try { ctx.packageManager.getApplicationInfo(pkg, 0).enabled } catch (_: PackageManager.NameNotFoundException) { false }
    }

    fun versionName(ctx: Context, pkg: String): String? =
        try { ctx.packageManager.getPackageInfo(pkg, 0).versionName } catch (_: PackageManager.NameNotFoundException) { null }

    /** True when every installed WhatsApp can play sounds. */
    fun supportsSound(ctx: Context): Boolean =
        installed(ctx).all { pkg -> versionName(ctx, pkg)?.let { atLeast(it, SOUND_MIN_ANDROID) } ?: false }

    /** Asks WhatsApp whether it already has the pack. Null when it cannot tell (old WhatsApp). */
    fun isAdded(ctx: Context, pkg: String, packId: String): Boolean? {
        val authority = "$pkg.provider.sticker_whitelist_check"
        if (ctx.packageManager.resolveContentProvider(authority, 0) == null) return null
        val uri = Uri.Builder().scheme("content").authority(authority).appendPath("is_whitelisted")
            .appendQueryParameter("authority", StickerProvider.AUTHORITY)
            .appendQueryParameter("identifier", packId).build()
        return runCatching {
            ctx.contentResolver.query(uri, null, null, null, null)?.use { c ->
                c.moveToFirst() && c.getInt(c.getColumnIndexOrThrow("result")) == 1
            } ?: false
        }.getOrNull()
    }

    /** The installed WhatsApp apps that do not have the pack yet. */
    fun missingIn(ctx: Context, packId: String): List<String> =
        installed(ctx).filter { isAdded(ctx, it, packId) != true }

    fun addIntent(packId: String, packName: String, pkg: String?): Intent =
        Intent("com.whatsapp.intent.action.ENABLE_STICKER_PACK").apply {
            putExtra("sticker_pack_id", packId)
            putExtra("sticker_pack_authority", StickerProvider.AUTHORITY)
            putExtra("sticker_pack_name", packName)
            if (pkg != null) setPackage(pkg)
        }

    /** Compares dotted versions like 2.26.48.10 number by number. */
    fun atLeast(version: String, min: String): Boolean {
        val a = version.split('.', '-', ' ').map { it.toIntOrNull() ?: 0 }
        val b = min.split('.').map { it.toInt() }
        for (i in b.indices) {
            val x = a.getOrElse(i) { 0 }
            if (x != b[i]) return x > b[i]
        }
        return true
    }
}
