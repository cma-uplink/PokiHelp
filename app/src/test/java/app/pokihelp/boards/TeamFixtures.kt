package app.pokihelp.boards

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.components.EMPTY_SLOT_NAME
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TeamMember
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.FixSearch
import app.pokihelp.core.domain.brain.worstMatchups
import app.pokihelp.feature.teams.ListWarning
import app.pokihelp.feature.teams.TeamEditorUiState
import app.pokihelp.feature.teams.TeamListItem
import app.pokihelp.feature.teams.brainui.GradeView
import app.pokihelp.feature.teams.buildEditorState
import app.pokihelp.feature.teams.page.AnalysisCache
import app.pokihelp.feature.teams.page.AnalysisInput
import app.pokihelp.feature.teams.page.Foes
import app.pokihelp.feature.teams.page.LearnState
import app.pokihelp.feature.teams.page.TeamAnalysis
import app.pokihelp.feature.teams.page.TeamTab
import app.pokihelp.feature.teams.page.analysisPart
import java.io.File

/** The teams the batch 5 boards show, on the app's own game data, worked out by the app's own engines. */
internal object TeamFixtures {
    val data = RealData.data

    private fun slot(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, ability, item, nature, sp, moves.toList())
    val rain = listOf(
        slot("pelipper", "drizzle", "damprock", Nature.CALM, Stats(32, 0, 2, 0, 32, 0), "hurricane", "weatherball", "tailwind", "protect"),
        slot("archaludon", "stamina", "assaultvest", Nature.MODEST, Stats(32, 0, 0, 32, 2, 0), "electroshot", "flashcannon", "dracometeor", "dragonpulse"),
        slot("rillaboom", "grassysurge", "miracleseed", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "grassyglide", "fakeout", "woodhammer", "uturn"),
        slot("garchomp", "roughskin", "lifeorb", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect"),
        slot("basculegion", "swiftswim", "choicescarf", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "wavecrash", "lastrespects", "aquajet", "flipturn"),
        slot("incineroar", "intimidate", "sitrusberry", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), "fakeout", "flareblitz", "partingshot", "closecombat"),
    )
    /** Everybody is legal here: the boards show no roster of one season. */
    private val all = data.species.mapTo(HashSet()) { it.id }
    val team = Team("rain", "Rain Balance", rain)
    fun state(slots: List<TeamSlot> = rain, name: String = "Rain Balance"): TeamEditorUiState = buildEditorState(Team("rain", name, slots), data, roster = data.species)
    val games = LearnState(true, 24, listOf("Sneasler" to 1.6, "Mega Salamence" to 1.4, "Kingambit" to 1.3, "Whimsicott" to 1.2))
    val empty = List(6) { TeamSlot() }
    /** Four chosen, two free: T2f and T3b. */
    val four = listOf(rain[3], slot("tyranitar", "sandstream", "sitrusberry", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "rockslide", "crunch", "lowkick", "protect"), slot("excadrill", "sandrush", "focussash", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "highhorsepower", "ironhead", "rockslide", "protect"), rain[1], TeamSlot(), TeamSlot())

    val usage by lazy { parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()) }
    val foes by lazy { usage.doubles!!.let { f -> Foes.Top(f.pokemon.take(20).map { it.id }, "Smogon", f) } }
    val brain by lazy { BrainFixtures.usageBrain() }

    fun analysis(slots: List<TeamSlot> = rain, vararg tabs: TeamTab = TeamTab.entries.toTypedArray()): TeamAnalysis {
        val input = AnalysisInput(data, all, slots, true, brain, foes)
        val cache = AnalysisCache()
        return tabs.fold(TeamAnalysis(input, pending = emptySet())) { a, t -> a.with(t, analysisPart(t, input, cache) {}) }
    }
    val full by lazy { analysis() }
    /** The first foe the team does not answer that one change answers, found by the app's own search. */
    val fixable by lazy { FixSearch(brain, rain, null).let { search -> worstMatchups(brain, rain).first { search.fix(it) != null } } }

    private fun members(vararg ids: String) = List(6) { i ->
        ids.getOrNull(i)?.let { data.speciesById.getValue(it) }?.let { TeamMember(it.spriteId, it.types.first(), it.name) } ?: TeamMember(null, "normal", EMPTY_SLOT_NAME)
    }
    private fun item(id: String, name: String, grade: String, tone: StatusTone, warning: ListWarning?, folder: String?, vararg six: String) =
        TeamListItem(id, name, members(*six), folder, GradeView(grade, "Grade $grade", "Grade $grade", tone), warning = warning)
    private fun watch(text: String) = ListWarning(text, StatusTone.WARN)
    private fun threats(n: Int) = ListWarning("$n threats", StatusTone.BAD)
    val list = listOf(
        item("rain", "Rain Balance", "A", StatusTone.GOOD, watch("Sneasler"), "December", "pelipper", "archaludon", "rillaboom", "garchomp", "basculegion", "incineroar"),
        item("sun", "Sun Offense", "B", StatusTone.WARN, watch("Rock"), "December", "charizard", "venusaur", "whimsicott", "kingambit", "farigiraf", "sneasler"),
        item("tr", "Trick Room", "B", StatusTone.WARN, watch("Water"), "December", "torkoal", "farigiraf", "conkeldurr", "milotic", "incineroar", "rillaboom"),
        item("cup", "Cup Team", "C", StatusTone.WARN, threats(3), "Testing", "raichu", "sneasler", "kingambit", "milotic", "whimsicott", "garchomp"),
        item("sand", "Sand Rush", "4/6", StatusTone.NEUTRAL, null, "Testing", "garchomp", "tyranitar", "excadrill", "archaludon"),
        item("wind", "Tailwind", "S", StatusTone.GOOD, null, "Old", "talonflame", "dragonite", "incineroar", "gardevoir", "archaludon", "basculegion"),
        item("first", "First Try", "D", StatusTone.BAD, threats(5), "Shared", "blastoise", "charizard", "venusaur", "pikachu", "snorlax", "froslass"),
        item("snow", "Snow Idea", "2/6", StatusTone.NEUTRAL, null, "Tournament", "ninetalesalola", "milotic"),
    ) + (0..10).map { item("x$it", "Older ${it + 1}", "B", StatusTone.WARN, null, listOf("December", "Tournament", "Old", "December", "Tournament", "Old", "Old", null, null, null, null)[it], "pelipper", "archaludon", "rillaboom", "garchomp", "basculegion", "incineroar") }
    /** The first team with the line its menu shows. */
    val listWithLines = list.mapIndexed { i, t -> if (i == 0) t.copy(lines = listOf("Doubles · Reg M-C · edited 2 h ago")) else t }
    /** The folders as the boards count them. */
    val folders = mapOf("December" to 5, "Old" to 4, "Shared" to 1, "Testing" to 2, "Tournament" to 3)
}
