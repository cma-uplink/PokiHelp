package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onFirst
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.DamagePair
import app.pokihelp.feature.teams.page.FixUi
import app.pokihelp.feature.teams.page.FoeChoices
import app.pokihelp.feature.teams.page.FoeSetPage
import app.pokihelp.feature.teams.page.FoesChip
import app.pokihelp.feature.teams.page.MatchupFixBody
import app.pokihelp.feature.teams.page.MatchupFixSheet
import app.pokihelp.feature.teams.page.SpeedLineCaption
import app.pokihelp.feature.teams.page.SpeedLinePage
import app.pokihelp.feature.teams.page.SpeedLineSize
import app.pokihelp.feature.teams.page.SpeedLineView
import app.pokihelp.feature.teams.page.SpeedSwitches
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.ThreatsPart
import app.pokihelp.feature.teams.page.ThreatsTab
import app.pokihelp.feature.teams.page.analysisPart
import app.pokihelp.feature.teams.page.damagePart
import app.pokihelp.feature.teams.page.speedOrder
import app.pokihelp.ui.BarTab
import org.junit.Test

/** The team page's Defense, Offense, Threats, Speed and Damage tabs (T4 to T9) with the sheets and pages they open, worked out by the app's own engines. */
class TeamTabsBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures

    @Test @Board("T4-defense") fun defense() = board { TeamPageBoard(TeamTab.DEFENSE) }
    @Test @Board("T4a-defense-type") fun defenseType() {
        show { TeamPageBoard(TeamTab.DEFENSE, bars = false) }
        compose.onNode(hasContentDescription("Rock:", substring = true)).performClick()
        save()
    }
    @Test @Board("T5-offense") fun offense() = board { TeamPageBoard(TeamTab.OFFENSE) }
    @Test @Board("T5a-offense-type") fun offenseType() {
        show { TeamPageBoard(TeamTab.OFFENSE, bars = false) }
        compose.onNode(hasContentDescription("Fairy:", substring = true)).performClick()
        save()
    }

    @Test @Board("T6-threats") fun threats() = board { TeamPageBoard(TeamTab.THREATS) }
    @Test @Board("T6-threats", extra = "320", width = 320, height = 900) fun threatsNarrow() = board { TeamPageBoard(TeamTab.THREATS) }
    @Test @Board("T4-defense", extra = "320", width = 320, height = 900) fun defenseNarrow() = board { TeamPageBoard(TeamTab.DEFENSE) }
    @Test @Board("T8-speed", extra = "320", width = 320, height = 1000) fun speedNarrow() = board { TeamPageBoard(TeamTab.SPEED) }
    @Test @Board("T9-damage", extra = "320", width = 320, height = 900) fun damageNarrow() = board { TeamPageBoard(TeamTab.DAMAGE, f.full.with(TeamTab.DAMAGE, damagePart(f.full.input.copy(pair = pair)) {}), pair = pair) }
    @Test @Board("T6-threats-font-1.3") fun threatsLargeText() = board { TeamPageBoard(TeamTab.THREATS) }
    @Test @Board("T6-threats-tablet") fun threatsTablet() = board {
        WithRail { TeamPageBoard(TeamTab.THREATS, bars = false) }
    }
    @Test @Board("T6a-threats-open") fun threatOpen() = board {
        // Without the brain's own top list a foe is judged against each of its common sets.
        // The full team beats them all, so members leave until one set stays unbeaten.
        val (part, row) = (6 downTo 1).firstNotNullOf { n ->
            val p = analysisPart(TeamTab.THREATS, f.full.input.copy(brain = null, slots = f.rain.take(n)), AnalysisCache()) {} as ThreatsPart
            p.rows.filter { it.setCount?.lost?.isNotEmpty() == true }.minByOrNull { it.level != ThreatLevel.WATCH }?.let { p to it }
        }
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = Spacing.lg)) {
            ThreatsTab(
                part.copy(rows = listOf(row) + part.rows.filter { it.foe != row.foe }.take(1)), false, { FoesChip(f.data, part.foes, emptyList(), FoeChoices()) }, onFix = {},
                startOpen = row.foe,
            ) {}
        }
    }

    private fun fix(ui: FixUi) = board {
        CompositionLocalProvider(LocalInspectionMode provides true) {
            TeamPageBoard(TeamTab.THREATS, bars = false)
            PixelBottomSheet({}, title = "Fix Mega Floette") {
                Column(Modifier.padding(start = Spacing.lg, end = Spacing.lg, bottom = Spacing.xl)) { MatchupFixBody(ui, f.data, f.rain, onImprove = {}) {} }
            }
        }
    }
    @Test @Board("T7a-fix-looking") fun fixLooking() = fix(FixUi.Working)
    /** The app's own sheet and search, on a foe that one change answers. */
    @Test @Board("T7b-fix-found") fun fixFound() {
        val foe = f.fixable.foe
        show {
            CompositionLocalProvider(LocalInspectionMode provides true) {
                TeamPageBoard(TeamTab.THREATS, bars = false)
                MatchupFixSheet(f.brain, f.rain, null, foe.form.id, displayName(foe.form), {}, {}) {}
            }
        }
        compose.waitUntil(120_000) { compose.onAllNodes(hasText("Next fix") or hasText("no other", substring = true, ignoreCase = true)).fetchSemanticsNodes().isNotEmpty() || compose.onAllNodesWithText("Apply").fetchSemanticsNodes().isNotEmpty() }
        save()
    }
    @Test @Board("T7c-fix-none") fun fixNone() = fix(FixUi.Done(null))
    @Test @Board("T7d-fix-timeout") fun fixOutOfTime() = fix(FixUi.Done(null, timedOut = true))

    private fun conditions(vararg taps: String) {
        compose.onNodeWithText("Conditions").performClick()
        taps.forEach { compose.onAllNodesWithContentDescription(it).onFirst().performScrollTo().performClick() }
    }
    @Test @Board("T8-speed") fun speed() {
        show { TeamPageBoard(TeamTab.SPEED) }
        conditions("Trick Room", "Terrain", "Yours as if each held a Choice Scarf") // Pelipper brings the rain
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onAllNodes(hasContentDescription("Rillaboom, yours", substring = true) and hasClickAction()).onLast().performClick()
        save()
    }
    /** The end of the page: the open row and the rows under it. */
    @Test @Board("T8-speed", extra = "scrolled", height = 800) fun speedEnd() {
        show { TeamPageBoard(TeamTab.SPEED) }
        conditions("Trick Room", "Terrain", "Yours as if each held a Choice Scarf")
        compose.onNodeWithContentDescription("Close").performClick()
        compose.onAllNodes(hasContentDescription("Rillaboom, yours", substring = true) and hasClickAction()).onLast().performScrollTo().performClick()
        save()
    }
    @Test @Board("T8a-speed-conditions") fun speedConditions() {
        show { TeamPageBoard(TeamTab.SPEED, bars = false) }
        conditions("Trick Room", "Terrain", "Yours as if each held a Choice Scarf") // Pelipper brings the rain
        save()
    }
    private val trickRoom = SpeedSwitches(trickRoom = true)
    @Test @Board("T8b-speed-full") fun speedLine() = board {
        Column(Modifier.fillMaxSize()) { Box(Modifier.weight(1f)) { SpeedLinePage(f.full.speed!!, trickRoom, {}, {}) {} }; BottomBar(BarTab.Teams) }
    }
    @Test @Board("T8c-speed-tapped") fun speedTapped() = board {
        val part = f.full.speed!!
        val rows = speedOrder(part.lines, trickRoom, part.turnOne)
        Column(Modifier.fillMaxSize().padding(horizontal = Spacing.lg)) {
            SpeedLineCaption(true, Modifier.height(40.dp)) {}
            BoxWithConstraints { SpeedLineView(rows, true, maxWidth, SpeedLineSize.TAB, startPicked = rows.indexOfFirst { it.line.slot == null && it.line.species.id == "kingambit" }) {} }
        }
    }

    private val pair = DamagePair(mine = 3, foe = "incineroar")
    @Test @Board("T9-damage") fun damage() = board {
        val input = f.full.input.copy(pair = pair)
        TeamPageBoard(TeamTab.DAMAGE, f.full.with(TeamTab.DAMAGE, damagePart(input) {}), pair = pair)
    }
    @Test @Board("T18b-options-conditions") fun conditions() {
        show { TeamPageBoard(TeamTab.DAMAGE, f.full.with(TeamTab.DAMAGE, damagePart(f.full.input.copy(pair = pair)) {}), pair = pair) }
        compose.onNodeWithContentDescription("more Conditions options", substring = true).performSemanticsAction(SemanticsActions.OnClick)
        save()
    }
    /** The end of the page: the field's chips. */
    @Test @Board("T9-damage", extra = "scrolled", height = 700) fun damageEnd() {
        val input = f.full.input.copy(pair = pair)
        show { TeamPageBoard(TeamTab.DAMAGE, f.full.with(TeamTab.DAMAGE, damagePart(input) {}), pair = pair) }
        compose.onRoot().performTouchInput { repeat(3) { swipeUp(startY = height * 0.8f, endY = height * 0.3f) } }
        save()
    }
    @Test @Board("T9a-damage-foe-set") fun foeSet() = board {
        val foe = damagePart(f.full.input.copy(pair = pair)) {}.foe!!
        FoeSetPage(foe.copy(edited = true), f.data, f.state(), { null }, { _, _ -> }) {}
    }
}
