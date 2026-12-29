package app.pokihelp.feature.meta

import android.app.Application
import androidx.activity.OnBackPressedDispatcher
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.brain.MetaBrainFixture
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Meta's lists on small phones and with large text, the search field and Back. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-mdpi", application = Application::class)
class MetaUiTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val smogon = buildMetaState(data, MetaBrainFixture.usageFile, null, doubles = true)

    private var width by mutableStateOf(320)
    private var scale by mutableStateOf(1f)

    /** [content] as wide as a list is on a phone of [width] dp, with 16dp at each side. */
    private fun show(content: @Composable () -> Unit) = compose.setContent {
        CompositionLocalProvider(LocalDensity provides Density(1f, scale)) {
            PokiHelpTheme(darkTheme = false) { Surface(Modifier.fillMaxSize()) { Column(Modifier.requiredWidth((width - 32).dp).verticalScroll(rememberScrollState())) { key(width, scale) { content() } } } }
        }
    }

    @Test fun everyNameOnTheSmogonListIsWhole() {
        val rows = smogon.rows
        assertTrue(rows.size > 50)
        show { rows.forEach { MetaUsageRow(it, usageSetLine(it.mon, data), {}) } }
        for ((w, s) in listOf(320 to 1f, 360 to 1f, 320 to 1.3f, 360 to 1.3f)) {
            width = w; scale = s
            compose.waitForIdle()
            val cut = rows.map { it.name }.distinct().filter { name ->
                val nodes = compose.onAllNodes(hasText(name), useUnmergedTree = true).fetchSemanticsNodes()
                assertTrue("$name is on the list", nodes.isNotEmpty())
                nodes.any { n ->
                    val out = mutableListOf<TextLayoutResult>()
                    n.config.getOrNull(SemanticsActions.GetTextLayoutResult)!!.action!!(out)
                    // Nothing left out, and no word broken in two.
                    out.single().let { l -> l.didOverflowHeight || l.multiParagraph.didExceedMaxLines || (0 until l.lineCount).any { i -> l.isLineEllipsized(i) } || (0 until l.lineCount - 1).any { i -> l.getLineEnd(i).let { e -> name[e - 1].isLetterOrDigit() && name[e].isLetterOrDigit() } } }
                }
            }
            assertEquals("cut at $w dp, text $s", emptyList<String>(), cut)
        }
    }

    @Test fun sixSpritesFitATeamRow() {
        val team = MetaBrainFixture.tournaments.tournaments.flatMap { it.teams }.first { it.slots.size == 6 }
        show { TeamLine(team, data, "team", {}, {}) }
        for ((w, s, least) in listOf(Triple(360, 1f, 32), Triple(320, 1f, 24), Triple(320, 1.3f, 20))) {
            width = w; scale = s
            compose.waitForIdle()
            val sprites = compose.onAllNodes(hasTestTag(TEAM_SPRITE_TAG), useUnmergedTree = true).fetchSemanticsNodes().map { it.boundsInRoot }
            println("team sprites at $w dp, text $s: ${sprites.map { it.width }}")
            assertEquals(6, sprites.size)
            assertTrue("${sprites.first().width} at $w dp, text $s", sprites.all { it.width >= least && it.width == it.height })
            assertTrue("apart", sprites.zipWithNext().all { (a, b) -> a.right <= b.left })
        }
    }

    private var searching by mutableStateOf(true)
    private var query by mutableStateOf("gar")
    private var left = 0
    private lateinit var back: OnBackPressedDispatcher

    private fun usage(s: MetaState, online: Boolean = true) = compose.setContent {
        CompositionLocalProvider(LocalInspectionMode provides true) { // no app container, nothing to load
        back = LocalOnBackPressedDispatcherOwner.current!!.onBackPressedDispatcher
        androidx.activity.compose.BackHandler { left++ }
        PokiHelpTheme(darkTheme = false) {
            Surface(Modifier.fillMaxSize()) {
                UsageTab(s, data, rememberLazyListState(), false, {}, {}, query, { query = it }, 0, {}, {}, searching = searching, onSearching = { searching = it }, online = online)
            }
        }
        }
    }

    @Test fun backEndsTheSearchFirst() {
        usage(smogon)
        compose.runOnIdle { back.onBackPressed() }
        compose.waitForIdle()
        assertEquals(listOf(false, "", 0), listOf(searching, query, left))
        compose.runOnIdle { back.onBackPressed() }
        assertEquals("then it leaves the screen", 1, left)
    }

    @Test fun smogonSharesKeepTheirNameWhileSearching() {
        usage(smogon)
        assertTrue(compose.onAllNodes(hasText("Smogon", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
        compose.onNodeWithContentDescription("Close search").assertExists()
    }

    @Test fun smogonSharesKeepTheirNameOffline() {
        searching = false
        usage(smogon, online = false)
        assertTrue(compose.onAllNodes(hasText("Smogon", substring = true), useUnmergedTree = true).fetchSemanticsNodes().isNotEmpty())
    }
}
