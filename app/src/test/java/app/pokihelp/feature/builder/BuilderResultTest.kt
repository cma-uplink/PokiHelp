package app.pokihelp.feature.builder

import android.app.Application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.domain.builder.BuilderChoice
import app.pokihelp.core.domain.builder.BuilderPick
import app.pokihelp.core.domain.builder.BuilderRequest
import app.pokihelp.core.domain.builder.BuilderResult
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.installFakeSprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], qualifiers = "w393dp-h2400dp-mdpi", application = Application::class)
class BuilderResultTest {
    @get:Rule val compose = createComposeRule()
    private val data = RealData.data
    private val request = BuilderRequest(BuilderTask.BETTER, BuilderSamples.team)
    private var ui by mutableStateOf<BuilderUi>(BuilderUi.Ask())
    private val applied = ArrayList<List<TeamSlot>>()
    private val said = ArrayList<String>()

    @Before fun sprites() = installFakeSprites()

    private fun done(r: BuilderResult = BuilderSamples.result) = BuilderUi.Done(r.request, r, r.changes.indices.toSet(), r.after)
    private fun show(first: BuilderUi) {
        ui = first
        val act = BuilderActions(
            onTick = { said += "tick $it" }, onApply = { applied += it }, onCancel = { said += "cancel" }, onKeepLooking = { said += "keep" }, onNotForMe = { id, why -> said += "$id $why" },
            onOwn = { said += "own $it" }, onCloseOwn = { said += "close $it" }, onPickTeam = { said += "team $it" }, onStart = { said += "start" }, onAgain = { said += "again" },
        )
        compose.setContent { PokiHelpTheme(darkTheme = false) { BuilderResultPage(ui, data, act, usage = { null }) } }
    }
    private fun choice(c: BuilderChoice, onAdd: (BuilderPick) -> Unit = {}, onOwn: () -> Unit = {}) =
        compose.setContent { PokiHelpTheme(darkTheme = false) { ChoiceCards(c, data, onAdd, { p, why -> said += "${p.speciesId} $why" }, onOwn) } }
    private fun node(text: String) = compose.onNode(hasText(text) and hasClickAction())
    private fun count(text: String) = compose.onAllNodesWithText(text, substring = true).fetchSemanticsNodes().size

    @Test fun `old and new grade with what it wins and gives up`() {
        show(done())
        compose.onNodeWithContentDescription("Grade B, 69 of 100, to Grade A, 76 of 100").assertExists()
        compose.onNodeWithText("Their Tyranitar").assertExists()
        assertEquals("three first", 0, count("Their Sneasler"))
        compose.onNodeWithText("Their Rillaboom: its Grassy Glide knocks out Swampert").assertExists()
        compose.onNodeWithText("Keeping Garchomp's moves costs 1.8 points.").assertExists()
        node("Apply").performClick()
        assertEquals(1, applied.size)
        assertEquals("swampert", applied.single()[5].speciesId)
    }

    @Test fun `while the score is worked out no number stands there`() {
        show(done().copy(ticked = setOf(0), score = null))
        compose.onNodeWithContentDescription("Grade B, 69 of 100. Working out the new score").assertExists()
        assertEquals(0, count("76"))
        assertEquals("both lists say what they are about", 2, count(ALL_TICKED))
    }

    @Test fun `with nothing ticked there is no Apply`() {
        show(done().copy(ticked = emptySet(), score = BuilderSamples.result.before))
        assertEquals(0, count("Apply"))
        compose.onNodeWithContentDescription("Slot 6, Rillaboom to Swampert").assertIsOff().performClick()
        assertEquals(listOf("tick 0"), said)
    }

    @Test fun `what else can be done is not ticked and has its own place`() {
        show(done())
        compose.onNodeWithContentDescription("Slot 5, Gholdengo to Corviknight").assertIsOff().performClick()
        assertEquals(listOf("tick 3"), said)
    }

    @Test fun `ticks that break a rule can't be applied`() {
        val twice = BuilderSamples.result.copy(more = listOf(BuilderSamples.item.copy(slot = 4, who = "Gholdengo")))
        show(done(twice).copy(ticked = setOf(1, 3), score = BuilderSamples.score(70.0)))
        compose.onNode(hasText("Apply") or hasContentDescription("Apply", substring = true)).performClick()
        assertTrue(applied.isEmpty())
    }

    @Test fun `nothing better is said with what the team does well`() {
        show(done(BuilderSamples.nothing))
        compose.onNodeWithText(BuilderSamples.nothing.verdict!!).assertExists()
        assertEquals(0, count("Apply"))
        ui = done(BuilderSamples.nothing.copy(verdict = null, more = emptyList()))
        compose.onNodeWithText(NOTHING_BETTER).assertExists()
    }

    @Test fun `a team edited meanwhile is one line and a way to run again`() {
        show(done().copy(teamChanged = true))
        compose.onNodeWithText("The team changed meanwhile. Nothing was applied.").assertExists()
        node("Run again").performClick()
        assertEquals(listOf("again"), said)
    }

    @Test fun `everything locked says so and leads to the locks`() {
        show(BuilderUi.AllLocked(request.copy(slots = request.slots.map { lockWhole(it, true) })))
        compose.onNodeWithText(EVERYTHING_LOCKED).assertExists()
        node(CHANGE_LOCKS).performClick()
        compose.onNodeWithContentDescription("Lock the whole set of Garchomp").performClick()
        node("Done").performClick()
        assertEquals(listOf("start"), said)
    }

    @Test fun `the time limit offers to keep looking`() {
        show(done(BuilderSamples.result.copy(timedOut = true)))
        compose.onNode((hasText(KEEP_LOOKING) or hasContentDescription("Keep looking for more")) and hasClickAction()).performClick()
        assertEquals(listOf("keep"), said)
    }

    @Test fun `the best pick shows all its reasons and the others their own kind`() {
        choice(BuilderSamples.choice)
        compose.onNodeWithText("Rillaboom's Grassy Glide knocks it out in one hit").assertExists()
        listOf("Takes it safely", "Threatens the attacker", "Pulls or blocks it", "Fills a gap").forEach { assertEquals(it, 1, count(it)) }
        assertEquals("four at first", 0, count("Milotic"))
        node("Show 1 more").performClick()
        assertEquals(1, count("Milotic"))
    }

    @Test fun `an alternative opens with how it compares`() {
        choice(BuilderSamples.choice)
        assertEquals(0, count(COMPARED))
        compose.onNodeWithText("Corviknight", useUnmergedTree = true).performClick()
        compose.onNodeWithText(COMPARED).assertExists()
        compose.onNodeWithText("Better: a second Tailwind if Whimsicott falls").assertExists()
        compose.onNodeWithText("Worse: it can't knock out Tyranitar").assertExists()
    }

    @Test fun `not for me asks why`() {
        choice(BuilderSamples.choice)
        compose.onNode((hasText(NOT_FOR_ME) or hasContentDescription("Swampert is not for me")) and hasClickAction()).performClick()
        NotForMe.entries.forEach { assertEquals(it.label, 1, count(it.label)) }
        compose.onNode(hasText(NotForMe.WRONG_STYLE.label)).performClick()
        assertEquals(listOf("swampert WRONG_STYLE"), said)
    }

    @Test fun `adding and choosing my own`() {
        val added = ArrayList<String>()
        choice(BuilderSamples.choice.copy(shortBecause = "Only a few can take Rock moves here."), { added += it.speciesId }) { said += "own" }
        listOf("Add Swampert", "Add Corviknight").forEach {
            // The compact button is drawn 40dp high; what counts is where a finger reaches it.
            val touch = compose.onNodeWithContentDescription(it).performClick().fetchSemanticsNode().touchBoundsInRoot
            assertTrue("$it $touch", touch.height >= 48f && touch.width >= 48f)
        }
        compose.onNodeWithText("Only a few can take Rock moves here.").assertExists()
        compose.onNode(hasText(OWN_CHOICE)).performClick()
        assertEquals(listOf("swampert", "corviknight"), added)
        assertEquals(listOf("own"), said)
    }

    @Test fun `no pick and nothing to fix are said`() {
        choice(BuilderChoice("", null, emptyList(), alreadyFine = "Your team already handles Rock."))
        compose.onNodeWithText("Your team already handles Rock.").assertExists()
        assertEquals(0, count(NO_PICK))
    }

    @Test fun `better when reads as one sentence with or without its opening`() {
        assertEquals("The better choice when it rains", betterWhenLine("it rains"))
        assertEquals("The better choice when it rains", betterWhenLine("the better choice when it rains."))
    }

    @Test fun `a risky own Pokémon can always be added`() {
        show(done(BuilderSamples.nothing).copy(own = OwnUi("sylveon", BuilderSamples.risky)))
        compose.onNodeWithText("Hyper Voice hits both of their Pokémon for 40 to 48%").assertExists()
        compose.onNodeWithText("Without Rillaboom you lose Fake Out").assertExists()
        node(SEE_BETTER).performClick()
        node(ADD_ANYWAY).performClick()
        assertEquals(listOf("close true"), said)
        assertEquals("sylveon", applied.single()[5].speciesId)
    }

    @Test fun `one that no team can hold says why`() {
        show(done(BuilderSamples.nothing).copy(own = OwnUi("garchomp", BuilderSamples.risky.copy(speciesId = "garchomp", fit = OwnFit.RISKY, slots = null, gain = null, place = null, impossible = "Garchomp is already on the team."))))
        compose.onNodeWithText("Garchomp is already on the team.").assertExists()
        assertEquals(0, count(ADD_ANYWAY))
    }

    @Test fun `finished teams are picked one at a time`() {
        show(BuilderUi.Teams(request, BuilderSamples.teams))
        compose.onNode(hasContentDescription("Team 2", substring = true)).performClick()
        node(USE_TEAM).performClick()
        assertEquals(listOf("team 1"), said)
        assertEquals(BuilderSamples.teams.teams[0].slots, applied.single())
    }
}
