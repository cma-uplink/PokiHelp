package app.pokihelp.screenshots

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.FitPreview
import app.pokihelp.core.domain.brain.MemberChange
import app.pokihelp.core.domain.brain.gradeOf
import app.pokihelp.core.domain.brain.slotChanges
import app.pokihelp.feature.teams.page.FIT_ALL
import app.pokihelp.feature.teams.page.FIT_TEAM
import app.pokihelp.feature.teams.page.FitPreviewSheet
import org.junit.Test

/** The preview before Fit whole team (two Pokémon change, the rest listed once) and before Fit team (one Pokémon). */
class FitPreviewScreenshotTest(look: Look) : ScreenshotTest(look) {
    private val data = BrainFixtures.data
    private val team: List<TeamSlot> = BrainFixtures.sun

    private fun member(i: Int, new: TeamSlot, vararg why: String): MemberChange {
        val changes = slotChanges(data, team[i], new).mapIndexed { k, c -> c.copy(why = why.getOrNull(k)) }
        return MemberChange(i, data.speciesById.getValue(team[i].speciesId!!).name, changes)
    }

    private fun preview(changes: Map<Int, TeamSlot>, whys: Map<Int, List<String>>, before: Double, after: Double): FitPreview {
        val proposed = team.mapIndexed { i, s -> changes[i] ?: s }
        val members = changes.keys.sorted().map { i -> member(i, changes.getValue(i), *whys.getValue(i).toTypedArray()) }
        val unchanged = team.indices.filter { it !in changes && team[it].speciesId != null }.map { data.speciesById.getValue(team[it].speciesId!!).name }
        return FitPreview(team, proposed, members, unchanged, before, after, team.count { it.speciesId != null }, listOf("Adds Fake Out", "Answers Garchomp"),
            gradeOf(before, team.count { it.speciesId != null }, null), gradeOf(after, team.count { it.speciesId != null }, null))
    }

    private val incineroar get() = team[2].copy(
        item = "chopleberry", moves = team[2].moves.toMutableList().also { it[3] = "uturn" },
    )
    private val garchomp get() = team[4].copy(
        item = "yacheberry", nature = if (team[4].nature == Nature.JOLLY) Nature.ADAMANT else Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32).takeIf { it != team[4].sp } ?: Stats(32, 32, 0, 0, 2, 0),
    )

    @Test fun wholeTeam() {
        val p = preview(
            mapOf(2 to incineroar, 4 to garchomp),
            mapOf(
                2 to listOf("Answers Amoonguss", "Hits, then switches out"),
                4 to listOf("Halves damage from one Ice attack", "Attack 182 (was 165): hits harder", "HP 215 (was 185): takes more hits"),
            ),
            70.0, 76.0,
        )
        snapScreen("fit_whole_team_preview") { FitPreviewSheet(p, data, FIT_ALL, null, {}, {}) }
    }

    @Test fun oneSlot() {
        val p = preview(mapOf(4 to garchomp), mapOf(4 to listOf("Halves damage from one Ice attack", "Attack 182 (was 165): hits harder", "HP 215 (was 185): takes more hits")), 70.0, 72.4)
        snapScreen("fit_team_preview") { FitPreviewSheet(p.copy(unchanged = emptyList()), data, FIT_TEAM, null, {}, {}) }
    }
}
