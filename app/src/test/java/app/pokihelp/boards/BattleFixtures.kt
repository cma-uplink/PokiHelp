package app.pokihelp.boards

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.feature.battle.CompareUiState
import app.pokihelp.feature.battle.MetaCheckUiState
import app.pokihelp.feature.battle.MetaCheckViewModel
import app.pokihelp.feature.battle.PICK_THEIRS
import app.pokihelp.feature.battle.PlannerUiState
import app.pokihelp.feature.battle.compareSide
import app.pokihelp.feature.battle.planNotes
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import java.io.File

/** What the batch 8 boards show, worked out by the app's own engines on its own game data. */
internal object BattleFixtures {
    val data = TeamFixtures.data
    val brain get() = TeamFixtures.brain
    val rain = TeamFixtures.team

    private fun slot(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, ability, item, nature, sp, moves.toList())
    val sunSlots = listOf(
        slot("charizard", "solarpower", "charizarditey", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "heatwave", "weatherball", "solarbeam", "protect"),
        slot("venusaur", "chlorophyll", "focussash", Nature.MODEST, Stats(2, 0, 0, 32, 0, 32), "sludgebomb", "gigadrain", "sleeppowder", "protect"),
        slot("whimsicott", "prankster", "mentalherb", Nature.TIMID, Stats(32, 0, 2, 0, 0, 32), "tailwind", "moonblast", "encore", "sunnyday"),
        slot("kingambit", "defiant", "blackglasses", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "suckerpunch", "kowtowcleave", "ironhead", "protect"),
        slot("farigiraf", "armortail", "sitrusberry", Nature.CALM, Stats(32, 0, 2, 0, 32, 0), "psychic", "helpinghand", "trickroom", "protect"),
        slot("sneasler", "poisontouch", "whiteherb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "closecombat", "direclaw", "fakeout", "protect"),
    )
    val sun = Team("sun", "Sun Offense", sunSlots)
    val teams = listOf(rain, sun)
    val noFoe = PlannerUiState(teams, rain, List(6) { TeamSlot() }, BrainFixtures.meta, true, PICK_THEIRS, null)
    val plan by lazy {
        val bring = brain.bringFour(rain.slots, sunSlots)
        noFoe.copy(opponents = sunSlots, message = null, plan = bring, opponentIndex = sunSlots.indices.toList(), notes = planNotes(data, brain, rain.slots, bring, sunSlots))
    }
    val metaCheck: MetaCheckUiState by lazy {
        val file = parseTournamentFile(File("src/main/assets/meta/tournaments.json").readText())
        val vm = MetaCheckViewModel(MutableStateFlow(teams), MutableStateFlow(brain), "rain", MutableStateFlow(file), work = Dispatchers.Unconfined)
        runBlocking { vm.state.first { it != null }!! }
    }
    val compare by lazy { CompareUiState(teams, "rain", "sun", compareSide(data, brain, rain), compareSide(data, brain, sun), null) }
}
