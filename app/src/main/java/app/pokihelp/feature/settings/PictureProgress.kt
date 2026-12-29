package app.pokihelp.feature.settings

/**
 * A picture download that runs, as shown: [text] is "231 of 370 · 40 seconds left", [percent] stands beside it and [fraction] fills the
 * bar.
 */
data class PictureProgressLine(val fraction: Float, val percent: Int, val text: String)

internal const val WAITING_FOR_WIFI = "Waiting for Wi-Fi"

/**
 * [bytesPerSec] is the running pass's measured speed (0 when unknown). The time left assumes the pictures still to come weigh
 * what the saved ones did on average, so nothing is guessed before a picture is saved.
 */
fun pictureProgressLine(done: Int, total: Int, bytes: Long, bytesPerSec: Long): PictureProgressLine {
    val left = (total - done).coerceAtLeast(0)
    val time = if (left == 0 || bytesPerSec <= 0 || done <= 0 || bytes <= 0) null else timeLeft(left * (bytes.toDouble() / done) / bytesPerSec)
    return PictureProgressLine(
        fraction = if (total <= 0) 0f else (done.toFloat() / total).coerceIn(0f, 1f),
        // Floored, so 100% only shows once every picture is in.
        percent = if (total <= 0) 0 else if (left == 0) 100 else (done * 100L / total).toInt(),
        text = listOfNotNull("$done of $total", time).joinToString(" · "),
    )
}

/** Tens of seconds under a minute, whole minutes under an hour, then whole hours; always rounded up. */
private fun timeLeft(seconds: Double): String {
    fun said(n: Long, one: String) = if (n == 1L) "1 $one left" else "$n ${one}s left"
    val minutes = kotlin.math.ceil(seconds / 60).toLong()
    return when {
        seconds <= 50 -> said(kotlin.math.ceil(seconds / 10).toLong().coerceAtLeast(1) * 10, "second")
        minutes < 60 -> said(minutes, "minute")
        else -> said((minutes + 59) / 60, "hour")
    }
}

/** One decimal, in the same megabytes as [megabytes]; a few saved bytes read 0.1 MB, never 0. */
internal fun tenthsOfMegabytes(bytes: Long): String {
    if (bytes <= 0) return "0 MB"
    val tenths = ((bytes * 10 + 524_288) / 1_048_576).coerceAtLeast(1)
    return "${tenths / 10}.${tenths % 10} MB"
}
