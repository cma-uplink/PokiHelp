package app.pokihelp.boards

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.feature.collection.USE_MY_BUILD
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.brainui.Load
import app.pokihelp.feature.teams.brainui.SlotTipsState
import app.pokihelp.feature.teams.brainui.SuggestedItemsState
import app.pokihelp.feature.teams.brainui.slotTips
import app.pokihelp.feature.teams.brainui.tipGains
import app.pokihelp.feature.teams.mostUsedFor
import app.pokihelp.feature.teams.page.MostUsed
import app.pokihelp.feature.teams.page.SlotHints
import app.pokihelp.feature.teams.page.SlotSources
import app.pokihelp.feature.teams.page.ThreatPick
import app.pokihelp.feature.teams.page.slotCheck
import app.pokihelp.feature.teams.page.slotSpeed
import app.pokihelp.feature.teams.page.surviveHint
import app.pokihelp.feature.teams.page.speedLine

/** The slots the batch 6 boards show, and what the app's own engines say about them. */
internal object SlotFixtures {
    private val f = TeamFixtures
    val data = f.data
    /** The set of T10: Choice Scarf, two Ground moves, Earthquake locked. */
    val garchomp = TeamSlot("garchomp", "roughskin", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", "dragonclaw", "rockslide", "stompingtantrum"), keep = setOf(0))
    /** An older set, so that every tip has something to say (T11). */
    val older = garchomp.copy(ability = "sandveil", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 0, 0))
    /** A set that fights with the wrong stat, so that several tips raise the score (T11). */
    val poor = garchomp.copy(ability = "sandveil", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0))
    val incineroar = f.rain[5].copy(moves = listOf("fakeout", "flareblitz", null, null))
    fun team(slot: TeamSlot, at: Int = 3): List<TeamSlot> = f.rain.map { if (it.item == slot.item && slot.item != null) it.copy(item = null) else it }.toMutableList().also { it[at] = slot }
    /** The team with its last place free. */
    val five = f.rain.take(5) + TeamSlot()

    fun used(slot: TeamSlot): Pair<MostUsed, String>? = mostUsedFor(slot, f.usage, true, data)

    fun hints(slots: List<TeamSlot>, at: Int): SlotHints {
        val format = f.usage.doubles!!
        val share = slotSpeed(data, slots[at])?.let { MetaSpeed.outspeedShare(it, data, format) }
        val foes = threatSets(format, data, 20).map { ThreatPick(it.label, it.slot) }
        return SlotHints(share?.let { speedLine(it, false) }, share?.outspeeds?.isNotEmpty() == true, surviveHint(data, slots[at], foes, true), "Smogon")
    }

    fun tips(slots: List<TeamSlot>, at: Int): SlotTipsState {
        val b = f.brain
        val advice = b.buildFor(slots, at, slots[at].keep)
        return SlotTipsState(Load.Ready(advice), Load.Ready(b.popularFor(slots, at)), null, null, Load.Ready(tipGains(b, slots, at, slotTips(advice, slots[at], data), data)), b)
    }

    /** The editor's sources without the app behind them: worked out at once, on the bundled numbers. */
    object Sources : SlotSources {
        @Composable override fun LoadSets(slot: TeamSlot, data: GameData) = Unit
        @Composable override fun hints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean) = remember(slots, index) { hints(slots, index) }
        @Composable override fun check(brain: TeamBrain?, slots: List<TeamSlot>, index: Int) = remember(slots, index) { slotCheck(f.brain, slots, index) }
        @Composable override fun tips(data: GameData, state: TeamEditorUiState, index: Int, open: Boolean) = if (open) remember(index) { tips(state.team.slots, index) } else null
        @Composable override fun items(data: GameData, state: TeamEditorUiState, index: Int): SuggestedItemsState? = null
        @Composable override fun builds(slot: TeamSlot, data: GameData, onApply: (TeamSlot) -> Unit, onMessage: (String) -> Unit) =
            listOf(SheetAction("Save as my build", Glyphs.folder.icon) {}, SheetAction(USE_MY_BUILD, IconMeaning.Collection) {})
    }
}
