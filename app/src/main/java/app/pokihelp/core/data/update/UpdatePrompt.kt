package app.pokihelp.core.data.update

/** "Later" hides the update dialog for this long. */
const val UPDATE_LATER_MS = 3 * 24 * 60 * 60 * 1000L

/**
 * Whether the update dialog may open on its own. Callers also hold it back over first run and until data is
 * ready, and show it at most once per launch. A notification tap skips [lastPrompt] at the call site, never a skip.
 * A clock set back ([now] before [lastPrompt]) counts as due, so it cannot lock the dialog for years.
 * "Later" ([lastPrompt]) holds back only the version it was tapped on ([laterCode]): a newer release shows once straight away.
 */
fun shouldShowUpdateDialog(
    now: Long,
    lastPrompt: Long?,
    skippedCode: Int?,
    latest: AppRelease?,
    currentCode: Int,
    laterCode: Int? = null,
    laterMs: Long = UPDATE_LATER_MS,
): Boolean {
    if (latest == null || latest.versionCode <= currentCode || latest.versionCode == skippedCode) return false
    if (laterCode != latest.versionCode) return true
    return lastPrompt == null || now < lastPrompt || now - lastPrompt >= laterMs
}

/** Whether [latest] may get ready on its own while the app is open: a newer version that was not skipped. */
fun mayGetReady(latest: AppRelease?, currentCode: Int, skippedCode: Int?): Boolean =
    latest != null && latest.versionCode > currentCode && latest.versionCode != skippedCode

/** One "update available" notification per version, none for a skipped one. */
fun shouldNotifyUpdate(latest: AppRelease?, currentCode: Int, skippedCode: Int?, lastNotifiedCode: Int?): Boolean =
    latest != null && latest.versionCode > currentCode &&
        latest.versionCode != skippedCode && latest.versionCode != lastNotifiedCode
