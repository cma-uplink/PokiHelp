package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Sprites
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

/** The four Showdown sprite folders. Entry order is download order: the small pixel sets first. */
enum class SpriteSet(val folder: String) {
    Gen5("gen5"), Gen5Shiny("gen5-shiny"), Home("home"), HomeShiny("home-shiny");

    /** The same URL [Sprites.gen5] and [Sprites.home] build. */
    fun url(id: String): String = "${Sprites.BASE}/$folder/$id.png"
}

private val SAFE_ID = Regex("[a-z0-9-]+")

/** Ids become file names and data updates come from the network, so only plain `a-z0-9-` ids are stored. */
internal fun isSafeSpriteId(id: String): Boolean = SAFE_ID.matches(id)

/** The sprite ids the data needs, once each, unsafe ids dropped. */
fun spriteIds(data: GameData): List<String> = data.species.map { it.spriteId }.filter(::isSafeSpriteId).distinct()

private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)

/** Saved Pokémon pictures under [dir] (`noBackupFilesDir/sprites`, which the system never clears and Auto Backup skips): `<set>/<id>.png` plus `<set>/missing.txt`. */
class SpriteStore(private val dir: File) {
    fun file(set: SpriteSet, id: String): File {
        require(isSafeSpriteId(id)) { "unsafe sprite id" }
        return File(dir, "${set.folder}/$id.png")
    }

    /** The saved file for a Showdown sprite URL ([SpriteSet.url]); null when it isn't saved or isn't a sprite URL. */
    fun localFile(url: String): File? {
        val prefix = "${Sprites.BASE}/"
        if (!url.startsWith(prefix)) return null
        val parts = url.removePrefix(prefix).split('/', limit = 2)
        if (parts.size != 2) return null
        val set = SpriteSet.entries.firstOrNull { it.folder == parts[0] } ?: return null
        val id = parts[1].removeSuffix(".png").takeIf { it != parts[1] && isSafeSpriteId(it) } ?: return null
        return file(set, id).takeIf { it.isFile }
    }
    private fun folder(set: SpriteSet) = File(dir, set.folder)
    private fun missingFile(set: SpriteSet) = File(dir, "${set.folder}/missing.txt")

    /** Finished pictures only: a `.png.part` file never counts. */
    fun savedIds(set: SpriteSet): Set<String> =
        folder(set).list()?.filter { it.endsWith(".png") }?.map { it.removeSuffix(".png") }?.toSet().orEmpty()

    /** Ids Showdown answered 404 for. */
    fun missingIds(set: SpriteSet): Set<String> =
        missingFile(set).takeIf { it.isFile }?.readLines()?.filter { it.isNotBlank() }?.toSet().orEmpty()

    /** Writes `<id>.png.part`, then renames it. False, with nothing saved, when [bytes] is not a PNG or the disk write fails. */
    fun save(set: SpriteSet, id: String, bytes: ByteArray): Boolean {
        if (!isSafeSpriteId(id)) return false
        if (bytes.size < PNG_SIGNATURE.size || !bytes.copyOf(PNG_SIGNATURE.size).contentEquals(PNG_SIGNATURE)) return false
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

    /** A 404: never asked for again. Gen5 ids also join [Sprites.isGen5Missing] at once. */
    @Synchronized
    fun recordMissing(set: SpriteSet, id: String) {
        if (!isSafeSpriteId(id)) return
        try {
            missingFile(set).apply { parentFile?.mkdirs() }.appendText("$id\n")
        } catch (e: IOException) {
            // Not recorded: the next pass asks again and gets the same 404.
        }
        if (set == SpriteSet.Gen5 || set == SpriteSet.Gen5Shiny) Sprites.markGen5Missing(set.url(id))
    }

    /** Startup: known gen5 404s from earlier runs, so slots go straight to the HOME picture. */
    fun seedGen5Missing() {
        for (set in listOf(SpriteSet.Gen5, SpriteSet.Gen5Shiny)) missingIds(set).forEach { Sprites.markGen5Missing(set.url(it)) }
    }

    /** Leftovers from an interrupted write. */
    fun deleteParts() {
        for (set in SpriteSet.entries) folder(set).listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    fun bytesSaved(): Long = SpriteSet.entries.sumOf { set ->
        folder(set).listFiles { f -> f.name.endsWith(".png") }?.sumOf { it.length() } ?: 0L
    }

    /** What is still to fetch for [ids] (once each, unsafe ids dropped), in download order. Saved and recorded-missing pictures are done. */
    fun wanted(ids: List<String>): List<Pair<SpriteSet, String>> {
        val safe = ids.filter(::isSafeSpriteId).distinct()
        return SpriteSet.entries.flatMap { set ->
            val done = savedIds(set) + missingIds(set)
            safe.filterNot { it in done }.map { set to it }
        }
    }
}
