package app.pokihelp.core.data.update

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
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

/** A newer Bitto; [pageUrl] is its GitHub release page, where the APK is downloaded in the browser. */
data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val pageUrl: String,
)

@Serializable
private data class GhAsset(val name: String)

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
    if (r.assets.none { it.name.endsWith(".apk") }) return null // nothing to download there yet
    return AppRelease(
        versionName = r.tag.trim().removePrefix("v"),
        versionCode = code,
        notes = r.body.orEmpty().trim(),
        pageUrl = r.htmlUrl,
    )
}
