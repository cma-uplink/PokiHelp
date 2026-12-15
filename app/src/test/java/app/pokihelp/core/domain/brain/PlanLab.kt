package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameJson
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.meta.TournamentFile
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.meta
import app.pokihelp.feature.teams.teamRoster
import org.junit.Test
import java.io.File
import kotlin.math.roundToInt

/** Scratch: prints teams to the file named by env PLAN_LAB. */
class PlanLab {
    private val real = brainMetaTeams(GameJson.decodeFromString(TournamentFile.serializer(), File("src/main/assets/meta/tournaments.json").readText()), null).first.filter { usableMetaTeam(it, data) }
    private val cpu = java.lang.management.ManagementFactory.getThreadMXBean()
    private fun ms(f: () -> Unit): Long { val s = cpu.currentThreadCpuTime; f(); return (cpu.currentThreadCpuTime - s) / 1_000_000 }
    private val small = listOf("charizard", "gyarados", "snorlax", "gengar", "dragonite", "tyranitar", "garchomp", "lucario", "whimsicott", "sylveon", "incineroar", "corviknight")
    private val small2 = listOf("torkoal", "venusaur", "hatterene", "farigiraf", "camerupt", "pelipper", "basculegion", "archaludon", "excadrill", "ninetalesalola", "kingambit", "rillaboom")

    @Test fun lab() {
        val out = File(System.getenv("PLAN_LAB") ?: return)
        val sb = StringBuilder()
        val roster = teamRoster(data).sortedBy { it.id }.map { it.id }
        val metaIds = real.flatMap { it.slots }.mapNotNull { it.speciesId }.distinct()
        val large = (metaIds + roster.filterIndexed { i, _ -> i % 3 == 0 }).distinct().filter { it in roster }
        val only = System.getenv("PLAN_ONLY")?.split(",")
        for ((name, ids, m) in listOf(Triple("large", large, real), Triple("small", small, real), Triple("small2", small2, real), Triple("all", roster, real))) {
            if (only != null && name !in only) continue
            val b = DefaultTeamBrain(BrainContext(data, true, ids.map { OwnedEntry(it) }, m))
            val pre = ms { b.membersOf(b.ownedPool.map { it.candidate.slot }) }
            sb.appendLine("######## $name (${ids.size}) pre $pre ms")
            lateinit var ready: Map<TeamPlan, PlanReadiness>
            val rt = ms { ready = b.planReadiness() }
            sb.appendLine("readiness $rt ms"); ready.forEach { (p, r) -> sb.appendLine("   ${p.label}: ${r.text}") }
            for (plan in TeamPlan.entries) {
                val o = BestSixOptions(budgetMs = 600_000, plan = plan, around = if (plan == TeamPlan.AROUND) ids.first { it in listOf("charizard", "torkoal", "tyranitar") } else null)
                lateinit var t: BestTeam
                val first = ms { t = b.bestSix(o) }
                val again = (1..3).minOf { ms { b.bestSix(o) } }
                val r = t.plan
                sb.appendLine("\n=== $name · ${plan.label}: first $first ms, warm $again ms, evaluated ${t.evaluated}, score ${t.score.total.roundToInt()} ${t.score.grade?.label}" + (r?.let { " | fit ${it.fit.roundToInt()} ${it.level.label}: ${it.fitReason}" } ?: ""))
                r?.notice?.let { sb.appendLine("  ! $it") }
                t.slots.forEachIndexed { i, s ->
                    sb.appendLine("  ${s.speciesId}${if (t.members[i].candidate.owned) "" else "*"} [${r?.jobs?.get(i)?.label}] @${s.item} ${s.ability} ${s.nature} ${s.sp.run { "$hp/$atk/$def/$spa/$spd/$spe" }} ${s.moves.joinToString("/")}")
                    if (r != null) { val f = b.judge(plan).facts(b.member(s)!!); sb.appendLine("       set %.2f gain %.2f hurt %.2f prot %.1f powOn %.2f first %d/%d wins %d/%d".format(f.setter, f.gain, f.hurt, f.protects, f.powerOn, f.firstOn, f.firstOff, f.winsOn, f.winsOff)) }
                    if (System.getenv("PLAN_WHY") != null) t.members[i].reasons.forEach { sb.appendLine("       - ${it.text}") }
                }
                if (r != null) {
                    r.steps.forEach { sb.appendLine("  > $it") }
                    r.compare?.lines?.forEach { sb.appendLine("  = ${it.text}") }
                    r.compare?.let { sb.appendLine("  = in ${it.swappedIn} out ${it.swappedOut}") }
                    r.watch.forEach { sb.appendLine("  ~ ${it.text}") }
                }
            }
        }
        out.writeText(sb.toString())
    }
}
