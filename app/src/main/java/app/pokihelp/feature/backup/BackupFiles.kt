package app.pokihelp.feature.backup

import android.content.Context
import android.net.Uri
import app.pokihelp.feature.teams.BACKUP_MAX_BYTES
import app.pokihelp.feature.teams.inWords
import java.io.ByteArrayOutputStream
import java.time.LocalDate
import java.io.OutputStream

/** "wardeko-2026-12-28.json" */
internal fun backupFileName(day: LocalDate): String = "${app.pokihelp.AppIdentity.BACKUP_FILE_PREFIX}-$day.json"

/** "wardeko-damaged-2026-12-28.zip" */
internal fun damagedFileName(day: LocalDate): String = "${app.pokihelp.AppIdentity.BACKUP_FILE_PREFIX}-damaged-$day.zip"

/** [missing]: other parts that couldn't be read in full ("matches"). [versionsLeftOut]: the file would have been too big. */
internal fun backupMessage(unreadable: Int, missing: List<String> = emptyList(), versionsLeftOut: Boolean = false): String {
    val left = listOfNotNull(when (unreadable) { 0 -> null; 1 -> "1 team"; else -> "$unreadable teams" }) + missing.map { if (it == "teams") "your teams" else "some $it" } // a damaged teams file: none are in it
    return listOfNotNull(
        if (left.isEmpty()) "Backup saved." else "Backup saved, but ${inWords(left)} couldn't be read and aren't in it.",
        "Some team versions were left out: the file would be too big to restore.".takeIf { versionsLeftOut },
    ).joinToString(" ")
}

internal const val TOO_BIG = "\u0000too big"

internal fun writeText(context: Context, uri: Uri, text: String): Boolean = writeTo(context, uri) { it.write(text.toByteArray()) }

/** False when the picked file could not be written in full. */
internal fun writeTo(context: Context, uri: Uri, write: (OutputStream) -> Unit): Boolean = runCatching {
    // "wt" truncates; some providers only know "w" (the file was just created, so nothing to truncate).
    val out = runCatching { context.contentResolver.openOutputStream(uri, "wt") }.getOrNull() ?: context.contentResolver.openOutputStream(uri, "w")
    out!!.use(write)
}.isSuccess

/** The file's text, [TOO_BIG] past [BACKUP_MAX_BYTES], or null when it can't be read. */
internal fun readCapped(context: Context, uri: Uri): String? = runCatching {
    context.contentResolver.openInputStream(uri)!!.use { input ->
        val out = ByteArrayOutputStream()
        val chunk = ByteArray(8192)
        while (true) {
            val n = input.read(chunk)
            if (n < 0) break
            out.write(chunk, 0, n)
            if (out.size() > BACKUP_MAX_BYTES) return@use TOO_BIG
        }
        out.toString(Charsets.UTF_8.name())
    }
}.getOrNull()
