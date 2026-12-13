package app.pokihelp.core.data.update

import app.pokihelp.core.data.GameJson
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** Only APKs from this repo's own releases are ever downloaded (trust boundary). */
const val RELEASE_DOWNLOAD_PREFIX = "https://github.com/cma-uplink/PokiHelp/releases/download/"

/** Parsed, not prefix-matched, so `..` and `%2e%2e` path tricks cannot escape the repo's releases. */
fun isTrustedReleaseUrl(url: String): Boolean {
    val u = url.toHttpUrlOrNull() ?: return false
    return u.scheme == "https" && u.host == "github.com" &&
        u.pathSegments.take(4) == listOf("cma-uplink", "PokiHelp", "releases", "download")
}

data class AppRelease(
    val versionName: String,
    val versionCode: Int,
    val notes: String,
    val apkUrl: String,
    val apkSize: Long,
    val sha256: String?,
)

@Serializable
private data class GhAsset(
    val name: String,
    @SerialName("browser_download_url") val url: String,
    val size: Long = 0,
    val digest: String? = null,
)

@Serializable
private data class GhRelease(
    @SerialName("tag_name") val tag: String,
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
    val apk = r.assets.firstOrNull { it.name.endsWith(".apk") && isTrustedReleaseUrl(it.url) }
        ?: return null
    return AppRelease(
        versionName = r.tag.trim().removePrefix("v"),
        versionCode = code,
        notes = r.body.orEmpty().trim(),
        apkUrl = apk.url,
        apkSize = apk.size,
        sha256 = apk.digest?.takeIf { it.startsWith("sha256:") }?.removePrefix("sha256:")?.lowercase(),
    )
}
