package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Ignore
import org.junit.Test

/** Numbers stay aligned (tabular digits) and no third-party font ships in the APK. */
class NumberStyleTest {
    @Test fun numberDenseAndHeroUseTabularDigits() {
        listOf(PokiTypography.Default.numberDense, PokiTypography.Default.numberHero).forEach {
            assertTrue(it.fontFeatureSettings.orEmpty().contains("tnum"))
        }
    }

    @Ignore("Task 2")
    @Test fun noBundledThirdPartyFonts() {
        val files = File("src/main/res/font").list().orEmpty().map { it.lowercase() }
        listOf("inter", "jetbrains", "departure").forEach { bad -> assertFalse("$bad font still bundled", files.any { it.contains(bad) }) }
    }
}
