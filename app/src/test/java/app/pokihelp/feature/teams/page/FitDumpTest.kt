package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.usableSlot
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Member
import org.junit.Test
import java.io.File

class FitDumpTest {
    @Test fun dump() {
        val out = File(System.getenv("T1DE_DUMP") ?: return)
        val data = RealData.data
        val file = parseTournamentFile(File("src/main/assets/meta/tournaments.json").readText())
        val brain = DefaultTeamBrain(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first))
        fun m(x: Member) = """{"id":"${x.id}","form":"${x.form.id}","takes":${x.takes.toList()},"roles":[${x.roles.joinToString { "\"${it.name}\"" }}],"spe":${x.speed},"bst":${x.effectiveBst},"cells":${x.cells.toList()},"moves":[${x.moves.joinToString { "\"${it.id}\"" }}],"item":"${x.slot.item}","ability":"${x.ability}","bulk":${x.bulk}}"""
        out.bufferedWriter().use { w ->
            var k = 0
            file.tournaments.forEach { t ->
                t.teams.filter { it.slots.size == 6 && it.slots.all { s -> usableSlot(s, data) } }.take(3).forEach { team ->
                    val gone = k++ % 6
                    val open = team.slots.mapIndexed { i, s -> if (i == gone) TeamSlot() else s }
                    val before = brain.score(open)
                    val g = brain.fillGaps(open, limit = 999)
                    val rows = g.notOwned.map { s ->
                        val after = brain.score(open.mapIndexed { i, o -> if (i == gone) s.candidate.slot else o })
                        val parts = after.parts.joinToString(",") { p -> "\"${p.part}\":${p.points - (before.parts.firstOrNull { it.part == p.part }?.points ?: 0.0)}" }
                        """{"gain":${s.gain},"parts":{$parts},"why":[${s.reasons.joinToString(",") { "\"" + it.text.replace("\"", "'") + "\"" }}],"m":${m(brain.member(s.candidate.slot)!!)}}"""
                    }
                    w.write("""{"gone":"${team.slots[gone].speciesId}","threats":[${brain.threats.joinToString { "\"" + it.form.id + "\"" }}],"team":[${open.mapNotNull(brain::member).joinToString(",") { m(it) }}],"rows":[${rows.joinToString(",")}]}""" + "\n")
                }
            }
        }
    }
}
