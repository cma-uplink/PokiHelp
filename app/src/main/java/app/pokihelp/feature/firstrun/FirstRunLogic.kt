package app.pokihelp.feature.firstrun

/** Where the first-run flow stands: the format question, then the offline-pictures offer, then the app itself. */
enum class FirstRunStep { FORMAT, PICTURES, DONE }

/** Killed after the format answer: the next launch resumes at the pictures offer. */
fun firstRunStep(formatAsked: Boolean, picturesOffered: Boolean): FirstRunStep = when {
    !formatAsked -> FirstRunStep.FORMAT
    !picturesOffered -> FirstRunStep.PICTURES
    else -> FirstRunStep.DONE
}

/** An update over an older install: that user has used the app, so the first-run screens are skipped. */
fun isUpgrade(firstInstallTime: Long, lastUpdateTime: Long): Boolean = firstInstallTime < lastUpdateTime

/** Download size shown on the offer, in whole megabytes; null until measured (then the line shows the count only). */
val OFFLINE_PICTURES_APPROX_MB: Int? = null
