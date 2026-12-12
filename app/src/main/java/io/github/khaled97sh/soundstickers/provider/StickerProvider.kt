package io.github.khaled97sh.soundstickers.provider

import android.content.ContentProvider
import android.content.ContentValues
import android.content.UriMatcher
import android.content.res.AssetFileDescriptor
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.os.ParcelFileDescriptor
import io.github.khaled97sh.soundstickers.BuildConfig
import io.github.khaled97sh.soundstickers.data.PackStore
import io.github.khaled97sh.soundstickers.data.StickerPack
import java.io.File

/**
 * The WhatsApp third-party sticker contract: WhatsApp queries pack metadata and sticker rows here,
 * then opens each image, tray icon and sound through stickers_asset/<pack>/<file>.
 * Packs are read from disk on every call, so edits show up without restarting the app.
 */
class StickerProvider : ContentProvider() {

    private lateinit var store: PackStore

    private val matcher = UriMatcher(UriMatcher.NO_MATCH).apply {
        addURI(AUTHORITY, METADATA, CODE_ALL)
        addURI(AUTHORITY, "$METADATA/*", CODE_ONE)
        addURI(AUTHORITY, "$STICKERS/*", CODE_STICKERS)
        addURI(AUTHORITY, "$STICKERS_ASSET/*/*", CODE_ASSET)
    }

    override fun onCreate(): Boolean {
        store = storeFor(context!!.filesDir)
        return true
    }

    override fun query(uri: Uri, projection: Array<out String>?, selection: String?, selectionArgs: Array<out String>?, sortOrder: String?): Cursor =
        when (matcher.match(uri)) {
            CODE_ALL -> metadata(store.list())
            CODE_ONE -> metadata(listOfNotNull(store.get(uri.lastPathSegment.orEmpty())))
            CODE_STICKERS -> stickers(store.get(uri.lastPathSegment.orEmpty()))
            else -> throw IllegalArgumentException("Unknown URI: $uri")
        }.also { it.setNotificationUri(context!!.contentResolver, uri) }

    private fun metadata(packs: List<StickerPack>): Cursor {
        val c = MatrixCursor(arrayOf(
            "sticker_pack_identifier", "sticker_pack_name", "sticker_pack_publisher", "sticker_pack_icon",
            "android_play_store_link", "ios_app_download_link", "sticker_pack_publisher_email",
            "sticker_pack_publisher_website", "sticker_pack_privacy_policy_website",
            "sticker_pack_license_agreement_website", "image_data_version",
            "whatsapp_will_not_cache_stickers", "animated_sticker_pack",
        ))
        packs.forEach { p ->
            c.addRow(arrayOf<Any>(p.id, p.name, p.publisher, p.tray, "", "", "", "", "", "", p.version.toString(), 0, if (p.animated) 1 else 0))
        }
        return c
    }

    private fun stickers(pack: StickerPack?): Cursor {
        val c = MatrixCursor(arrayOf("sticker_file_name", "sticker_emoji", "sticker_accessibility_text", "sticker_sound_file_name"))
        pack?.stickers?.forEach { s -> c.addRow(arrayOf<Any?>(s.image, s.emojis.joinToString(","), null, s.sound)) }
        return c
    }

    override fun getType(uri: Uri): String = when (matcher.match(uri)) {
        CODE_ALL -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$METADATA"
        CODE_ONE -> "vnd.android.cursor.item/vnd.$AUTHORITY.$METADATA"
        CODE_STICKERS -> "vnd.android.cursor.dir/vnd.$AUTHORITY.$STICKERS"
        CODE_ASSET -> mimeFor(uri.lastPathSegment.orEmpty())
        else -> throw IllegalArgumentException("Unknown URI: $uri")
    }

    override fun openAssetFile(uri: Uri, mode: String): AssetFileDescriptor? {
        if (matcher.match(uri) != CODE_ASSET) return null
        val f = assetFile(uri) ?: return null
        val pfd = ParcelFileDescriptor.open(f, ParcelFileDescriptor.MODE_READ_ONLY)
        return AssetFileDescriptor(pfd, 0, f.length())
    }

    /** Only files the pack lists can be opened: never an arbitrary path. */
    private fun assetFile(uri: Uri): File? {
        val seg = uri.pathSegments
        if (seg.size != 3) return null
        val (id, name) = seg[1] to seg[2]
        if (!PackStore.isSafeName(id) || !PackStore.isSafeName(name)) return null
        val pack = store.get(id) ?: return null
        val allowed = name == pack.tray || pack.stickers.any { it.image == name || it.sound == name }
        return store.file(id, name).takeIf { allowed && it.isFile }
    }

    override fun insert(uri: Uri, values: ContentValues?): Uri? = throw UnsupportedOperationException()
    override fun delete(uri: Uri, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()
    override fun update(uri: Uri, values: ContentValues?, selection: String?, selectionArgs: Array<out String>?): Int = throw UnsupportedOperationException()

    companion object {
        val AUTHORITY: String = BuildConfig.STICKER_AUTHORITY
        private const val METADATA = "metadata"
        private const val STICKERS = "stickers"
        private const val STICKERS_ASSET = "stickers_asset"
        private const val CODE_ALL = 1
        private const val CODE_ONE = 2
        private const val CODE_STICKERS = 3
        private const val CODE_ASSET = 4

        fun storeFor(filesDir: File) = PackStore(File(filesDir, "packs"))

        fun mimeFor(name: String) = when {
            name.endsWith(".png") -> "image/png"
            name.endsWith(".webp") -> "image/webp"
            name.endsWith(".m4a") -> "audio/mp4"
            else -> "audio/ogg"
        }
    }
}
