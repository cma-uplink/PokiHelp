package app.pokihelp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/**
 * Google Play Protect blocked Bitto as harmful for asking to install apps. In 0.18.0 the owner chose the full in-app updater
 * knowing Play Protect may warn: exactly REQUEST_INSTALL_PACKAGES and UPDATE_PACKAGES_WITHOUT_USER_ACTION (its own updates with
 * no prompt on API 31+) are allowed, and nothing that installs or removes other apps.
 */
class ManifestPermissionsTest {
    private val manifests = listOf("src/main/AndroidManifest.xml", "src/debug/AndroidManifest.xml")

    private fun permissions(path: String) =
        Regex("""<uses-permission(?:-sdk-23)?\s+android:name="([^"]+)"""").findAll(File(path).readText()).map { it.groupValues[1] }.toList()

    @Test fun onlyTheNeededPermissions() {
        assertEquals(
            listOf(
                "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.POST_NOTIFICATIONS", "android.permission.RECEIVE_BOOT_COMPLETED",
                "android.permission.REQUEST_INSTALL_PACKAGES", "android.permission.UPDATE_PACKAGES_WITHOUT_USER_ACTION",
            ),
            permissions("src/main/AndroidManifest.xml"),
        )
        assertEquals(emptyList<String>(), permissions("src/debug/AndroidManifest.xml"))
    }

    @Test fun noPermissionToInstallOrRemoveOtherAppsAnywhere() {
        for (path in manifests) {
            val names = permissions(path).map { it.substringAfterLast('.') }
            for (bad in listOf("INSTALL_PACKAGES", "DELETE_PACKAGES", "REQUEST_DELETE_PACKAGES", "INSTALL_SELF_UPDATES", "INSTALL_PACKAGE_UPDATES")) {
                assertFalse("$path asks for $bad", bad in names)
            }
        }
    }

    @Test fun noInstallerServiceOrApkHandlerAnywhere() {
        for (path in manifests) {
            val text = File(path).readText()
            val services = Regex("""<service\b.*?(?:/>|</service>)""", RegexOption.DOT_MATCHES_ALL).findAll(text).map { it.value }
            for (s in services) assertFalse("$path has an installer service: $s", Regex("(?i)install|package").containsMatchIn(s))
            for (bad in listOf("InstallResultReceiver", "application/vnd.android.package-archive", "android.intent.action.INSTALL_PACKAGE")) {
                assertFalse("$path names $bad", text.contains(bad))
            }
        }
    }
}
