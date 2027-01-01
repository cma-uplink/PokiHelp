package app.pokihelp.core.data.sprites

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.Sprites
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicLong

/**
 * The Showdown sprite folders, in download order. A set with [fallbackFor] holds the stand-in pictures of the forms that set
 * has no file for: the ani stills, and the HOME renders, which Download now also saves for every form.
 */
enum class SpriteSet(val folder: String, val ext: String = "png", val fallbackFor: SpriteSet? = null) {
    Gen5("gen5"), Ani("ani", "gif", Gen5), Gen5Shiny("gen5-shiny"), AniShiny("ani-shiny", "gif", Gen5Shiny),
    Home("home", fallbackFor = Gen5), HomeShiny("home-shiny", fallbackFor = Gen5Shiny);

    val isHome: Boolean get() = folder.startsWith("home")

    /** The same URL [Sprites.gen5], [Sprites.animated] and [Sprites.home] build. */
    fun url(id: String): String = "${Sprites.BASE}/$folder/$id.$ext"
}

/** A remembered 404 is asked again after this long, and after any data update. */
internal const val RECHECK_MS = 7 * 24 * 60 * 60_000L

/** A 404 Showdown answered at [at] (epoch ms) while the app held data version [version]. */
internal data class Missing(val at: Long, val version: Long) {
    /** Also due when the clock went back, so a wrong date can't make it permanent. */
    fun due(now: Long, dataVersion: Long) = version != dataVersion || now - at !in 0 until RECHECK_MS
}

private val SAFE_ID = Regex("[a-z0-9-]+")

/** Ids become file names and data updates come from the network, so only plain `a-z0-9-` ids are stored. */
internal fun isSafeSpriteId(id: String): Boolean = SAFE_ID.matches(id)

/** The sprite ids the data needs, once each, unsafe ids dropped. */
fun spriteIds(data: GameData): List<String> = data.species.map { it.spriteId }.filter(::isSafeSpriteId).distinct()

private val PNG_SIGNATURE = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A)
private val GIF_SIGNATURE = "GIF8".toByteArray()

internal fun ByteArray.isPng() = startsWith(PNG_SIGNATURE)
private fun ByteArray.startsWith(sig: ByteArray) = size >= sig.size && copyOf(sig.size).contentEquals(sig)

/** Saved Pokémon pictures under [dir] (`noBackupFilesDir/sprites`, which the system never clears and Auto Backup skips): `<set>/<id>.<ext>` plus `<set>/missing.txt`. */
class SpriteStore(private val dir: File) {
    /**
     * Saved ids per set: read from disk once per set (the app start [warm]s them off the main thread), then kept in step by
     * [save]. Coil maps every sprite request on the main thread, so [localFile] answers from here instead of a file check.
     */
    private val savedCache = ConcurrentHashMap<SpriteSet, MutableSet<String>>()
    private fun savedSet(set: SpriteSet): MutableSet<String> = savedCache.computeIfAbsent(set) { concurrentSet(savedIds(it)) }

    /** Reads every set's saved ids; call off the main thread. */
    fun warm() { SpriteSet.entries.forEach(::savedSet) }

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
        return file(set, id).takeIf { id in savedSet(set) }
    }
    private fun folder(set: SpriteSet) = File(dir, set.folder)
    private fun missingFile(set: SpriteSet) = File(dir, "${set.folder}/missing.txt")

    /** Finished pictures only: a `.png.part` file never counts. */
    fun savedIds(set: SpriteSet): Set<String> =
        folder(set).list()?.filter { it.endsWith(".${set.ext}") }?.map { it.removeSuffix(".${set.ext}") }?.toSet().orEmpty()

    /**
     * The 404s remembered for [set], one `id time dataVersion` line each. A bare id (an older app) has no time, so it is due
     * at once; a last line with no line end was cut off mid-write and is ignored.
     */
    internal fun missing(set: SpriteSet): Map<String, Missing> {
        val text = missingFile(set).takeIf { it.isFile }?.readText() ?: return emptyMap()
        return text.substringBeforeLast('\n', "").lines().mapNotNull { line ->
            val p = line.trim().split(' ')
            if (!isSafeSpriteId(p[0])) null else p[0] to Missing(p.getOrNull(1)?.toLongOrNull() ?: 0L, p.getOrNull(2)?.toLongOrNull() ?: -1L)
        }.toMap()
    }

    fun missingIds(set: SpriteSet): Set<String> = missing(set).keys

    /** The whole file through a `.part`, so it is never half written. An IOException loses nothing: the next pass asks again. */
    private fun writeMissing(set: SpriteSet, entries: Map<String, Missing>) {
        val target = missingFile(set)
        val part = File(target.path + ".part")
        try {
            target.parentFile?.mkdirs()
            part.writeText(entries.entries.joinToString("") { (id, m) -> "$id ${m.at} ${m.version}\n" })
            Files.move(part.toPath(), target.toPath(), StandardCopyOption.REPLACE_EXISTING) // renameTo may refuse to replace a file
        } catch (e: IOException) {
            part.delete()
        }
    }

    /** Writes `<id>.<ext>.part`, then renames it. False, with nothing saved, when [bytes] is not a PNG (GIF for ani) or the disk write fails. */
    fun save(set: SpriteSet, id: String, bytes: ByteArray): Boolean {
        if (!isSafeSpriteId(id)) return false
        if (!bytes.startsWith(if (set.ext == "gif") GIF_SIGNATURE else PNG_SIGNATURE)) return false
        val target = file(set, id)
        val part = File(target.path + ".part")
        return try {
            target.parentFile?.mkdirs()
            FileOutputStream(part).use { it.write(bytes); it.fd.sync() } // on disk before the rename, so a power cut never leaves a truncated .png
            part.renameTo(target).also { if (it) { savedSet(set) += id; forgetMissing(set, id) } else part.delete() }
        } catch (e: IOException) {
            part.delete()
            false
        }
    }

    /** The picture exists after all (new on Showdown, or the 404 was wrong). */
    @Synchronized
    private fun forgetMissing(set: SpriteSet, id: String) {
        val known = missing(set)
        if (id in known) writeMissing(set, known - id)
        Sprites.clearGen5Missing(set.url(id))
    }

    /** A verified 404, asked again when it is [Missing.due]. Gen5 and ani ids also join [Sprites.isGen5Missing] until then. */
    @Synchronized
    fun recordMissing(set: SpriteSet, id: String, dataVersion: Long, now: Long = System.currentTimeMillis()) {
        if (!isSafeSpriteId(id)) return
        writeMissing(set, missing(set) + (id to Missing(now, dataVersion)))
        if (!set.isHome) Sprites.markGen5Missing(set.url(id), now + RECHECK_MS)
    }

    /** Startup: gen5 and ani 404s from earlier runs that still hold, so slots go straight to their fallback. */
    fun seedGen5Missing() {
        for (set in SpriteSet.entries.filterNot { it.isHome }) missing(set).forEach { (id, m) -> Sprites.markGen5Missing(set.url(id), m.at + RECHECK_MS) }
    }

    /** Leftovers from an interrupted write. */
    fun deleteParts() {
        for (set in SpriteSet.entries) folder(set).listFiles { f -> f.name.endsWith(".part") }?.forEach { it.delete() }
    }

    private val askedFile = File(dir, "download-all")

    /** True from Download now until it finishes or is stopped, also after the app was closed halfway. */
    var askedForAll: Boolean
        get() = askedFile.exists()
        set(asked) { runCatching { if (asked) { dir.mkdirs(); askedFile.createNewFile() } else askedFile.delete() } }

    fun bytesSaved(): Long = SpriteSet.entries.sumOf { set ->
        folder(set).listFiles { f -> f.name.endsWith(".${set.ext}") }?.sumOf { it.length() } ?: 0L
    }

    /** What is on disk for [ids], read once at the start of a pass. */
    internal fun shelf(ids: List<String>, dataVersion: Long, now: Long = System.currentTimeMillis()): SpriteShelf {
        val missing = SpriteSet.entries.associateWith(::missing)
        return SpriteShelf(
            ids, SpriteSet.entries.associateWith { concurrentSet(savedIds(it)) }, missing.mapValues { concurrentSet(it.value.keys) },
            missing.mapValues { (_, m) -> concurrentSet(m.filterValues { it.due(now, dataVersion) }.keys) }, AtomicLong(bytesSaved()),
        )
    }
}

private fun concurrentSet(ids: Set<String>): MutableSet<String> = ConcurrentHashMap.newKeySet<String>().apply { addAll(ids) }

/** Average bytes per HOME picture asked for, the forms with none included (16.4 MB over 800, measured 2026-12-15): sizes the Settings row. */
internal const val HOME_AVG_BYTES = 20_600L

/** Files a full pass (Download now) counts per form: gen5, gen5-shiny, HOME and HOME shiny (stand-ins count with their form). */
internal const val FULL_PICTURES_PER_FORM = 4

/** One pass's view of the disk, kept current as pictures arrive. [full]: every HOME render too (Download now). */
internal class SpriteShelf(
    private val ids: List<String>,
    private val saved: Map<SpriteSet, MutableSet<String>>,
    private val missing: Map<SpriteSet, MutableSet<String>>,
    private val due: Map<SpriteSet, MutableSet<String>>,
    private val bytes: AtomicLong,
) {
    private fun candidates(set: SpriteSet, full: Boolean): List<String> =
        (if (set.fallbackFor == null || full && set.isHome) ids else ids.filter { it in missing.getValue(set.fallbackFor) }).filter { exists(set, it) }

    private fun exists(set: SpriteSet, id: String) = !set.isHome || Sprites.hasHome(id)
    private fun settled(set: SpriteSet, id: String) = id in saved.getValue(set) || id in missing.getValue(set) || !exists(set, id)

    /** What [set] still has to ask for, in data order: pictures never answered, and remembered 404s that are due. */
    fun wanted(set: SpriteSet, full: Boolean): List<String> =
        candidates(set, full).filter { it !in saved.getValue(set) && (it !in missing.getValue(set) || it in due.getValue(set)) }

    fun done(full: Boolean) = SpriteSet.entries.all { wanted(it, full).isEmpty() }

    fun onSaved(set: SpriteSet, id: String, size: Int) { saved.getValue(set) += id; missing.getValue(set) -= id; bytes.addAndGet(size.toLong()) }
    fun onMissing(set: SpriteSet, id: String) { missing.getValue(set) += id; due.getValue(set) -= id }

    /**
     * Counted per form, not per file, so the total never moves during a pass: a form is done when its pixel sprite is saved,
     * or when there is none and its stand-ins have been asked for.
     */
    fun progress(full: Boolean, running: Boolean): SpriteProgress {
        val (home, pixel) = SpriteSet.entries.partition { it.isHome }
        val pixelDone = pixel.filter { it.fallbackFor == null }.sumOf { set ->
            val standIns = SpriteSet.entries.filter { it.fallbackFor == set }
            ids.count { id -> id in saved.getValue(set) || id in missing.getValue(set) && standIns.all { settled(it, id) } }
        }
        val homeDone = home.sumOf { set -> ids.count { settled(set, it) } }
        return SpriteProgress(
            saved = pixelDone + if (full) homeDone else 0, total = ids.size * if (full) FULL_PICTURES_PER_FORM else 2, bytes = bytes.get(), running = running,
            extraBytes = (ids.size * 2 - homeDone) * HOME_AVG_BYTES,
        )
    }
}
