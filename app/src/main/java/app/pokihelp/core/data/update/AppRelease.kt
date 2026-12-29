package app.pokihelp.core.data.update

import app.pokihelp.BuildConfig
import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.NoteGroup
import app.pokihelp.core.data.parseReleaseNotes
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/**
 * Only this repo's own release pages are ever opened (trust boundary). Parsed, not prefix-matched,
 * so `..` and `%2e%2e` path tricks cannot escape the repo's releases.
 */
fun isTrustedReleaseUrl(url: String): Boolean {
    val u = url.toHttpUrlOrNull() ?: return false
    return u.scheme == "https" && u.host == "github.com" && u.port == 443 &&
        u.pathSegments.size > 3 && u.pathSegments.take(3) == listOf("cma-uplink", "PokiHelp", "releases")
}

/**
 * The debug-only test base (`-PupdateTestBase=http://127.0.0.1:8765/`): the checker reads `<base>update.json` and
 * [isTrustedApkUrl] also accepts `<base><name>.apk`. Always null in release builds, and in debug builds unless the
 * property was given; only a 127.0.0.1 base counts (the debug network config allows cleartext there only).
 */
val updateTestBase: String? =
    BuildConfig.UPDATE_TEST_BASE.takeIf { BuildConfig.DEBUG && it.isNotEmpty() && isLoopbackBase(it) }

internal fun isLoopbackBase(base: String): Boolean {
    val b = base.toHttpUrlOrNull() ?: return false
    return b.host == "127.0.0.1" && base.endsWith("/") && b.query == null && b.username.isEmpty()
}

/**
 * The download link of a release APK: https, github.com:443, exactly
 * `/cma-uplink/PokiHelp/releases/download/<tag>/<name>.apk`. Parsed, so `..` and `%2e%2e` cannot escape it.
 * With a [testBase] (debug builds only, see [updateTestBase]), `<testBase><name>.apk` passes too.
 */
fun isTrustedApkUrl(url: String, tag: String, testBase: String? = updateTestBase): Boolean {
    val u = url.toHttpUrlOrNull() ?: return false
    val seg = u.pathSegments
    if (testBase != null && isLoopbackBase(testBase) && isTestApkUrl(u, testBase)) return true
    return u.scheme == "https" && u.host == "github.com" && u.port == 443 && u.username.isEmpty() &&
        u.password.isEmpty() && u.query == null && u.fragment == null && seg.size == 6 &&
        seg.take(5) == listOf("cma-uplink", "PokiHelp", "releases", "download", tag) &&
        seg[5].length > 4 && seg[5].endsWith(".apk") && seg[5] != "." && seg[5] != ".."
}

private fun isTestApkUrl(u: HttpUrl, testBase: String): Boolean {
    val b = testBase.toHttpUrlOrNull() ?: return false
    val base = b.pathSegments.filter { it.isNotEmpty() }
    val seg = u.pathSegments
    return u.scheme == b.scheme && u.host == b.host && u.port == b.port && u.username.isEmpty() && u.password.isEmpty() &&
        u.query == null && u.fragment == null && seg.size == base.size + 1 && seg.take(base.size) == base &&
        seg.last().length > 4 && seg.last().endsWith(".apk")
}

/**
 * A newer Wardeko. [pageUrl] is its GitHub release page. [apkUrl] is set only when it passed [isTrustedApkUrl];
 * [sha256] (lower-case hex) is what the downloaded file must hash to, when the release states it.
 */
data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val pageUrl: String,
    val apkUrl: String? = null,
    val apkSize: Long = 0L,
    val sha256: String? = null,
)

private val SHA256 = Regex("^[0-9a-f]{64}$")

private fun cleanSha(s: String?): String? = s?.trim()?.removePrefix("sha256:")?.lowercase()?.takeIf { SHA256.matches(it) }

@Serializable
private data class GhAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String = "",
    val size: Long = 0L,
    val digest: String? = null,
)

@Serializable
private data class UpdateJson(
    val versionName: String,
    val versionCode: Int,
    val notes: String = "",
    val apkUrl: String? = null,
    val apkSize: Long = 0L,
    val sha256: String? = null,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String,
    @SerialName("html_url") val htmlUrl: String = "",
    val body: String? = null,
    val draft: Boolean = false,
    val prerelease: Boolean = false,
    val assets: List<GhAsset> = emptyList(),
)

private val VERSION = Regex("""^v?(\d+)\.(\d+)\.(\d+)$""")

fun versionCodeOf(tag: String): Int? {
    val (a, b, c) = VERSION.matchEntire(tag.trim())?.destructured?.toList()?.map(String::toInt) ?: return null
    if (b > 99 || c > 99) return null
    return a * 10000 + b * 100 + c
}

fun parseRelease(json: String): AppRelease? {
    val r = runCatching { GameJson.decodeFromString<GhRelease>(json) }.getOrNull() ?: return null
    if (r.draft || r.prerelease) return null
    val code = versionCodeOf(r.tag) ?: return null
    if (!isTrustedReleaseUrl(r.htmlUrl)) return null
    val apks = r.assets.filter { it.name.endsWith(".apk") }
    if (apks.isEmpty()) return null // nothing to download there yet
    val tag = r.tag.trim()
    val apk = apks.firstOrNull { isTrustedApkUrl(it.url, tag) }
    return AppRelease(
        versionName = tag.removePrefix("v"),
        versionCode = code,
        notes = r.body.orEmpty().trim(),
        pageUrl = r.htmlUrl,
        apkUrl = apk?.url,
        apkSize = apk?.size?.coerceAtLeast(0L) ?: 0L,
        sha256 = apk?.let { cleanSha(it.digest) },
    )
}

/** The release's `update.json` asset. Null unless it is well formed and its code matches its version name. */
fun parseUpdateJson(json: String): AppRelease? {
    val u = runCatching { GameJson.decodeFromString<UpdateJson>(json) }.getOrNull() ?: return null
    val name = u.versionName.trim().removePrefix("v")
    val code = versionCodeOf(name) ?: return null
    if (code != u.versionCode) return null
    val apkUrl = u.apkUrl?.takeIf { isTrustedApkUrl(it, "v$name") }
    return AppRelease(
        versionName = name,
        versionCode = code,
        notes = u.notes.trim(),
        pageUrl = "https://github.com/cma-uplink/PokiHelp/releases/tag/v$name",
        apkUrl = apkUrl,
        apkSize = if (apkUrl != null) u.apkSize.coerceAtLeast(0L) else 0L,
        sha256 = if (apkUrl != null) cleanSha(u.sha256) else null,
    )
}

private val LINK = Regex("""\[([^\]]*)]\([^)]*\)""")
private val SENTENCE_END = Regex("""[.!?](?=\s)""")

/** One note without its markdown, cut after its first sentence. */
private fun plainNote(line: String): String {
    val t = LINK.replace(line) { it.groupValues[1] }.replace("**", "").replace("__", "").replace("`", "").trim()
    return SENTENCE_END.find(t)?.let { t.substring(0, it.range.last + 1) } ?: t
}

/** The first [max] notes of a release under their headings ("New", "Fixed"), as the update pop-up shows them. Notes that are no list count as one group without a name. */
fun updateNotes(release: AppRelease, max: Int = 3): List<NoteGroup> {
    var left = max
    val groups = parseReleaseNotes(release.versionName, release.notes).groups.mapNotNull { g ->
        g.lines.map(::plainNote).filter { it.isNotEmpty() }.take(left).takeIf { it.isNotEmpty() }?.let { left -= it.size; NoteGroup(g.title, it) }
    }
    return groups.ifEmpty { listOfNotNull(whatsNew(release.notes, max).takeIf { it.isNotEmpty() }?.let { NoteGroup(null, it) }) }
}

/**
 * Short bullets for a notification from release notes: headings dropped, markdown stripped, one entry per
 * bullet, each cut after its first sentence. At most [maxLines] entries and [maxChars] characters in all
 * (the entry that crosses the limit is cut with "…"; later ones are dropped). No notes gives an empty list.
 */
fun whatsNew(notes: String, maxLines: Int = 5, maxChars: Int = 420): List<String> {
    val out = ArrayList<String>()
    var used = 0
    for (raw in notes.lines()) {
        val line = raw.trim()
        if (line.isEmpty() || line.startsWith("#")) continue
        var t = plainNote(line.replace(Regex("""^([-*+]|\d+[.)])\s+"""), ""))
        if (t.isEmpty()) continue
        if (out.size >= maxLines || used >= maxChars) break
        val room = maxChars - used
        if (t.length > room) t = t.take(room - 1).trimEnd() + "…"
        out += t
        used += t.length
    }
    return out
}
