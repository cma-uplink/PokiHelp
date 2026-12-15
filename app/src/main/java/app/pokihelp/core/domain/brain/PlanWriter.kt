package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.doublesSpeedIn
import kotlin.math.roundToInt

/**
 * Says why these six suit their plan (Best 6 plans spec 5). Every number is read from [PlanFacts] or the team scores; nothing is
 * claimed that was not worked out. [filled]: the not-owned setter that had to be added. [around]: the chosen Pokémon's id.
 */
internal class PlanWriter(
    private val brain: DefaultTeamBrain, private val plan: TeamPlan, private val members: List<Member>, private val score: TeamScore,
    private val overall: BestTeam?, private val filled: Member?, around: String?,
) {
    private val data = brain.data
    private val judge = brain.judge(plan)
    private val facts = members.map(judge::facts)
    private val star = members.firstOrNull { it.id == around }
    private val threats = brain.threats
    private val top = judge.threatCount
    private val foes = judge.foeCount
    private val setters = facts.filter { it.setter > 0 }.sortedByDescending { it.setter }
    /** The best setter; any other one is the backup. */
    private val setter = setters.firstOrNull()
    private val protectors = facts.filter { it !== setter && it.protects > 0 }
        .sortedBy { if (FAKE_OUT in it.m.moveIds) 0 else 1 }
    private val protector = protectors.firstOrNull()
    /** Only those that really move sooner, hit harder or get a move working. */
    private val gainers = facts.filter { it.gainsBy != null }.sortedByDescending { it.gain }
    /** The plan's name in a sentence: "sun", "Trick Room". */
    private val name = plan.weather?.label ?: plan.label

    fun report(): PlanReport {
        val fit = judge.fit(members, star?.id)
        return PlanReport(plan, fit, fitReason(), notice(), jobs(), overall?.let { compare(fit, it) }, watch().take(3), setter?.m?.name, payoff(), judge.checklist(members))
    }

    private fun n(count: Int, one: String, many: String) = "$count ${if (count == 1) one else many}"
    private fun names(ms: List<Member>) = when (ms.size) {
        0 -> ""
        1 -> ms[0].name
        else -> ms.dropLast(1).joinToString(", ") { it.name } + " and " + ms.last().name
    }
    private fun move(m: Member, ids: Collection<String>) = m.moves.firstOrNull { it.id in ids }?.name
    private fun abilityName(m: Member) = data.abilitiesById[m.ability]?.name ?: m.ability.orEmpty()

    private fun notice(): String? = when {
        filled != null -> "You have no $name setter. ${filled.name} is added so the plan works."
        plan.needsSetter && setter == null -> "No Pokémon here can set ${name}, so this team plays without it."
        else -> null
    }

    private fun fitReason(): String = when (plan) {
        TeamPlan.OVERALL -> "Has an answer to ${threats.indices.count { k -> facts.any { it.off[k].value > 0 } }} of $top top threats"
        TeamPlan.ATTACK -> "Knocks out ${judge.knockedFirst(facts)} of $top top threats in one hit before they move"
        TeamPlan.BULKY -> "Each one survives two hits from ${(facts.sumOf { it.survives(2) } / facts.size.toDouble()).roundToInt()} of $top top threats on average"
        TeamPlan.AROUND -> star?.let { s ->
            val bad = badFor(s)
            if (bad.isEmpty()) "${s.name} loses to none of the $top top threats" else "Partners beat ${bad.count { k -> facts.any { it.m !== s && it.off[k].value >= 1.0 } }} of the ${bad.size} top threats ${s.name} doesn't"
        }.orEmpty()
        else -> "${setters.size} Pokémon ${if (setters.size == 1) "sets" else "set"} $name up, and ${gainers.size} ${if (gainers.size == 1) "gains" else "gain"} from it"
    }

    private fun payoff(): String? {
        if (!plan.needsSetter || setter == null || top == 0) return null
        val up = facts.sumOf { it.winsOn }; val down = facts.sumOf { it.winsOff }
        return "With $name up they win $up of ${top * facts.size} one-on-one matchups with the top threats, against $down without it."
    }

    private fun badFor(s: Member) = judge.facts(s).off.let { b -> b.indices.filter { b[it].value < 1.0 } }

    // Each Pokémon's job

    private fun jobs(): List<PlanJob> = facts.mapIndexed { i, f ->
        when {
            f.m === star -> PlanJob.CHOSEN
            f === setter -> PlanJob.SETTER
            f.setter > 0 -> PlanJob.BACKUP_SETTER
            plan.needsSetter && f === protector -> PlanJob.PROTECTOR
            speedMove(f.m) != null && f.powerOn < hit -> PlanJob.SPEED
            f.gain >= GAINS && f.attacker -> PlanJob.ATTACKER
            plan.needsSetter && f.protects > 0 -> PlanJob.PROTECTOR
            plan == TeamPlan.BULKY && judge.softens(f.m) -> PlanJob.SUPPORT
            !plan.needsSetter && plan == TeamPlan.ATTACK && f.attacker -> PlanJob.ATTACKER
            covers(i) -> PlanJob.COVER
            plan.needsSetter && f.winsOff >= f.winsOn && f.winsOff > 0 -> PlanJob.INDEPENDENT
            f.attacker -> PlanJob.ATTACKER
            else -> PlanJob.SUPPORT
        }
    }

    /** What an average attacker here does to a top threat: a Speed move on a weaker hitter is its main reason to be here. */
    private val hit = facts.filter { it.attacker }.map { it.powerOn }.ifEmpty { listOf(0.0) }.average()

    /** Taking it out leaves the team weaker to a type. */
    private fun covers(i: Int): Boolean {
        val rest = members.filterIndexed { j, _ -> j != i }
        return brain.scorer.typePenalty(rest) > brain.scorer.typePenalty(members)
    }

    // Compared with the best overall six

    private fun compare(fit: Double, overall: BestTeam): PlanCompare {
        val os = overall.slots.mapNotNull(brain::member)
        val of = os.map(judge::facts)
        val lines = buildList {
            val other = judge.fit(os, star?.id)
            if (plan != TeamPlan.AROUND) add(Reason("cmp:fit", "${plan.label} fit ${fit.roundToInt()} of 100, against ${other.roundToInt()} for your best overall six.", fit - other, if (fit >= other) Tone.GOOD else Tone.WARN))
            val up = facts.sumOf { it.winsOn }; val down = of.sumOf { it.winsOff }
            if (plan.needsSetter && top > 0) add(Reason("cmp:threats", "With $name up its members win $up of ${top * facts.size} matchups with the top threats; your best overall six win $down.", (up - down).toDouble(), if (up >= down) Tone.GOOD else Tone.WARN))
            val grades = "${overall.score.grade?.label} (${overall.score.total.roundToInt()}) against ${score.grade?.label} (${score.total.roundToInt()})"
            val lost = Part.entries.mapNotNull { p ->
                val a = overall.score.parts.firstOrNull { it.part == p } ?: return@mapNotNull null
                val b = score.parts.firstOrNull { it.part == p } ?: return@mapNotNull null
                (p to a.points - b.points).takeIf { it.second >= 1.0 }
            }.sortedByDescending { it.second }.take(2).joinToString(" and ") { it.first.label }
            add(
                if (overall.score.total > score.total + 0.5) Reason("cmp:grade", "Your best overall six grades higher: $grades." + if (lost.isEmpty()) "" else " This plan gives up $lost.", score.total - overall.score.total, Tone.WARN)
                else if (score.total > overall.score.total + 0.5) Reason("cmp:grade", "It even scores higher than your best overall six: ${score.total.roundToInt()} against ${overall.score.total.roundToInt()} of 100.", score.total - overall.score.total, Tone.GOOD)
                else Reason("cmp:grade", "It scores about the same as your best overall six: ${score.total.roundToInt()} against ${overall.score.total.roundToInt()} of 100.", 0.0, Tone.GOOD),
            )
        }
        val mine = members.map { it.id }; val theirs = os.map { it.id }
        return PlanCompare(lines.take(3), mine - theirs.toSet(), theirs - mine.toSet())
    }

    // Watch out for

    private fun watch(): List<Reason> = buildList {
        fun warn(key: String, text: String) = add(Reason("watch:$key", text, 0.0, Tone.WARN))
        val s = setter
        if (plan.weather != null) {
            val rivals = brain.metaMembers.filter { m -> FIELD_SETTER_ABILITIES[m.ability]?.let { it.weather && it != plan.weather } == true }
            if (rivals.isNotEmpty()) warn("weather", "${names(rivals.take(3))} in the meta set${if (rivals.size == 1) "s" else ""} another weather and end${if (rivals.size == 1) "s" else ""} your $name.")
        }
        if (s != null && FIELD_SETTER_ABILITIES[s.m.ability] != plan.weather || s != null && plan.weather == null) {
            val taunts = brain.metaMembers.filter { m -> "taunt" in m.moveIds }
            if (taunts.isNotEmpty() && s.m.ability !in TAUNT_PROOF) warn("taunt", "${names(taunts.take(3))} can Taunt ${s.m.name} and stop $name.")
        }
        if (plan == TeamPlan.TRICK_ROOM) {
            val late = facts.filter { it.attacker && it.hurt >= 0.4 }.map { it.m }
            if (late.isNotEmpty()) warn("late", "${names(late)} ${if (late.size == 1) "moves" else "move"} late in Trick Room.")
        }
        if (s != null && plan.weather == null && top > 0 && s.survives(1) * 2 < top) warn("setterfrail", "${s.m.name} falls in one hit to ${top - s.survives(1)} of $top top threats, so $name may not go up.")
        if (plan.needsSetter && setters.size == 1) warn("one", "Only ${setters[0].m.name} sets $name. If it faints, the plan ends.")
        val cells = threats.indices.filter { k -> facts.all { (if (plan.needsSetter) it.on else it.off)[k].value <= 0.0 } }
        if (cells.isNotEmpty()) warn("threat", "Nobody beats ${names(cells.take(3).map { threats[it] })} one on one${if (plan.needsSetter) ", even with $name up" else ""}.")
        if (plan == TeamPlan.ATTACK) facts.minBy { it.survives(1) }.let { f -> if (f.survives(1) * 2 < top) warn("frail", "${f.m.name} falls in one hit to ${top - f.survives(1)} of $top top threats.") }
        if (plan == TeamPlan.BULKY && facts.none { f -> f.m.moveIds.any { it in HEAL_MOVES } }) warn("heal", "Nobody here can heal itself, so damage adds up.")
        ALL_TYPES.indices.map { t -> t to members.count { it.takes[t] > 1.0 } }.filter { it.second >= 3 }.maxByOrNull { it.second }
            ?.let { (t, weak) -> warn("type", "$weak of ${members.size} are weak to ${ALL_TYPES[t]}.") }
    }

    companion object {
        /** From here on a member is said to gain from the plan. */
        const val GAINS = 0.25

        /** The reason that stands behind a job label. */
        val JOB_REASON = mapOf(
            PlanJob.SETTER to "plan:set", PlanJob.BACKUP_SETTER to "plan:set", PlanJob.PROTECTOR to "plan:protect", PlanJob.SPEED to "plan:speedteam",
            PlanJob.COVER to "plan:cover", PlanJob.INDEPENDENT to "plan:wins",
        )

        /** The plan's own numbers first, then what the member adds to the team; at most three per member. */
        fun pickReasons(brain: DefaultTeamBrain, report: PlanReport, members: List<Member>, picks: List<MemberPick>): List<MemberPick> {
            val judge = brain.judge(report.plan)
            return picks.mapIndexed { i, p ->
                val cover = coverReason(members, i)
                val job = report.jobs[i]
                // The reason behind the job label always comes first.
                val own = (listOfNotNull(cover.takeIf { job == PlanJob.COVER }, changeNote(brain, p.candidate)) + planReasons(brain, judge, report, judge.facts(members[i]), job))
                    .sortedBy { if (it.key == JOB_REASON[job]) 0 else 1 }
                // What it costs the team is said once, under "Watch out for".
                val rest = p.reasons.filter { r -> r.key != "solo:bst" && !r.key.startsWith("weak:") && (r.tone == Tone.GOOD || r.tone == Tone.INFO) }
                p.copy(reasons = (own + listOfNotNull(cover) + rest).distinctBy { it.text }.take(3).ifEmpty { p.reasons })
            }
        }

        /** The type most teammates are weak to that this member takes well. */
        private fun coverReason(members: List<Member>, i: Int): Reason? {
            val others = members.filterIndexed { j, _ -> j != i }
            val (t, weak) = ALL_TYPES.indices.filter { members[i].takes[it] < 1.0 }.map { t -> t to others.filter { it.takes[t] > 1.0 } }.maxByOrNull { it.second.size } ?: return null
            if (weak.isEmpty()) return null
            val who = if (weak.size <= 2) weak.joinToString(" and ") { it.name } else "${weak.size} teammates"
            return Reason("plan:cover", "${if (members[i].takes[t] == 0.0) "Immune to" else "Resists"} ${ALL_TYPES[t]}, which $who ${if (weak.size == 1) "is" else "are"} weak to", 0.0, Tone.GOOD)
        }

        /** A move that speeds the team up or slows both foes down. */
        private fun speedMove(m: Member): Move? = m.moves.firstOrNull { it.id == "tailwind" } ?: m.moves.firstOrNull { it.id == "icywind" || it.id == "electroweb" }

        private fun planReasons(brain: DefaultTeamBrain, judge: PlanJudge, report: PlanReport, f: PlanFacts, job: PlanJob): List<Reason> = buildList {
            val plan = report.plan
            val name = plan.weather?.label ?: plan.label
            val top = judge.threatCount
            val foes = judge.foeCount
            fun good(key: String, text: String) = add(Reason("plan:$key", text, 0.0, Tone.GOOD))
            fun ability() = brain.data.abilitiesById[f.m.ability]?.name ?: f.m.ability
            if (f.setter > 0) {
                if (plan.weather != null && FIELD_SETTER_ABILITIES[f.m.ability] == plan.weather) good("set", "${ability()} sets $name without using a turn")
                else if (top > 0) good("set", "Survives one hit from ${f.survives(1)} of $top top threats while it sets $name")
            }
            // The trade-off of a setter too slow to attack first, said where it is picked.
            if (f.setter > 0 && plan != TeamPlan.TRICK_ROOM && foes > 0 && f.firstOn * 5 <= foes) {
                add(Reason("plan:late", if (f.firstOn == 0) "Moves last without Trick Room, so it is here to set $name, not to sweep" else "Moves before only ${f.firstOn} of $foes meta Pokémon, so it is here to set $name, not to sweep", 0.0, Tone.INFO))
            }
            if (job == PlanJob.PROTECTOR) good("protect", (if (FAKE_OUT in f.m.moveIds) "Fake Out keeps one foe off" else "${f.m.moves.first { it.id in REDIRECT_MOVES }.name} pulls attacks away from") + " ${report.setterName ?: "the setter"} for a turn")
            if (job == PlanJob.SPEED) speedMove(f.m)?.let { good("speedteam", if (it.id == "tailwind") "Tailwind doubles the whole team's Speed for 4 turns" else "${it.name} slows both foes") }
            if (job == PlanJob.SUPPORT && judge.softens(f.m)) good("soften", (if (f.m.ability == INTIMIDATE) "Intimidate lowers both foes' Attack" else "${f.m.moves.first { it.id in SOFTEN_MOVES || it.id in SCREEN_MOVES || it.id in REDIRECT_MOVES }.name} makes their hits easier to take"))
            if (f.gainsBy != null && plan.weather == null) good("first", "In $name it moves before ${f.firstOn} of $foes meta Pokémon (${f.firstOff} without)")
            if (plan.weather != null) {
                if (doublesSpeedIn(f.m.ability, plan.weather.asWeather()!!)) good("speed", "${ability()} doubles its Speed in $name: moves before ${f.firstOn} of $foes meta Pokémon (${f.firstOff} without)")
                if (f.powerOff > 0 && f.powerOn / f.powerOff >= REAL_GAIN) good("power", "Its best hits do ${((f.powerOn / f.powerOff - 1) * 100).roundToInt()}% more in $name")
                if (f.gainsBy == Gain.MOVE) judge.weatherMove(f.m)?.let { mv ->
                    good("move", if (mv.id == "auroraveil") "${mv.name} halves hits for 5 turns, and only works in $name" else if (WEATHER_CHARGE_MOVES[mv.id] != null) "${mv.name} needs no charge turn in $name" else "${mv.name} never misses in $name")
                }
            }
            if (plan.needsSetter && f.winsOn > f.winsOff) good("wins", "Beats ${f.winsOn} of $top top threats in $name, ${f.winsOff} without")
            else if (f.winsOff > 0 && plan != TeamPlan.BULKY) good("wins", "Beats ${f.winsOff} of $top top threats one on one" + if (job == PlanJob.INDEPENDENT) ", with or without $name" else "")
            if (plan == TeamPlan.ATTACK) { val ko = f.off.count { it.first && it.mineUses == 1 }; if (ko > 0) good("ko", "Knocks out $ko of $top top threats in one hit before they move") }
            if (plan == TeamPlan.BULKY && top > 0) good("stand", "Survives two hits from ${f.survives(2)} of $top top threats")
        }

        /** What to change on the user's closest saved build; null when the pick is a saved build or they have none. */
        private fun changeNote(brain: DefaultTeamBrain, c: Candidate): Reason? {
            if (!c.owned || c.source != BuildSource.PROPOSED) return null
            val data = brain.data
            val mine = brain.savedBuilds(c.speciesId).maxByOrNull { b -> b.moves.count { it != null && it in c.slot.moves } } ?: return null
            return Reason("plan:change", "Change your saved build: " + changes(mine, c.slot, data.movesById::get, data.abilitiesById::get), 0.0, Tone.INFO)
        }

        private fun changes(from: TeamSlot, to: TeamSlot, move: (String) -> Move?, ability: (String) -> app.pokihelp.core.data.Ability?): String = buildList {
            val added = to.moves.filterNotNull().filter { it !in from.moves }.mapNotNull { move(it)?.name }
            if (added.isNotEmpty()) add("add ${added.joinToString(", ")}")
            if (from.nature != to.nature) add("${to.nature.displayName} nature")
            if (from.ability != to.ability) to.ability?.let { add("${ability(it)?.name ?: it} ability") }
            if (from.sp != to.sp) add("new Stat Points")
            if (isEmpty()) add("a different item")
        }.joinToString(", ")
    }
}
