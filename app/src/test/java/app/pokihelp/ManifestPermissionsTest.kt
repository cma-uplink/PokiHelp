package app.pokihelp

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

/** Google Play Protect blocked Bitto as harmful for asking to install apps; it updates through the browser instead. */
class ManifestPermissionsTest {
    private fun permissions(path: String) =
        Regex("""<uses-permission\s+android:name="([^"]+)"""").findAll(File(path).readText()).map { it.groupValues[1] }.toList()

    @Test fun onlyTheNeededPermissions() {
        assertEquals(
            listOf(
                "android.permission.INTERNET", "android.permission.ACCESS_NETWORK_STATE",
                "android.permission.POST_NOTIFICATIONS", "android.permission.RECEIVE_BOOT_COMPLETED",
            ),
            permissions("src/main/AndroidManifest.xml"),
        )
        assertEquals(emptyList<String>(), permissions("src/debug/AndroidManifest.xml"))
    }

    @Test fun noInstallPermissionOrInstallerAnywhere() {
        for (path in listOf("src/main/AndroidManifest.xml", "src/debug/AndroidManifest.xml")) {
            val text = File(path).readText()
            for (bad in listOf("REQUEST_INSTALL_PACKAGES", "UPDATE_PACKAGES_WITHOUT_USER_ACTION", "INSTALL_PACKAGES", "InstallResultReceiver")) {
                assertEquals("$path names $bad", false, text.contains(bad))
            }
        }
    }
}
