package app.pokihelp.feature.guide

import androidx.compose.ui.test.performScrollToNode
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.hasContentDescription
import androidx.datastore.preferences.core.edit
import android.app.Application
import app.pokihelp.TestApp
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.unit.Density
import androidx.test.core.app.ApplicationProvider
import app.pokihelp.AppContainer
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.ThemeMode
import app.pokihelp.core.data.settingsDataStore
import app.pokihelp.core.designsystem.TourSpots
import app.pokihelp.core.designsystem.mascot.MascotSetting
import app.pokihelp.feature.builder.BuildDraft
import app.pokihelp.ui.PokiHelpAppUi
import com.github.takahirom.roborazzi.captureRoboImage
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The whole app with its real pages, stores and navigation, offline, and the guide walking through it: every card must light the control it names. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w360dp-h740dp-mdpi", application = TestApp::class)
class GuideWalkTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private val guide = GuideRunner()
    private val context get() = ApplicationProvider.getApplicationContext<Application>()
    private lateinit var container: AppContainer
    private val proxy = listOf("http", "https")

    @Before fun offline() {
        proxy.forEach { System.setProperty("$it.proxyHost", "127.0.0.1"); System.setProperty("$it.proxyPort", "9") }
        container = AppContainer(context)
        runBlocking {
            // Files outlive a test in the same process.
            context.settingsDataStore.edit { it.clear() }
            container.teams.update { emptyList() }
            container.preferences.setReducedMotion(true)
            container.preferences.setMascot(MascotSetting.OFF)
        }
    }

    @After fun online() = proxy.forEach { System.clearProperty("$it.proxyHost"); System.clearProperty("$it.proxyPort") }

    private fun open(upgrade: Boolean = true, dark: Boolean = false, font: Float = 1f) {
        runBlocking {
            container.preferences.markFirstRunDoneForUpgrade()
            container.preferences.setThemeMode(if (dark) ThemeMode.DARK else ThemeMode.LIGHT)
        }
        compose.setContent {
            CompositionLocalProvider(LocalDensity provides Density(LocalDensity.current.density, font)) {
                PokiHelpAppUi(container, firstInstallTime = 1L, lastUpdateTime = if (upgrade) 86_400_000L else 1L, guide = guide)
            }
        }
        compose.waitUntil(30_000) { compose.onAllNodes(hasText("Home")).fetchSemanticsNodes().isNotEmpty() || guide.running }
        runBlocking { container.repository.data.first { it != null } }
        compose.waitForIdle()
    }

    private fun button(label: String) = compose.onNode(hasText(label) and hasClickAction())
    private fun cardThere() = compose.onAllNodes(androidx.compose.ui.test.hasTestTag(GUIDE_CARD_TAG)).fetchSemanticsNodes().isNotEmpty()
    private fun cardBounds() = compose.onNodeWithTag(GUIDE_CARD_TAG).fetchSemanticsNode().boundsInRoot

    /** Waits for the card at [i] and gives what it lights. */
    private fun settled(lesson: Lesson, i: Int): Rect? {
        val c = lesson.cards[i]
        val where = "${lesson.id} ${i + 1} \"${c.title}\" ${c.page} ${c.spot}"
        try {
            compose.waitUntil(20_000) { guide.index == i && cardThere() && TourSpots.lit == c.spot }
        } catch (e: Throwable) { throw AssertionError("$where: lit ${TourSpots.lit}, on the page: ${TourSpots.has(c.spot)}", e) }
        compose.waitForIdle()
        return TourSpots.boundsOf(c.spot).also { assertNotNull("$where is not in sight", it) }
    }

    private fun walk(vararg ids: String, tag: String? = null, shots: Set<String> = emptySet()) {
        val wrong = mutableListOf<String>()
        ids.forEach { id ->
            val lesson = lessonById(id)!!
            compose.runOnIdle { guide.start(id) }
            lesson.cards.forEachIndexed { i, c ->
                val at = "$id ${i + 1} ${c.spot}"
                val lit = try { settled(lesson, i) } catch (e: AssertionError) { wrong += e.message.orEmpty(); null }
                if (tag != null && ("$id${i + 1}" in shots || shots.isEmpty())) compose.onRoot().captureRoboImage("build/guide/$tag-$id-${"%02d".format(i + 1)}.png")
                compose.onNodeWithTag(GUIDE_CARD_TAG).assertIsDisplayed()
                if (lit != null) {
                    val card = cardBounds()
                    val seen = if (lit.overlaps(card)) maxOf(card.top - lit.top, lit.bottom - card.bottom, card.left - lit.left, lit.right - card.right) else lit.height
                    if (seen < minOf(40f, lit.height)) wrong += "$at: the card $card leaves $seen of $lit in sight"
                }
                if (i < lesson.cards.lastIndex) button("Next").performClick()
            }
            button("Done").performClick()
            compose.waitUntil(5_000) { !guide.running }
            compose.waitForIdle()
        }
        assertEquals("", wrong.joinToString("\n"))
    }

    private val lessons = LESSONS.map { it.id }.toTypedArray()

    @Test fun everyCardLightsItsControl() { open(); walk(*lessons, tag = "phone") }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi") fun largeTextOnTheSmallestPhone() { open(font = 1.3f, dark = true); walk(*lessons, tag = "small") }

    @Test @Config(qualifiers = "w800dp-h360dp-land-mdpi") fun aPhoneOnItsSide() { open(); walk(*lessons, tag = "side") }

    @Test @Config(qualifiers = "w800dp-h1280dp-mdpi") fun aTablet() { open(dark = true); walk(*lessons, tag = "tablet") }

    @Test @Config(qualifiers = "w1280dp-h800dp-land-mdpi") fun aTabletOnItsSide() { open(); walk(*lessons, tag = "wide") }

    /** Nothing of the user's is touched: the teams, the build left unfinished and every setting are the same bytes after all lessons. */
    @Test fun theUsersDataStaysAsItWas() {
        val mine = Team("mine", "Rain", List(6) { if (it == 0) TeamSlot("garchomp", moves = listOf("earthquake", null, null, null)) else TeamSlot() })
        runBlocking { container.teams.update { listOf(mine) }; container.preferences.setFormat(BattleFormat.DOUBLES) }
        container.buildDrafts.save(BuildDraft("garchomp", mine.slots))
        open()
        // Home notes which data it has shown and which regulation is played: that is the app's own, so it comes before the snapshot.
        compose.waitUntil(20_000) { runBlocking { container.preferences.lastSeenMetaStamp.first() != null && container.preferences.regulationSeen.first() != null } }
        val teams = runBlocking { container.teams.teams.first().teams }
        val before = settings()
        val drafts = drafts()
        walk(*lessons)
        assertEquals(teams, runBlocking { container.teams.teams.first().teams })
        assertEquals(before, settings())
        assertEquals(drafts, drafts())
        assertEquals(LESSONS.map { it.id }.toSet(), runBlocking { container.preferences.finishedLessons.first() })
    }

    private fun settings(): Map<String, Any> = runBlocking { context.settingsDataStore.data.first().asMap().mapKeys { it.key.name } - setOf("guide_finished", "tour_seen") }
    private fun drafts(): Any? = runBlocking { container.buildDrafts.read() }

    /** A new install is asked: with a yes the first lesson comes, its last card leads on, and it is not offered again. */
    @Test fun aNewInstallIsOfferedTheFirstLesson() {
        open(upgrade = false)
        asked()
        assertFalse(guide.running)
        button("Show me").performClick()
        compose.waitUntil(20_000) { guide.lesson?.id == LESSON_WAY }
        val way = lessonById(LESSON_WAY)!!
        way.cards.indices.forEach { i -> settled(way, i); if (i < way.cards.lastIndex) button("Next").performClick() }
        button("Go on").performClick()
        settled(lessonById(LESSON_BUILD)!!, 0)
        assertEquals(LESSON_BUILD, guide.lesson?.id)
        button("Skip").performClick()
        compose.waitUntil(5_000) { runBlocking { container.preferences.tourSeen.first() } == true }
        assertEquals(setOf(LESSON_WAY), runBlocking { container.preferences.finishedLessons.first() }) // the skipped one is not finished
    }

    private fun asked() = compose.waitUntil(20_000) { compose.onAllNodes(hasText(ASK_TITLE)).fetchSemanticsNodes().isNotEmpty() }

    /** With a no the pop-up says where the guide is, and nobody is asked twice. */
    @Test fun whoSaysNoIsToldWhereItIs() {
        open(upgrade = false)
        asked()
        button("No, thanks").performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Guide is near the bottom, under About", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        button("Got it").performClick()
        compose.waitUntil(5_000) { runBlocking { container.preferences.tourSeen.first() } == true }
        assertFalse(guide.running)
        assertTrue(compose.onAllNodes(hasText(ASK_TITLE)).fetchSemanticsNodes().isEmpty())
    }

    @Test fun anUpgradeIsLeftAlone() {
        open(upgrade = true)
        compose.mainClock.advanceTimeBy(5_000)
        assertFalse(guide.running)
    }

    /** Skip and Back: system Back is one card back, over the example pages too, and closes on the first card; the app is where it was. */
    @Test fun backIsOneCardBack() {
        open()
        val hand = lessonById(LESSON_HAND)!!
        compose.runOnIdle { guide.start(LESSON_HAND) }
        repeat(3) { settled(hand, it); button("Next").performClick() }
        settled(hand, 3) // the slot editor, which has a Back of its own
        for (i in 2 downTo 0) { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; settled(hand, i) }
        button("Next").performClick()
        settled(hand, 1)
        button("Back").performClick()
        settled(hand, 0)
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.waitForIdle()
        assertFalse(guide.running)
        assertFalse(compose.activity.isFinishing)
        assertTrue(runBlocking { container.preferences.finishedLessons.first() }.isEmpty())
        compose.onNodeWithText("All tools", substring = true).assertExists() // Home again
    }

    private fun shot(name: String) { compose.waitForIdle(); compose.onRoot().captureRoboImage("build/guide/page-$name.png") }

    /** The Guide page is reached from Settings and from All tools, ticks what is finished, and a row starts its lesson; closing comes back to the page. */
    private fun guidePage(tag: String) {
        runBlocking { container.preferences.addFinishedLesson(LESSON_WAY) }
        compose.onNode(hasContentDescription("Settings") and hasClickAction()).performClick()
        compose.onAllNodes(hasScrollToNodeAction()).onLast().performScrollToNode(hasText("Lessons for every part of the app", substring = true))
        compose.onNode(hasText("Lessons for every part of the app", substring = true) and hasClickAction()).assertIsDisplayed()
        shot("$tag-settings")
        compose.onNode(hasText("Lessons for every part of the app", substring = true) and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Pokémon basics")).fetchSemanticsNodes().isNotEmpty() }
        shot("$tag-list")
        LESSONS.forEach { compose.onNode(hasText(it.caption) and hasClickAction()).assertExists() }
        compose.onNode(hasText("Dex and meta") and hasClickAction()).performScrollTo().performClick()
        settled(lessonById(LESSON_DEX)!!, 0)
        button("Skip").performClick()
        compose.waitUntil(5_000) { !guide.running }
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Pokémon basics")).fetchSemanticsNodes().isNotEmpty() }
    }

    @Test fun theGuidePage() {
        open()
        guidePage("phone")
        repeat(2) { compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }; compose.waitForIdle() }
        compose.onNodeWithText("All tools", substring = true).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Guide")).fetchSemanticsNodes().isNotEmpty() }
        compose.onNode(hasText("Guide") and hasClickAction()).performScrollTo()
        shot("phone-tools")
    }

    @Test @Config(qualifiers = "w320dp-h640dp-mdpi") fun theGuidePageSmallAndLarge() { open(font = 1.3f, dark = true); guidePage("small") }

    /** The "?" of a page starts the lesson about it. */
    @Test fun helpShowsTheLesson() {
        open()
        compose.onNode(hasText("Dex") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNode(hasContentDescription("help", substring = true, ignoreCase = true) and hasClickAction()).performClick()
        compose.waitUntil(5_000) { compose.onAllNodes(hasText("Show me how")).fetchSemanticsNodes().isNotEmpty() }
        button("Show me how").performScrollTo().performClick()
        settled(lessonById(LESSON_DEX)!!, 0)
    }

    /** TalkBack reads the card only: the page under the grey is not in the tree. A tap on what is lit goes on. */
    @Test fun thePageUnderneathIsHidden() {
        open()
        val way = lessonById(LESSON_WAY)!!
        compose.runOnIdle { guide.start(LESSON_WAY) }
        val lit = settled(way, 0)!!
        compose.onNodeWithText("All tools", substring = true).assertDoesNotExist()
        val buttons = compose.onAllNodes(hasClickAction()).fetchSemanticsNodes()
        assertEquals(2, buttons.size)
        buttons.forEach { assertTrue("${it.size}", it.size.height >= 48 && it.size.width >= 48 && it.config.contains(SemanticsActions.OnClick)) }
        compose.onRoot().performTouch(lit)
        settled(way, 1)
    }

    private fun androidx.compose.ui.test.SemanticsNodeInteraction.performTouch(at: Rect) { performTouchInput { down(at.center); up() } }
}
