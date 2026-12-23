package app.pokihelp.feature.settings

/**
 * The Offline pictures progress, as shown: [fraction] fills the bar, [text] is "52% · 835 of 1600 · 9.8 MB" on one line, and
 * [detail] is the time left while it runs or "Waiting for Wi-Fi" while the automatic pass waits; null when there is nothing to say.
 */
data class PictureProgressLine(val fraction: Float, val text: String, val detail: String?)

internal const val WAITING_FOR_WIFI = "Waiting for Wi-Fi"

/**
 * [bytesPerSec] is the running pass's measured speed (0 when unknown). The time left assumes the pictures still to come weigh
 * what the saved ones did on average, so nothing is guessed before a picture is saved.
 */
fun pictureProgressLine(done: Int, total: Int, bytes: Long, bytesPerSec: Long, waitingForWifi: Boolean): PictureProgressLine {
    val left = (total - done).coerceAtLeast(0)
    // Floored, so 100% only shows once every picture is in.
    val percent = if (total <= 0) 0 else if (left == 0) 100 else (done * 100L / total).toInt()
    val detail = when {
        waitingForWifi -> WAITING_FOR_WIFI
        left == 0 || bytesPerSec <= 0 || done <= 0 || bytes <= 0 -> null
        else -> timeLeft(left * (bytes.toDouble() / done) / bytesPerSec)
    }
    return PictureProgressLine(
        fraction = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f),
        text = "$percent% · $done of $total · ${tenthsOfMegabytes(bytes)}",
        detail = detail,
    )
}

/** Whole minutes rounded up; whole hours past an hour. */
private fun timeLeft(seconds: Double): String {
    val minutes = kotlin.math.ceil(seconds / 60).toLong()
    return when {
        seconds < 60 -> "Under a minute left"
        minutes < 60 -> "About $minutes min left"
        else -> "About ${(minutes + 59) / 60} h left"
    }
}

/** One decimal, in the same megabytes as [megabytes]; a few saved bytes read 0.1 MB, never 0. */
internal fun tenthsOfMegabytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val tenths = ((bytes * 10 + 524_288) / 1_048_576).coerceAtLeast(1)
    return "${tenths / 10}.${tenths % 10} MB"
}
