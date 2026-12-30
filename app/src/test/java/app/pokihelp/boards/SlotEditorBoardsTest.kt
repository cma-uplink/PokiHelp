package app.pokihelp.boards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.snapshots.Snapshot
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import app.pokihelp.MemoryPrefsStore
import app.pokihelp.core.data.BlocksStore
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.settings.DontSuggest
import app.pokihelp.feature.settings.LocalDontSuggest
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.page.AbilityPickSheet
import app.pokihelp.feature.teams.page.FINDING_REPLACEMENT
import app.pokihelp.feature.teams.page.ITEM_FILTER_TITLE
import app.pokihelp.feature.teams.page.SLOT_TIPS
import app.pokihelp.feature.teams.page.SheetField
import app.pokihelp.feature.teams.page.SlotEditorPage
import app.pokihelp.feature.teams.page.SlotStart
import app.pokihelp.feature.teams.page.TeamPageNav
import app.pokihelp.ui.LocalWindowHeight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Test

/** T10 to T11, T13 to T18a: the slot editor and the pop-ups of its fields, opened through the page itself. */
class SlotEditorBoardsTest(look: String) : BoardTest(look) {
    private val f = SlotFixtures
    private val dont = DontSuggest(BlocksStore(MemoryPrefsStore(), io = Dispatchers.Unconfined), CoroutineScope(Dispatchers.Unconfined))
    /** A move of Garchomp almost nobody runs, so the Set check has something to say. */
    private val rare = f.garchomp.copy(moves = listOf("earthquake", "dragonclaw", "rockslide", "aerialace"))

    @Composable private fun Editor(slot: TeamSlot = f.garchomp, slots: List<TeamSlot> = f.team(slot), at: Int = 3, field: SheetField? = null, start: SlotStart = SlotStart()) = SlotEditorPage(
        TeamFixtures.state(slots), at, object : TeamEditorActions {}, f.data, f.used(slots[at]), TeamPageNav(), {}, {}, {}, field, canUndo = true,
        brain = TeamFixtures.brain, mostUsedOf = f::used, sources = SlotFixtures.Sources, start = start,
    )

    @Test @Board("T10-slot-editor") fun editor() = board { Editor(rare) }
    @Test @Board("T10-slot-editor-font-1.3") fun largeText() = board { Editor(f.garchomp) }
    @Test @Board("T10-slot-editor-tablet") fun tablet() = board { CompositionLocalProvider(LocalWidthClass provides WidthClass.Expanded, LocalWindowHeight provides 800.dp) { Editor() } }
    @Test @Board("T10-slot-editor", height = 640, extra = "small", width = 320, font = 1.3f) fun small() = board { Editor() }
    @Test @Board("T10-slot-editor", height = 360, extra = "landscape", width = 800) fun landscape() = board { Editor() }
    @Test @Board("T10a-slot-editor-stat", height = 420) fun stat() { show { Editor(start = SlotStart(stat = Stat.SPE)) }; bringUp("Stat points"); save() }
    @Test @Board("T10b-slot-editor-empty") fun empty() = board { Editor(TeamSlot("garchomp")) }
    @Test @Board("T10c-slot-editor-which-mega") fun whichMega() {
        show { Editor(TeamSlot("charizard", "blaze", null, Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), listOf("heatwave", "airslash", "protect", null))) }
        compose.onNodeWithText("Mega").performClick()
        save()
    }
    @Test @Board("T10d-slot-editor-menu") fun menu() = board { CompositionLocalProvider(LocalDontSuggest provides dont) { Editor(start = SlotStart(menu = true)) } }
    @Test @Board("T10e-slot-editor-replace-move") fun replaceMove() = board { Editor(start = SlotStart(replace = "poisonjab")) }
    @Test @Board("T10f-slot-editor-item-held", height = 1350) fun itemHeld() {
        val slot = f.garchomp.copy(item = "sitrusberry", moves = listOf("earthquake", "aerialace", null, null))
        board { Editor(slots = TeamFixtures.rain.toMutableList().also { it[3] = slot }, start = SlotStart(check = true)) }
    }
    @Test @Board("T11-slot-tips", height = 760) fun tips() { show { Editor(f.poor, start = SlotStart(tips = true)) }; bringUp(SLOT_TIPS); save() }

    // ---- The pop-ups of the fields ----

    private fun moves(filters: Boolean = false, coverage: Boolean = false) {
        show { Editor(f.incineroar, TeamFixtures.rain.toMutableList().also { it[5] = f.incineroar }, 5) }
        compose.onNode(hasText("Fake Out") and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick) // the row; its lock has a description
        compose.waitForIdle()
        if (filters) {
            tap("Filters"); tap("Physical"); tap("STAB")
        }
        if (coverage) tap("types", content = true)
    }
    private fun tap(text: String, content: Boolean = false) {
        val m = (if (content) hasContentDescription(text, substring = true) else hasText(text, substring = true) or hasContentDescription(text)) and hasClickAction()
        compose.onAllNodes(m).onLast().performSemanticsAction(SemanticsActions.OnClick)
        compose.waitForIdle()
    }

    @Test @Board("T13-choose-move-slot") fun chooseMove() { moves(); save() }
    @Test @Board("T13-choose-move-slot-font-1.3") fun chooseMoveLargeText() { moves(); save() }
    @Test @Board("T13a-choose-move-filters") fun moveFilters() { moves(filters = true); save() }
    @Test @Board("T13b-choose-move-coverage") fun moveCoverage() { moves(coverage = true); save() }
    @Test @Board("T14-choose-item-slot") fun chooseItem() = board { Editor(field = SheetField.ITEM, slots = TeamFixtures.rain.toMutableList().also { it[3] = f.garchomp; it[4] = it[4].copy(item = "lifeorb") }) }
    @Test @Board("T15-move-item") fun moveItem() { move(false); save() }
    @Test @Board("T15a-move-item-other") fun moveItemOther() { move(true); save() }
    private fun move(open: Boolean) {
        val slots = TeamFixtures.rain.toMutableList().also { it[3] = f.garchomp; it[4] = TeamSlot("clawitzer", "megalauncher", "lifeorb", Nature.MODEST, Stats(32, 0, 0, 32, 2, 0), listOf("waterpulse", "aurasphere", "darkpulse", "protect")) }
        show { Editor(slots = slots, field = SheetField.ITEM) }
        compose.onNode(hasContentDescription("Life Orb", substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick)
        compose.waitUntil(120_000) { compose.onAllNodesWithText("Move Life Orb?").fetchSemanticsNodes().isNotEmpty() }
        // The advice comes from a worker thread: without this its result sometimes waits for the next frame, which a still test never draws.
        compose.waitUntil(120_000) { Snapshot.sendApplyNotifications(); compose.mainClock.advanceTimeByFrame(); compose.onAllNodes(hasContentDescription(FINDING_REPLACEMENT, substring = true)).fetchSemanticsNodes().isEmpty() }
        if (open) tap("Choose another item")
    }
    @Test @Board("T16-choose-nature-slot") fun chooseNature() = board { Editor(field = SheetField.NATURE) }
    @Test @Board("T17-choose-ability-slot") fun chooseAbility() = board {
        Editor()
        AbilityPickSheet(listOf("sandveil", "roughskin").map(f.data.abilitiesById::getValue), "roughskin", mapOf("roughskin" to 0.96, "sandveil" to 0.04), "roughskin", {}, {}, "Smogon")
    }
    @Test @Board("T18-options-types") fun types() { moves(filters = true); tap("more Types options", content = true); tap("Dark"); save() }
    @Test @Board("T18a-options-items") fun itemCategories() {
        show { Editor(field = SheetField.ITEM) }
        tap("more $ITEM_FILTER_TITLE options", content = true); tap("Berries"); save()
    }
}
