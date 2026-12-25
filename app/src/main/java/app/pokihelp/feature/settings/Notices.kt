package app.pokihelp.feature.settings

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** One entry of assets/licenses/notices.json. [artifacts] are `group:name`; a data source has none. */
@Serializable
data class Notice(val name: String, val artifacts: List<String>, val license: String, val url: String)

fun parseNotices(json: String): List<Notice> = Json { ignoreUnknownKeys = true }.decodeFromString(json)

fun noticesByLicense(n: List<Notice>): Map<String, List<Notice>> = n.groupBy { it.license }

const val SPRITE_CREDIT = "Pokémon sprites and item icons are loaded from Pokémon Showdown."

fun disclaimer(appName: String): String =
    "$appName is an unofficial fan app. Not affiliated with, endorsed or sponsored by Nintendo, Game Freak, Creatures or The Pokémon Company, " +
        "or by Pokémon Showdown, Smogon, Limitless, Pokémon Champions Battle Data or any tournament organizer. " +
        "Pokémon and its names are trademarks of their respective owners."

/** Text file under assets/licenses/ for a license id from notices.json; null when the license is terms we only link to. */
fun licenseFile(license: String): String? = when (license) {
    "Apache-2.0" -> "apache-2.0.txt"
    "MIT" -> "mit.txt"
    in TERMS_URLS -> null
    else -> error("unknown license $license")
}

/** Link to the terms for Google's non-open licenses (names as the POMs give them); null for licenses with a text file. */
fun licenseTermsUrl(license: String): String? = TERMS_URLS[license]

private val TERMS_URLS = mapOf(
    "ML Kit Terms of Service" to "https://developers.google.com/ml-kit/terms",
    "Android Software Development Kit License" to "https://developer.android.com/studio/terms.html",
)

/** Label for a license group row: "Apache 2.0 · 11 libraries", or "Pokémon Showdown data (MIT)" for a group of data sources. */
fun licenseGroupLabel(license: String, group: List<Notice>): String {
    if (group.all { it.artifacts.isEmpty() }) return "${group.joinToString { it.name }} ($license)"
    val name = if (license == "Apache-2.0") "Apache 2.0" else license
    return "$name · ${group.size} librar${if (group.size == 1) "y" else "ies"}"
}
