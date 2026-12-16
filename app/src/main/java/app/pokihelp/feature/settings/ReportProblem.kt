package app.pokihelp.feature.settings

import java.net.URLEncoder

private const val ISSUES_URL = "https://github.com/cma-uplink/PokiHelp/issues/new"

/**
 * A new GitHub issue for 14bit Arena, prefilled with the app version, Android version and device model only (no personal data).
 * The user reads and sends it in the browser.
 */
fun reportProblemUrl(appVersion: String, androidVersion: String, sdk: Int, device: String): String {
    val body = """
        |**What happened?**
        |
        |
        |**What did you expect?**
        |
        |
        |**Steps to see it again**
        |1.
        |
        |---
        |App version: $appVersion
        |Android: $androidVersion (API $sdk)
        |Device: $device
    """.trimMargin()
    return "$ISSUES_URL?body=${enc(body)}"
}

// URLEncoder writes spaces as "+", which GitHub would show literally in the body.
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
