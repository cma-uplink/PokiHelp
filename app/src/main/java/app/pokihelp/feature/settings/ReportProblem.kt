package app.pokihelp.feature.settings

import java.net.URLEncoder
import app.pokihelp.core.crash.urlWithLog

internal const val ISSUES_URL = "https://github.com/cma-uplink/PokiHelp/issues/new"

/**
 * A new GitHub issue, prefilled with the app version, Android version and device model only (no personal data).
 * The user reads and sends it in the browser.
 */
fun reportProblemUrl(appVersion: String, androidVersion: String, sdk: Int, device: String): String =
    "$ISSUES_URL?body=${enc(problemBody(appVersion, androidVersion, sdk, device))}"

private fun problemBody(appVersion: String, androidVersion: String, sdk: Int, device: String): String = """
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

/** The three choices of the feedback sheet, each with the title prefix its GitHub issue starts with. */
enum class FeedbackKind(val label: String, val titlePrefix: String) {
    PROBLEM("Problem", "[Problem] "),
    IDEA("Idea", "[Idea] "),
    LOVE_IT("Love it", "[Love it] "),
}

/**
 * A new GitHub issue for one feedback choice: the title starts with its prefix and the body ends with the app version. A
 * problem also carries the Android version and phone model, as [reportProblemUrl] does; nothing personal, and the person
 * reads and sends it in the browser. A problem may end with the [crashLog], its last lines left out when the link would get too long.
 */
fun feedbackUrl(kind: FeedbackKind, appVersion: String, androidVersion: String, sdk: Int, device: String, crashLog: String? = null): String {
    val body = when (kind) {
        FeedbackKind.PROBLEM -> problemBody(appVersion, androidVersion, sdk, device)
        FeedbackKind.IDEA -> "**What would you like the app to do?**\n\n\n**How would it help you?**\n\n\n---\nApp version: $appVersion"
        FeedbackKind.LOVE_IT -> "**What do you like?**\n\n\n---\nApp version: $appVersion"
    }
    fun url(b: String) = "$ISSUES_URL?title=${enc(kind.titlePrefix)}&body=${enc(b)}"
    if (kind != FeedbackKind.PROBLEM || crashLog.isNullOrBlank()) return url(body)
    return urlWithLog(crashLog) { shown -> url("$body\n\n```\n$shown\n```") }
}

// URLEncoder writes spaces as "+", which GitHub would show literally in the body.
private fun enc(s: String) = URLEncoder.encode(s, "UTF-8").replace("+", "%20")
