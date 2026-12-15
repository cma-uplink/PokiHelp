package app.pokihelp.core.domain.brain

/**
 * One possible lead for a plan, judged on turn 1 against each top threat (and its partner). [setter]: who sets the plan up from
 * this lead, or null. [up]: how often the plan is up, or goes up that turn. [dealt]: the share of a threat's HP the lead takes on
 * turn 1; [lost]: the share of its own HP each lead loses before it acts. All 0..1.
 */
class PlanLead(val members: List<PlanFacts>, val setter: PlanFacts?, val up: Double, val dealt: Double, val lost: Double, val value: Double)

/** Weather that arrives later stays: after the switch-ins come the Mega Evolutions, and in each group the fastest goes first. */
private class Sky(val weather: FieldKind, val mega: Boolean, val speed: Int)

private val LAST_SKY = compareBy<Sky>({ it.mega }, { -it.speed })

/** Compares every lead pair (single leads in Singles) of a plan team: is the plan up, who acts first, what is lost before acting, what is hit. */
class PlanLeads(private val judge: PlanJudge, private val threats: List<Member>, private val doubles: Boolean) {
    private val plan = judge.plan

    /** The weathers [m] brings without a move: its ability on entry, and its Mega's when it evolves. */
    private fun skies(m: Member): List<Sky> = listOfNotNull(
        FIELD_SETTER_ABILITIES[m.slot.ability ?: m.species.abilities.slot0]?.takeIf { it.weather }?.let { Sky(it, false, m.speed) },
        if (m.isMega) FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it.weather }?.let { Sky(it, true, m.speed) } else null,
    )

    /** Whether [m]'s plan setting costs its turn: a move, not an ability. */
    private fun setsByMove(f: PlanFacts) = judge.sets(f.m) && skies(f.m).none { it.weather == plan.weather }

    /** Every lead, best first. A plan that needs a setter only counts leads that have one, when there is one. */
    fun ranked(team: List<PlanFacts>): List<PlanLead> {
        val pairs = combinations(team.indices.toList(), if (doubles) LEAD_DOUBLES else LEAD_SINGLES).map { p -> p.map(team::get) }
        val usable = pairs.filter { p -> !plan.needsSetter || p.any { judge.sets(it.m) } }.ifEmpty { pairs }
        return usable.map { judge(it, team) }.sortedWith(compareBy({ -it.value }, { l -> l.members.joinToString { it.m.id } }))
    }

    private fun judge(lead: List<PlanFacts>, team: List<PlanFacts>): PlanLead {
        val entry = lead.filter { f -> skies(f.m).any { it.weather == plan.weather } }
        // With several setters in front, the one whose weather stays; by move, the best setter spends its turn.
        val holder = entry.maxWithOrNull { a, b -> LAST_SKY.compare(skies(a.m).last(), skies(b.m).last()) }
        val mover = if (holder == null) lead.filter(::setsByMove).maxByOrNull { it.setter } else null
        var up = 0.0; var dealt = 0.0; var lost = 0.0; var next = 0.0
        for (k in threats.indices) {
            val skyUp = holder != null && (lead.flatMap { skies(it.m) } + skies(threats[k])).maxWithOrNull(LAST_SKY)?.weather == plan.weather
            fun lossBefore(f: PlanFacts, first: Boolean, bout: Bout): Double {
                if (first) return 0.0
                val partner = lead.firstOrNull { it !== f }
                // Fake Out stops one of the two foes, redirection takes the hits itself.
                val guard = when { partner == null || partner === mover -> 1.0; Role.REDIRECTION in partner.m.roles -> 0.25; FAKE_OUT in partner.m.moveIds -> 0.5; else -> 1.0 }
                return bout.taken * guard
            }
            var speedUp = false // Tailwind already blows for the partner's turn
            val moverGoes = mover?.let { f ->
                val bout = f.off[k]
                val quick = f.m.ability == "prankster" || plan == TeamPlan.TAILWIND && f.m.ability == "galewings"
                val first = plan != TeamPlan.TRICK_ROOM && (quick || bout.first) // Trick Room always goes last
                val loss = lossBefore(f, first, bout)
                lost += minOf(1.0, loss) / lead.size
                // It has to live through the foes' hits first; in Doubles both may pick it.
                (loss * (if (doubles) 1 + PARTNER_HIT else 1.0) < 1.0).also { speedUp = it && first && plan == TeamPlan.TAILWIND }
            } ?: false
            var hit = 0.0
            for (f in lead) if (f !== mover) {
                val bout = if (skyUp || speedUp) f.on[k] else f.off[k]
                val loss = lossBefore(f, bout.first, bout)
                lost += minOf(1.0, loss) / lead.size
                if (loss < 1.0) hit += minOf(1.0, bout.damage)
            }
            dealt += minOf(1.0, hit)
            up += if (skyUp) 1.0 else if (moverGoes) LATE_UP else 0.0
            val then = if (skyUp || moverGoes) lead.map { it.on[k] } else lead.map { it.off[k] }
            next += then.sumOf { if (it.first || it.taken < 1.0) minOf(1.0, it.damage) else 0.0 } / lead.size
        }
        val n = threats.size.coerceAtLeast(1)
        val reset = if (entry.isNotEmpty() && team.any { f -> f !in lead && skies(f.m).any { !it.mega && it.weather == plan.weather } }) RESET_VALUE else 0.0
        val value = if (threats.isEmpty()) lead.sumOf { it.setter + it.gain + 0.5 * it.protects } * 10
        else (UP_VALUE * up + HIT_VALUE * dealt + NEXT_VALUE * next - LOSS_VALUE * lost) / n + reset
        return PlanLead(lead, holder ?: mover, up / n, dealt / n, lost / n, value)
    }

    private companion object {
        /** A plan set by a move is up from turn 2, so it is worth less than one that is up when the battle starts. */
        const val LATE_UP = 0.8
        const val UP_VALUE = 35.0
        const val HIT_VALUE = 30.0
        const val NEXT_VALUE = 25.0
        const val LOSS_VALUE = 20.0
        /** A second entry setter waiting in the back can bring the weather back. */
        const val RESET_VALUE = 4.0
    }
}
