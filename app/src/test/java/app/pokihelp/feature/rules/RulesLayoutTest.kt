package app.pokihelp.feature.rules

import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.gridFor
import app.pokihelp.feature.pro.ProTool
import app.pokihelp.feature.pro.meaning
import app.pokihelp.feature.pro.proHubSections
import app.pokihelp.feature.search.matchTools
import app.pokihelp.feature.search.searchTools
import app.pokihelp.ui.Routes
import app.pokihelp.ui.titleIconFor
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Spec 13: the Rules guide screen, its route and its All tools row (source scan, like BestSixLayoutTest). */
class RulesLayoutTest {
    // Code only: import lines and comment lines don't count as "placed".
    private fun code(path: String) = File("src/main/java/app/pokihelp/$path").readLines()
        .filterNot { l -> val t = l.trim(); t.startsWith("import ") || t.startsWith("//") || t.startsWith("*") || t.startsWith("/*") }.joinToString("\n")
    private val screen = code("feature/rules/RulesScreen.kt")
    private val shell = code("ui/PokiHelpAppUi.kt")

    @Test fun theScreenKeepsEveryPart() {
        for (piece in listOf(
            "PixelSearchBar(", "\"Search rules\"", "\"Used by\"", "HelpInTopBar(RULES_HELP)", "searchRules(", "usersByRule(", "BestSourceLine(",
            "rememberBestUsage(", ".filled(data.rules)", "RULES_ASSET", "SpriteSlot(", "::sourceName", "LazyColumn(",
        )) assertTrue("RulesScreen lost $piece", piece in screen)
    }

    /** One line, shrink then ellipsis; one font face per row; no banned layouts. */
    @Test fun textAndLayoutRules() {
        assertTrue("maxLines = 1" in screen && "TextOverflow.Ellipsis" in screen)
        assertFalse("IntrinsicSize.Min" in screen)
        assertFalse("fillMaxHeight" in screen)
        assertFalse("Wardeko" in screen) // the app name comes from AppIdentity
        assertTrue("48.dp" in screen) // touch targets
    }

    @Test fun helpIsBehindOneQuestionMark() {
        assertEquals("Rules guide", RULES_HELP.title)
        assertTrue(RULES_HELP.lines.size in 2..4)
        assertEquals(1, Regex("HelpInTopBar\\(").findAll(screen).count())
    }

    @Test fun routeTitleAndIcon() {
        assertEquals("rules", Routes.RULES)
        assertTrue("composable(Routes.RULES)" in shell)
        assertTrue("Routes.RULES -> \"Rules guide\"" in shell)
        assertEquals(IconMeaning.Rules, titleIconFor(Routes.RULES))
        assertNotNull(gridFor(IconMeaning.Rules))
    }

    @Test fun allToolsListsTheGuide() {
        assertEquals("Rules guide", ProTool.RULES.title)
        assertEquals(Routes.RULES, ProTool.RULES.route)
        assertEquals(IconMeaning.Rules, ProTool.RULES.meaning)
        assertTrue(ProTool.RULES in proHubSections().first { it.title == "Basics" }.tools)
        assertTrue(searchTools().any { it.route == Routes.RULES })
        assertEquals(Routes.RULES, matchTools("mechanics", searchTools()).first().route)
    }
}
