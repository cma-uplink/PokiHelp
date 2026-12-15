package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Sprites
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/**
 * The Showdown sprite folders. Entry order is download order: the small pixel sets first. The ani sets are stills for forms
 * with no gen5 file ([onlyIfMissing]: only ids recorded missing there are fetched), so the GIFs of every other form are never
 * downloaded.
 */
enum class SpriteSet(val folder: String, val ext: String = "png", val onlyIfMissing: SpriteSet? = null) {
    Gen5("gen5"), Gen5Shiny("gen5-shiny"), Ani("ani", "gif", Gen5), AniShiny("ani-shiny", "gif", Gen5Shiny), Home("home"), HomeShiny("home-shiny");

    /** The same URL [Sprites.gen5], [Sprites.animated] and [Sprites.home] build. */
    fun url(id: String): String = "${Sprites.BASE}/$folder/$id.$ext"
}

private val SAFE_ID = Regex("[a-z0-9-]+")

/** Ids become file names and data updates come from the network, so only plain `a-z0-9-` ids are stored. */
internal fun isSafeSpriteId(id: String): Boolean = SAFE_ID.matches(id)

/** The sprite ids the data needs, once each, unsafe ids dropped. */
fun spriteIds(data: GameData): List<String> = data.species.map { it.spriteId }.filter(::isSafeSpriteId).distinct()

private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
private val GIF_SIGNATURE = "GIF8".toByteArray()

/** Saved Pokémon pictures under [dir] (`noBackupFilesDir/sprites`, which the system never clears and Auto Backup skips): `<set>/<id>.<ext>` plus `<set>/missing.txt`. */
class SpriteStore(private val dir: File) {
    fun file(set: SpriteSet, id: String): File {
        require(isSafeSpriteId(id)) { "unsafe sprite id" }
        return File(dir, "${set.folder}/$id.${set.ext}")
    }

    /** The saved file for a Showdown sprite URL ([SpriteSet.url]); null when it isn't saved or isn't a sprite URL. */
    fun localFile(url: String): File? {
        val prefix = "${Sprites.BASE}/"
        if (!url.startsWith(prefix)) return null
        val parts = url.removePrefix(prefix).split('/', limit = 2)
        if (parts.size != 2) return null
        val set = SpriteSet.entries.firstOrNull { it.folder == parts[0] } ?: return null
        val id = parts[1].removeSuffix(".${set.ext}").takeIf { it != parts[1] && isSafeSpriteId(it) } ?: return null
        return file(set, id).takeIf { it.isFile }
    }
    private fun folder(set: SpriteSet) = File(dir, set.folder)
    private fun missingFile(set: SpriteSet) = File(dir, "${set.folder}/missing.txt")

    /** Finished pictures only: a `.png.part` file never counts. */
    fun savedIds(set: SpriteSet): Set<String> =
        folder(set).list()?.filter { it.endsWith(".${set.ext}") }?.map { it.removeSuffix(".${set.ext}") }?.toSet().orEmpty()

    /** Ids Showdown answered 404 for. */
    fun missingIds(set: SpriteSet): Set<String> =
        missingFile(set).takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.toSet().orEmpty()

    /** Writes `<id>.<ext>.part`, then renames it. False, with nothing saved, when [bytes] is not a PNG (GIF for ani) or the disk write fails. */
    fun save(set: SpriteSet, id: String, bytes: ByteArray): Boolean {
        if (!isSafeSpriteId(id)) return false
        val sig = if (set.ext == "gif") GIF_SIGNATURE else PNG_SIGNATURE
        if (bytes.size < sig.size || !bytes.copyOf(sig.size).contentEquals(sig)) return false
        val target = file(set, id)
        val part = File(target.path + ".part")
        return try {
            target.parentFile?.mkdirs()
            FileOutputStream(part).use { it.write(bytes); it.fd.sync() } // on disk before the rename, so a power cut never leaves a truncated .png
            part.renameTo(target).also { if (!it) part.delete() }
        } catch (e: IOException) {
            part.delete()
            false
        }
    }

    /** A 404: never asked for again. Gen5 and ani ids also join [Sprites.isGen5Missing] at once. */
    @Synchronized
    fun recordMissing(set: SpriteSet, id: String) {
        if (!isSafeSpriteId(id)) return
        try {
            missingFile(set).apply { parentFile?.mkdirs() }.appendText("$id\n")
        } catch (e: IOException) {
            // Not recorded: the next pass asks again and gets the same 404.
        }
        if (set != SpriteSet.Home && set != SpriteSet.HomeShiny) Sprites.markGen5Missing(set.url(id))
    }

    /** Startup: known gen5 and ani 404s from earlier runs, so slots go straight to their fallback. */
    fun seedGen5Missing() {
        for (set in SpriteSet.entries - SpriteSet.Home - SpriteSet.HomeShiny) missingIds(set).forEach { Sprites.markGen5Missing(set.url(it)) }
    }

    /** Leftovers from an interrupted write. */
    fun deleteParts() {
        for (set in SpriteSet.entries) folder(set).listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun bytesSaved(): Long = SpriteSet.entries.sumOf { set ->
        folder(set).listFiles { f -> f.name.endsWith(".${set.ext}") }?.sumOf { it.length() } ?: 0L
    }

    /** The [ids] (safe, once each) [set] holds: all of them, or for an ani set only those missing from its gen5 set. */
    fun candidates(set: SpriteSet, ids: List<String>): List<String> {
        val safe = ids.filter(::isSafeSpriteId).distinct()
        return set.onlyIfMissing?.let { missingIds(it) }?.let { m -> safe.filter { it in m } } ?: safe
    }

    /**
     * What is still to fetch for [ids], in download order. Saved and recorded-missing pictures are done. An ani still is
     * wanted once its gen5 404 is recorded, so a form found missing in this pass gets its still on the next pass.
     */
    fun wanted(ids: List<String>): List<Pair<SpriteSet, String>> = SpriteSet.entries.flatMap { set ->
        val done = savedIds(set) + missingIds(set)
        candidates(set, ids).filterNot { it in done }.map { set to it }
    }
}
