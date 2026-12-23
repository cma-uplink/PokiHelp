package app.pokihelp.core.data.update

import androidx.core.net.toUri
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageInstaller
import android.content.pm.PackageManager
import android.content.pm.Signature
import android.os.Build
import android.provider.Settings
import java.io.File
import java.security.MessageDigest

/** Whether Android lets Wardeko install its own updates ("Install unknown apps" for Wardeko). */
fun canInstallUpdates(context: Context): Boolean = context.packageManager.canRequestPackageInstalls()

/** Android's "Install unknown apps" page for Wardeko alone. Android asks once; the dialog carries on when the person returns. */
fun installPermissionIntent(context: Context): Intent =
    Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, "package:${context.packageName}".toUri())

/** The real platform: PackageManager reads the APK, PackageInstaller installs it. */
class AndroidApkPlatform(context: Context) : ApkPlatform {
    private val app = context.applicationContext

    override fun inspect(file: File): ApkFacts? {
        val pm = app.packageManager
        val info = if (Build.VERSION.SDK_INT >= 33) {
            pm.getPackageArchiveInfo(file.path, PackageManager.PackageInfoFlags.of(certFlags().toLong()))
        } else {
            @Suppress("DEPRECATION") pm.getPackageArchiveInfo(file.path, certFlags())
        } ?: return null
        return ApkFacts(info.packageName, versionCodeOf(info), certDigests(info))
    }

    override fun ownCertDigests(): Set<String> {
        val pm = app.packageManager
        val info = runCatching {
            if (Build.VERSION.SDK_INT >= 33) {
                pm.getPackageInfo(app.packageName, PackageManager.PackageInfoFlags.of(certFlags().toLong()))
            } else {
                @Suppress("DEPRECATION") pm.getPackageInfo(app.packageName, certFlags())
            }
        }.getOrNull() ?: return emptySet()
        return certDigests(info)
    }

    override fun canInstall(): Boolean = canInstallUpdates(app)

    override fun openSession(file: File): Int {
        val installer = app.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(app.packageName)
            setSize(file.length())
            // No prompt on 31+ once Wardeko is the installer of record (UPDATE_PACKAGES_WITHOUT_USER_ACTION). When Android
            // still asks, e.g. the first update, the receiver opens its confirm screen (STATUS_PENDING_USER_ACTION).
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                file.inputStream().use { input ->
                    session.openWrite("base.apk", 0, file.length()).use { out ->
                        input.copyTo(out, 64 * 1024)
                        session.fsync(out)
                    }
                }
            }
        } catch (e: Exception) {
            try { installer.abandonSession(id) } catch (ignored: Exception) { } // the first error is the one to report
            throw e
        }
        return id
    }

    override fun commit(sessionId: Int) {
        // Explicit, to our own non-exported receiver. Mutable on 31+ because the installer adds the status extras.
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        val status = Intent(app, InstallStatusReceiver::class.java).setPackage(app.packageName)
        app.packageManager.packageInstaller.openSession(sessionId).use { session ->
            session.commit(PendingIntent.getBroadcast(app, sessionId, status, flags).intentSender)
        }
    }

    override fun abandon(sessionId: Int) {
        try { app.packageManager.packageInstaller.abandonSession(sessionId) } catch (ignored: Exception) { } // gone or already final
    }

    private fun certFlags(): Int =
        if (Build.VERSION.SDK_INT >= 28) PackageManager.GET_SIGNING_CERTIFICATES else @Suppress("DEPRECATION") PackageManager.GET_SIGNATURES

    private fun versionCodeOf(info: PackageInfo): Long =
        if (Build.VERSION.SDK_INT >= 28) info.longVersionCode else @Suppress("DEPRECATION") info.versionCode.toLong()

    /** SHA-256 of each certificate that signs the APK now (past keys in a rotation history are not included). */
    private fun certDigests(info: PackageInfo): Set<String> {
        val sigs: Array<Signature>? = if (Build.VERSION.SDK_INT >= 28) {
            info.signingInfo?.apkContentsSigners
        } else {
            @Suppress("DEPRECATION") info.signatures
        }
        return sigs.orEmpty().map { MessageDigest.getInstance("SHA-256").digest(it.toByteArray()).toHex() }.toSet()
    }
}
