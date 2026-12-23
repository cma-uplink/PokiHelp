package app.pokihelp.feature.firstrun

/** Where the first-run flow stands: the format question, the Default or Pro view, the offline-pictures offer, then the app itself. */
enum class FirstRunStep { FORMAT, VIEW, PICTURES, DONE }

/**
 * Killed after an answer: the next launch resumes at the next question. A finished flow (offer answered) is done even without
 * the view key: that user finished first run before the view step existed.
 */
fun firstRunStep(formatAsked: Boolean, viewAsked: Boolean, picturesOffered: Boolean): FirstRunStep = when {
    !formatAsked -> FirstRunStep.FORMAT
    picturesOffered -> FirstRunStep.DONE
    !viewAsked -> FirstRunStep.VIEW
    else -> FirstRunStep.PICTURES
}

/**
 * Launcher shortcuts and shared replay links act only once first run is done: until then the app sits under the first-run
 * overlay (and before the step is known, the NavHost has no graph yet). Null is "not loaded yet".
 */
fun shouldHandleExternalNav(step: FirstRunStep?): Boolean = step == FirstRunStep.DONE

/** A fresh Play or split-APK install can show update time a few ms after install time, so only a real gap counts. */
private const val UPGRADE_GAP_MS = 60_000L

/** An update over an older install: that user has used the app, so the first-run screens are skipped. */
fun isUpgrade(firstInstallTime: Long, lastUpdateTime: Long): Boolean = lastUpdateTime - firstInstallTime > UPGRADE_GAP_MS

/** Download size shown on the offer, in whole megabytes; null until measured (then the line shows the count only). */
// Measured 2026-12-23 on the emulator: a full Download now pass saved 1485 files, 17,784,504 bytes.
val OFFLINE_PICTURES_APPROX_MB: Int? = 18

/** The offer's count line, "1234 pictures · about 25 MB" (plain numbers, as Settings shows them); null (no line) while the data isn't loaded, never "0 pictures". */
fun picturesOfferLine(total: Int?, approxMb: Int?): String? =
    total?.takeIf { it > 0 }?.let { "$it pictures" + (approxMb?.let { mb -> " · about $mb MB" } ?: "") }
