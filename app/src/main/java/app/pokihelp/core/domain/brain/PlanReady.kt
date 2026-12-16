package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.statsAt50

/**
 * Can the pool play each plan (Best 6 plans spec 3)? Counted from abilities, moves, types and base stats, with no damage runs, so
 * every card fills in at once. A Pokémon counts as a setter or as one that gains, never both.
 */
internal class PlanReady(private val brain: DefaultTeamBrain) {
    private val data = brain.data

    fun all(ownedOnly: Boolean, checkCancel: () -> Unit): Map<TeamPlan, PlanReadiness> {
        val pool = if (ownedOnly) brain.roster.filter { it.id in brain.ownedIds } else brain.roster
        return TeamPlan.entries.associateWith { checkCancel(); of(it, pool) }
    }

    private fun of(plan: TeamPlan, pool: List<Species>): PlanReadiness {
        val judge = brain.judge(plan)
        fun count(n: Int, one: String, many: String) = "$n ${if (n == 1) one else many}"
        fun level(ok: Boolean, text: String) = if (ok) PlanReadiness(ReadyLevel.READY, "Ready: $text") else PlanReadiness(ReadyLevel.THIN, "Thin: $text")
        if (plan == TeamPlan.OVERALL) return level(species(pool) >= 6, "${species(pool)} Pokémon to pick from")
        if (plan == TeamPlan.AROUND) return level(species(pool) >= 6, "${species(pool)} Pokémon can join it")
        val users = pool.filter { judge.gainWays(it).isNotEmpty() && (plan != TeamPlan.TAILWIND || needsTailwind(it)) }
        if (!plan.needsSetter) {
            return if (plan == TeamPlan.ATTACK) level(species(users) >= 4, count(species(users), "fast, hard hitter", "fast, hard hitters"))
            else level(species(users) >= 4, "${count(species(users), "takes", "take")} hits well")
        }
        val setters = pool.filter { sets(judge, it) }
        val legal = if (setters.isNotEmpty()) emptyList() else brain.roster.filter { judge.setterWays(it).isNotEmpty() }
        if (setters.isEmpty() && legal.isEmpty()) return PlanReadiness(ReadyLevel.UNAVAILABLE, "Not possible yet: no Pokémon in ${data.regulation} can set it up")
        if (setters.isEmpty()) {
            val best = legal.sortedWith(compareBy({ -setterValue(judge, it) }, { it.id })).distinctBy { it.num }.take(2)
            return PlanReadiness(ReadyLevel.NO_SETTER, "No setter yet: ${best.joinToString(" or ") { it.name }} would fix it")
        }
        val gain = species(users.filter { u -> setters.none { it.num == u.num } })
        return level(gain >= 3, "${count(species(setters), "setter", "setters")}, $gain that ${if (gain == 1) "gains" else "gain"} from it")
    }

    private fun species(list: List<Species>) = list.distinctBy { it.num }.size

    /** By what it can learn, or because a saved build already runs the move. */
    private fun sets(judge: PlanJudge, s: Species) = judge.setterWays(s).isNotEmpty() || brain.savedBuilds(s.id).any { b -> memberFacts(data, b)?.let(judge::sets) == true }

    /** Half the meta or less without Tailwind, and at least a quarter more of it with Tailwind, at 32 Speed SP. */
    private fun needsTailwind(s: Species): Boolean {
        val foes = brain.metaMembers.map { it.speed }
        if (foes.isEmpty()) return true
        val mine = statsAt50(s.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.HARDY, data.rules.maxSpPerStat).spe
        return (foes.count { mine * 2 > it } - foes.count { mine > it }) * 4 >= foes.size
    }

    /** The engine's own value for the setter: how well it sets the plan up, then its own strength. */
    private fun setterValue(judge: PlanJudge, s: Species): Double = judge.setterWays(s).maxOf { way ->
        val slot = BestSix(brain).planBuild(s, judge, emptyList(), way, null)
        brain.member(slot)?.let { judge.facts(it).setter + 0.5 * brain.soloValue(it) } ?: 0.0
    }
}
