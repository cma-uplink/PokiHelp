package app.pokihelp.feature

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Spec items 18, 19 and 22 guards: feature code draws with the pixel pieces (PixelDivider, PixelIconButton, pokiType), plain
 * taps go through pixelClickable, and the shared press and feedback hooks stay in place.
 */
class FeatureConsistencyScanTest {
    private val main = File("src/main/java/app/pokihelp")
    private val feature = File(main, "feature")

    private fun ktLines(root: File) = root.walkTopDown().filter { it.extension == "kt" }
        .flatMap { f -> f.readLines().mapIndexed { i, l -> Triple(f, i + 1, l) } }
        .filter { (_, _, l) -> !l.trimStart().startsWith("import ") && !l.trimStart().startsWith("//") && !l.trimStart().startsWith("*") }
        .toList()

    private fun offenders(root: File, re: Regex) = ktLines(root).filter { re.containsMatchIn(it.third) }.map { "${it.first.name}:${it.second}" }

    @Test fun scansTheRealTree() = assertTrue(feature.isDirectory)

    @Test fun noRawDividersInFeatureCode() {
        val left = offenders(feature, Regex("""(?<![A-Za-z])(Horizontal|Vertical)Divider\("""))
        assertTrue("use PixelDivider: $left", left.isEmpty())
    }

    @Test fun noMaterialTypographyInFeatureCode() {
        val left = offenders(feature, Regex("""MaterialTheme\.typography\."""))
        assertTrue("use MaterialTheme.pokiType: $left", left.isEmpty())
    }

    @Test fun noMaterialIconButtonsInFeatureCode() {
        val left = offenders(feature, Regex("""(?<![A-Za-z])(Filled|Outlined|FilledTonal)?IconButton\("""))
        assertTrue("use PixelIconButton: $left", left.isEmpty())
    }

    /** Plain clickable gets the press but no Tap; only calls that pass their own indication (slab tiles, null) may use it. */
    @Test fun plainTapsUsePixelClickable() {
        val plain = Regex("""(?<![A-Za-z])clickable(\s*\(\s*(role|enabled|onClickLabel|onClick)\s*=|\s*\{)""")
        val left = offenders(feature, plain) + offenders(File(main, "core/designsystem/components"), plain)
        assertTrue("use pixelClickable (Tap feedback): $left", left.isEmpty())
    }

    @Test fun pixelClickableIsNodeBased() {
        val src = File(main, "core/designsystem/PixelPress.kt").readText()
        assertTrue("no composed {} re-materialised on every recomposition", "composed(" !in src)
        assertTrue("TapFeedbackElement(tap)" in src)
    }

    @Test fun barGlyphsOnlyClaimSelectedWhenTheyAre() {
        val src = File(main, "core/designsystem/components/PixelButton.kt").readText()
        assertTrue("an always-set false reads as not checked", "this.selected = selected" !in src)
    }

    @Test fun theThemeProvidesThePixelPress() {
        val theme = File(main, "core/designsystem/Theme.kt").readText()
        assertTrue("LocalIndication provides PixelIndication" in theme)
    }

    @Test fun theBarGlyphFiresFeedbackLikeTheTile() {
        val src = File(main, "core/designsystem/components/PixelButton.kt").readText()
        assertEquals("the unboxed path fires once per click", 1, Regex("""feedback\?\.let\(fire\)""").findAll(src).count())
        assertTrue("the boxed tile passes it on", "feedback = feedback" in src)
    }

    @Test fun theSnackbarHostFiresTheResult() {
        val src = File(main, "core/designsystem/components/PixelSnackbar.kt").readText()
        assertTrue("snackbarFeedback(bar.visuals)?.let(fire)" in src)
        assertTrue("each bar blips once", "takeIf(::firstShowing)" in src)
    }
}
