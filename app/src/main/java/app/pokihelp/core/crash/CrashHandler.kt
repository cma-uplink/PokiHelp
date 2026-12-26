package app.pokihelp.core.crash

import android.content.Context
import android.os.Build
import java.io.File

/** The crash logs' folder: no-backup storage, so a log is never copied into a cloud backup. */
fun crashDir(context: Context): File = File(context.noBackupFilesDir, "crash")

/**
 * Writes a crash log when the app is about to close on an uncaught exception, then hands the exception on to the handler that
 * was there before (Android's, which closes the app as usual). Nothing is sent anywhere. [install] only sets the handler: no
 * file is touched until a crash.
 */
object CrashHandler {
    fun install(context: Context, appVersion: String) {
        val store = CrashLogStore(crashDir(context.applicationContext ?: context))
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, error ->
            // Whatever goes wrong while writing, the app still closes the normal way.
            try {
                val now = System.currentTimeMillis()
                val facts = CrashFacts(now, appVersion, Build.VERSION.RELEASE.orEmpty(), Build.VERSION.SDK_INT, deviceName(), thread.name)
                store.write(crashLogText(facts, error.stackTraceToString()), now)
            } catch (_: Throwable) {
            }
            if (previous != null) previous.uncaughtException(thread, error)
            else { android.os.Process.killProcess(android.os.Process.myPid()); kotlin.system.exitProcess(10) }
        }
    }

    /** "Google Pixel 8": the maker, then the model when it doesn't already start with it. */
    private fun deviceName(): String {
        val maker = Build.MANUFACTURER.orEmpty().trim()
        val model = Build.MODEL.orEmpty().trim()
        return if (maker.isEmpty() || model.startsWith(maker, ignoreCase = true)) model else "$maker $model"
    }
}
