package app.pokihelp

import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** 0.20 speed items 1 and 10: source scans for the start-up wiring that only a device run would otherwise show. */
class StartupWiringTest {
    private fun file(path: String) = listOf(File(path), File("app/$path")).first { it.exists() }.readText()

    @Test fun workManagerStartsOnDemandNotAtAppStart() {
        val manifest = file("src/main/AndroidManifest.xml")
        assertTrue(Regex("""androidx\.work\.WorkManagerInitializer"[^>]*tools:node="remove"""").containsMatchIn(manifest))
        // Without the startup initializer, WorkManager.getInstance (Glance) needs the application to provide the configuration.
        val app = file("src/main/java/app/pokihelp/PokiHelpApp.kt")
        assertTrue(app.contains("Configuration.Provider"))
        assertTrue(app.contains("override fun getWorkManagerConfiguration()"))
    }

    @Test fun theReleaseApkCarriesABaselineProfile() {
        val rules = file("src/main/baseline-prof.txt").lines().filterNot { it.isBlank() || it.startsWith("#") }
        assertTrue(rules.any { it.startsWith("HSPLapp/pokihelp/") })
        assertTrue(file("build.gradle.kts").contains("implementation(libs.profileinstaller)"))
        // A normal build must never need a device.
        assertTrue(file("build.gradle.kts").contains("automaticGenerationDuringBuild = false"))
    }

    @Test fun gameDataStartsLoadingInTheApplication() {
        assertTrue(file("src/main/java/app/pokihelp/PokiHelpApp.kt").contains("container.repository.load()"))
    }

    @Test fun metaWaitsItsTurnAndHomesStoresAreReadEarly() {
        val container = file("src/main/java/app/pokihelp/AppContainer.kt")
        assertTrue(container.contains("atBackgroundPriority { meta.load() }"))
        assertTrue(container.contains("TrackerStore(appContext.trackerDataStore).session.first()"))
    }

    @Test fun wave3SpritesLeaveTheMainThreadAndHousekeepingWaitsForTheFirstFrame() {
        val container = file("src/main/java/app/pokihelp/AppContainer.kt")
        assertTrue(container.contains("appScope.launch(Dispatchers.IO + quiet) { sprites.runInBackground(repository.data, appOpen) }"))
        assertTrue(container.contains("afterFirstFrame(); app.pokihelp.feature.ranked.SeasonReminders.syncStored(context)"))
        assertTrue(container.contains("afterFirstFrame(); syncNotifyJobs()"))
        assertTrue(file("src/main/java/app/pokihelp/MainActivity.kt").contains("container.firstFrame.complete(Unit)"))
    }

    @Test fun theCrashHandlerIsSetBeforeAnythingElseStarts() {
        val app = file("src/main/java/app/pokihelp/PokiHelpApp.kt")
        assertTrue(app.indexOf("CrashHandler.install(") in 0 until app.indexOf("container = AppContainer(this)"))
    }

    @Test fun theUpdateDialogWaitsForTheCrashPopUp() {
        val ui = file("src/main/java/app/pokihelp/ui/PokiHelpAppUi.kt")
        assertTrue(ui.contains("dataReady = dataState is DataState.Ready && !guide.running && !askGuide && app.pokihelp.core.crash.updateDialogMayOpen(crashNotice)"))
        assertTrue(ui.contains("CrashNoticeHost({ nav.navigate(Routes.LAST_CRASH) { launchSingleTop = true } }) { crashNotice = it }"))
    }
}
