package io.github.khaled97sh.soundstickers.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class Sticker(
    val image: String,
    val sound: String?,
    val emojis: List<String>,
)

data class StickerPack(
    val id: String,
    val name: String,
    val publisher: String,
    /** Bumped on every change so WhatsApp knows to fetch the pack again. */
    val version: Int,
    val stickers: List<Sticker>,
    val nextIndex: Int,
    /** Animated packs hold only animated WebP stickers; WhatsApp does not allow mixing. */
    val animated: Boolean = false,
) {
    val tray: String get() = TRAY_FILE

    companion object {
        const val TRAY_FILE = "tray.png"
        const val MIN_STICKERS = 3
        const val MAX_STICKERS = 30
    }
}

/**
 * Packs live in [root]/<pack id>/: pack.json, tray.png, s_<n>.webp and s_<n>.opus.
 * Plain files, no database: the content provider reads the same folders WhatsApp asks for.
 */
class PackStore(private val root: File) {

    init { root.mkdirs() }

    fun dir(id: String) = File(root, id)

    fun file(id: String, name: String) = File(dir(id), name)

    @Synchronized
    fun list(): List<StickerPack> =
        (root.listFiles() ?: emptyArray())
            .filter { it.isDirectory }
            .mapNotNull { load(it.name) }
            .sortedByDescending { it.id }

    @Synchronized
    fun get(id: String): StickerPack? = if (isSafeName(id)) load(id) else null

    @Synchronized
    fun create(name: String, publisher: String, animated: Boolean = false): StickerPack {
        var id = "pack_" + System.currentTimeMillis()
        while (dir(id).exists()) id += "_"
        val pack = StickerPack(id, name.trim(), publisher.trim(), 1, emptyList(), 1, animated)
        dir(id).mkdirs()
        save(pack)
        return pack
    }

    @Synchronized
    fun rename(id: String, name: String, publisher: String) {
        val p = load(id) ?: return
        save(p.copy(name = name.trim(), publisher = publisher.trim(), version = p.version + 1))
    }

    /**
     * Copies a finished sticker into the pack. [webp] is the 512x512 image, [opus] the optional sound.
     * [makeTray] turns the first sticker's image into tray.png bytes.
     */
    @Synchronized
    fun addSticker(id: String, webp: ByteArray, opus: ByteArray?, emojis: List<String>, makeTray: (ByteArray) -> ByteArray): StickerPack {
        val p = load(id) ?: error("Pack not found")
        require(p.stickers.size < StickerPack.MAX_STICKERS) { "Pack is full" }
        val n = p.nextIndex
        val image = "s_$n.webp"
        file(id, image).writeBytes(webp)
        val sound = opus?.let { "s_$n.opus".also { name -> file(id, name).writeBytes(it) } }
        val updated = p.copy(
            stickers = p.stickers + Sticker(image, sound, emojis),
            version = p.version + 1,
            nextIndex = n + 1,
        )
        if (p.stickers.isEmpty()) file(id, StickerPack.TRAY_FILE).writeBytes(makeTray(webp))
        save(updated)
        return updated
    }

    @Synchronized
    fun removeSticker(id: String, image: String, makeTray: (ByteArray) -> ByteArray): StickerPack? {
        val p = load(id) ?: return null
        val s = p.stickers.firstOrNull { it.image == image } ?: return p
        val rest = p.stickers - s
        file(id, s.image).delete()
        s.sound?.let { file(id, it).delete() }
        if (rest.isEmpty()) file(id, StickerPack.TRAY_FILE).delete()
        else if (p.stickers.first() == s) file(id, StickerPack.TRAY_FILE).writeBytes(makeTray(file(id, rest.first().image).readBytes()))
        val updated = p.copy(stickers = rest, version = p.version + 1)
        save(updated)
        return updated
    }

    @Synchronized
    fun delete(id: String) {
        if (isSafeName(id)) dir(id).deleteRecursively()
    }

    private fun load(id: String): StickerPack? {
        val f = file(id, "pack.json")
        if (!f.exists()) return null
        return runCatching { fromJson(JSONObject(f.readText())) }.getOrNull()
    }

    private fun save(p: StickerPack) {
        val f = file(p.id, "pack.json")
        val tmp = File(f.parentFile, "pack.json.tmp")
        tmp.writeText(toJson(p).toString(2))
        if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
    }

    companion object {
        /** Pack ids and file names never contain path parts. */
        fun isSafeName(s: String) = s.isNotEmpty() && s.length <= 128 && !s.contains('/') && !s.contains("..") && !s.contains('\\')

        fun toJson(p: StickerPack) = JSONObject().apply {
            put("id", p.id); put("name", p.name); put("publisher", p.publisher)
            put("version", p.version); put("nextIndex", p.nextIndex); put("animated", p.animated)
            put("stickers", JSONArray().apply {
                p.stickers.forEach { s ->
                    put(JSONObject().apply {
                        put("image", s.image)
                        if (s.sound != null) put("sound", s.sound)
                        put("emojis", JSONArray(s.emojis))
                    })
                }
            })
        }

        fun fromJson(o: JSONObject): StickerPack {
            val arr = o.getJSONArray("stickers")
            val stickers = (0 until arr.length()).map { i ->
                val s = arr.getJSONObject(i)
                val em = s.getJSONArray("emojis")
                Sticker(
                    image = s.getString("image"),
                    sound = if (s.has("sound")) s.getString("sound") else null,
                    emojis = (0 until em.length()).map { em.getString(it) },
                )
            }
            return StickerPack(
                id = o.getString("id"),
                name = o.getString("name"),
                publisher = o.getString("publisher"),
                version = o.getInt("version"),
                stickers = stickers,
                nextIndex = o.optInt("nextIndex", stickers.size + 1),
                animated = o.optBoolean("animated", false),
            )
        }
    }
}
