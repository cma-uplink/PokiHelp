package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.GuidedLane
import app.pokihelp.core.domain.brain.GuidedPick
import app.pokihelp.core.domain.brain.LOCK_MOVES
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SCREEN_MOVES
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.anchorTarget
import app.pokihelp.core.domain.brain.attackMix
import app.pokihelp.core.domain.brain.attackType
import app.pokihelp.core.domain.brain.beatenBy
import app.pokihelp.core.domain.brain.beats
import app.pokihelp.core.domain.brain.cellsIn
import app.pokihelp.core.domain.brain.liveMove
import app.pokihelp.core.domain.brain.teamSetsSpeedWeather
import app.pokihelp.core.domain.brain.typedMoveName
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.inWords
import kotlin.math.abs
import kotlin.math.roundToInt

/*
 * Building around a Pokémon, one step at a time (one builder design, "Building around a Pokémon"). Each step reads the team as it is now, so
 * every choice changes what the next step says. The engine behind it is [GuidedBuild]; the numbers are its calcs against live sets, the words
 * are plain ones. Nothing here changes a locked thing ([restoreLocked]).
 */

/** Which form the numbers are for; only said for a Mega. */
const val NUMBERS_AFTER_MEGA = "Numbers after Mega Evolving"

/** Foes named in one line; the rest are counted. */
private const val NAMED = 3
/** Alternatives beside the best setter or helper. */
private const val SUPPORT_PICKS = 6
/** Tailwind is worth a place and a turn from this many more top Pokémon moved before. */
private const val TAILWIND_WORTH = 3

/** One step around [BuilderRequest.main]. [choose]: the three-part choice for a place, given the request with the problem to solve. */
fun builderStep(
    brain: DefaultTeamBrain, r: BuilderRequest, step: BuildStep, choose: (BuilderRequest, Int?, () -> Unit) -> BuilderChoice, cancel: () -> Unit = {},
): StepView {
    val slots = withMain(brain, r)
    val at = centrePlace(brain, slots, r.main) ?: return StepView(step, slots)
    val main = brain.member(slots[at]) ?: return StepView(step, slots)
    val view = Steps(brain, r.copy(slots = slots), main, choose, cancel).view(step)
    return if (main.isMega) view.copy(formNote = NUMBERS_AFTER_MEGA) else view
}

/** The place of the Pokémon the team is built around: [main]'s, else the Mega's, else the first filled one. */
internal fun centrePlace(brain: DefaultTeamBrain, slots: List<TeamSlot>, main: String?): Int? {
    val id = main?.let { anchorTarget(brain.data, it)?.speciesId }
    val at = if (id == null) -1 else slots.indexOfFirst { it.speciesId == id }
    if (at >= 0) return at
    val mega = slots.indexOfFirst { battleSpecies(brain.data, it)?.isMega == true }
    return if (mega >= 0) mega else slots.indexOfFirst { it.speciesId != null }.takeIf { it >= 0 }
}

/** The request's six places with the main Pokémon on them, its empty parts filled with what players run. */
internal fun withMain(brain: DefaultTeamBrain, r: BuilderRequest): List<TeamSlot> {
    val six = (r.slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE).toMutableList()
    val target = r.main?.let { anchorTarget(brain.data, it) }
    if (target != null && six.none { it.speciesId == target.speciesId }) {
        val free = six.indexOfFirst { it.speciesId == null }
        if (free >= 0) six[free] = TeamSlot(target.speciesId, item = target.megaStone)
    }
    val at = centrePlace(brain, six, r.main) ?: return six
    val s = six[at]
    // Most players bring Charizard as its Mega, so picking Charizard means that one. A set the player began, or another Mega on the team, decides for itself.
    val bare = r.main != null && s.item == null && !s.locks.item && s.moves.all { it == null } && six.withIndex().none { (i, o) -> i != at && battleSpecies(brain.data, o)?.isMega == true }
    if (bare) brain.usualMega(s.speciesId!!)?.let { six[at] = s.copy(item = it) }
    six[at] = filledSet(brain, six, at)
    return six
}

/** Everything one step needs of the team: the main Pokémon as it battles, its partners and the engine over them. */
private class Steps(
    val b: DefaultTeamBrain, val r: BuilderRequest, val main: Member, val choose: (BuilderRequest, Int?, () -> Unit) -> BuilderChoice, val cancel: () -> Unit,
) {
    val g = GuidedBuild(b)
    val slots = r.slots
    val others = b.membersOf(slots.filter { it.speciesId != null && it.speciesId != main.slot.speciesId })
    val top = "the top ${b.threats.size}"
    val full = slots.all { it.speciesId != null }
    val stoppers by lazy { stoppersOf(g, main) }

    fun view(step: BuildStep): StepView {
        cancel()
        return when (step) {
            BuildStep.SET -> StepView(step, slots, setLines())
            BuildStep.SPEED -> StepView(step, slots, speeds = speeds())
            BuildStep.STOPS -> StepView(step, slots, stopLines(), stoppers = stoppers)
            BuildStep.HELP -> help()
            BuildStep.SUPPORT -> support()
            BuildStep.GAPS -> StepView(step, slots, gapLines(), choices = if (full) emptyList() else listOf(choose(r.copy(problem = null), null, cancel)))
            BuildStep.FINISH -> finishSets(b, slots, cancel).let { done -> StepView(step, done, pointsLines(b, done)) }
        }
    }

    // ---------------------------------------------------------------- 1: its set and its job

    private fun setLines(): List<Reason> = buildList {
        add(Reason("set:job", jobWords(main)))
        val cover = g.cover(main)
        fun named(key: String, hits: List<app.pokihelp.core.domain.brain.AnchorHit>, how: String) {
            if (hits.isEmpty()) return
            val shown = nameList(hits.map { "${it.foe.name} (${it.move.name})" })
            add(Reason(key, "Knocks out ${hits.size} of $top in $how: $shown", tone = Tone.GOOD))
        }
        named("set:one", cover.ohko, "one hit")
        named("set:two", cover.twoHko, "two hits")
        val walls = cover.walls
        add(
            if (walls.isEmpty()) Reason("set:walls", "Nothing in $top walls it", tone = Tone.GOOD)
            else Reason("set:walls", "Hardly hurts ${nameList(walls.map { h -> "${h.foe.name} (${if (h.percent <= 0.0) "immune" else "${h.percent.roundToInt()}% at best"})" })}", tone = Tone.WARN),
        )
        val changed = main.damaging.filter { typedMoveName(main.ability, it) != it.name }
        if (changed.isNotEmpty()) add(
            Reason("set:type", "${inWords(changed.map { it.name })} ${if (changed.size == 1) "becomes" else "become"} ${AbilityEffects.typeAfterAbility(main.ability, changed[0])} through ${main.ability?.let { b.data.abilitiesById[it]?.name }}", tone = Tone.GOOD),
        )
        main.moves.firstOrNull { it.id in LOCK_MOVES }?.let {
            add(Reason("set:lock", "${it.name} goes on for two or three turns, hits a foe you can't choose and leaves ${main.name} confused", tone = Tone.WARN))
        }
    }

    private fun jobWords(m: Member): String {
        val how = if (m.support) "Supporter" else if (m.physical) "Physical attacker" else "Special attacker"
        return "$how, base ${m.form.baseStats.spe} Speed: " + when {
            Role.TRICK_ROOM in m.roles -> "sets Trick Room itself"
            Role.TAILWIND in m.roles -> "sets Tailwind itself"
            m.planSpeed <= SLOW_BASE_SPEED -> "slow, so it moves first under Trick Room"
            m.planSpeed >= TRICK_ROOM_TOO_FAST -> "fast, and it wants to hit first"
            else -> "in the middle, so it can use Tailwind or Trick Room"
        }
    }

    // ---------------------------------------------------------------- 2: its speed plan

    private fun speeds(): List<SpeedChoice> {
        val th = b.threats
        val mine = main.speed * if (teamSetsSpeedWeather(main, others)) 2 else 1
        val before = th.filter { mine > it.speed }
        val wind = th.filter { mine * 2 > it.speed }
        val room = th.filter { mine < it.speed }
        val gained = wind - before.toSet()
        val lost = before - room.toSet()
        val stillAhead = th - wind.toSet()
        val twSetters = th.filter { Role.TAILWIND in it.roles && liveMove(b, it, "tailwind") }
        val trSetters = th.filter { Role.TRICK_ROOM in it.roles && liveMove(b, it, "trickroom") }
        val quick = main.damaging.firstOrNull { effectivePriority(it, main.ability, 100.0, Terrain.NONE) > 0 && it.id != "fakeout" }
        fun moves(l: List<Member>) = nameList(l.map { it.name })
        val n = th.size
        val tailwind = SpeedChoice(
            BuilderStyle.TAILWIND, SpeedPlan.TAILWIND,
            listOfNotNull(
                if (gained.isEmpty()) "It already moves before all it could pass" else "Also moves before ${moves(gained)}",
                "Doubles your whole side's Speed",
            ),
            listOfNotNull(
                "Lasts four turns, and a partner spends a turn on it",
                stillAhead.takeIf { it.isNotEmpty() }?.let { "Still slower than ${moves(it)}" },
                trSetters.takeIf { it.isNotEmpty() }?.let { "${moves(it)} can turn it around with Trick Room" },
            ),
            false, before.size, wind.size, n,
        )
        val trickRoom = SpeedChoice(
            BuilderStyle.TRICK_ROOM, SpeedPlan.TRICK_ROOM,
            listOfNotNull(
                if (room.isEmpty()) null else "The faster ones go last: it moves before ${moves(room)}",
                twSetters.takeIf { it.isNotEmpty() }?.let { "Turns a foe's Tailwind against it: ${moves(it)}" } ?: "Turns a foe's Tailwind against it",
            ),
            listOfNotNull(
                lost.takeIf { it.isNotEmpty() }?.let { "Moves after ${moves(it)}, which it outspeeds now: don't set it against them" },
                "Lasts five turns with the one that sets it, and that one goes last",
            ),
            false, before.size, room.size, n,
        )
        val either = (wind + room).distinct()
        val both = SpeedChoice(
            BuilderStyle.BOTH, SpeedPlan.DUAL,
            listOf("Choose in each battle which one the foe likes less", "A foe that stops one plan still faces the other"),
            listOf("Two places go to the ones that set them", "Fast and slow Pokémon don't help each other: bring four that fit one plan"),
            false, before.size, either.size, n,
        )
        val none = SpeedChoice(
            BuilderStyle.BALANCE, SpeedPlan.NONE,
            listOfNotNull(
                "No turn and no place spent on Speed",
                quick?.let { "${it.name} moves first anyway" },
                if (before.size * 2 >= n) "It moves before most of them by itself" else null,
            ),
            listOf(if (before.size == n) "Nothing helps you once a foe sets Tailwind" else "Moves after ${moves(th.filter { mine <= it.speed })}"),
            false, before.size, before.size, n,
        )
        val advice = advised(before.size, wind.size, room.size)
        return listOf(tailwind, trickRoom, both, none).map { it.copy(advised = it.plan == advice) }
    }

    /** A setter already chosen decides; else what the main Pokémon's own Speed gains most from. */
    private fun advised(before: Int, wind: Int, room: Int): SpeedPlan {
        val all = others + main
        val tr = all.any { Role.TRICK_ROOM in it.roles }
        val tw = all.any { Role.TAILWIND in it.roles }
        return when {
            tr && tw -> SpeedPlan.DUAL
            tr -> SpeedPlan.TRICK_ROOM
            tw -> SpeedPlan.TAILWIND
            main.planSpeed <= SLOW_BASE_SPEED -> SpeedPlan.TRICK_ROOM
            main.planSpeed < TRICK_ROOM_TOO_FAST && room > wind -> SpeedPlan.TRICK_ROOM
            wind - before >= TAILWIND_WORTH -> SpeedPlan.TAILWIND
            else -> SpeedPlan.NONE
        }
    }

    /** The plan the player chose, else the advice. */
    private fun plan(): SpeedPlan = when (r.style) {
        BuilderStyle.TRICK_ROOM -> SpeedPlan.TRICK_ROOM
        BuilderStyle.TAILWIND -> SpeedPlan.TAILWIND
        BuilderStyle.BOTH -> SpeedPlan.DUAL
        BuilderStyle.BALANCE, BuilderStyle.HYPER_OFFENSE, BuilderStyle.PERISH_SONG -> SpeedPlan.NONE
        BuilderStyle.ANY, BuilderStyle.WEATHER -> speeds().single { it.advised }.plan
    }

    // ---------------------------------------------------------------- 3: what stops it

    private fun stopLines(): List<Reason> = buildList {
        if (stoppers.isEmpty()) add(Reason("stop:none", "No Pokémon in $top brings a move it is weak to", tone = Tone.GOOD))
        val under = if (plan() == SpeedPlan.TRICK_ROOM) SpeedPlan.TRICK_ROOM else SpeedPlan.NONE
        val beaten = beatenBy(g, main, under, b.threats.size).map { it.foe.name }
        if (beaten.isNotEmpty()) add(Reason("stop:beaten", "One against one${if (under == SpeedPlan.TRICK_ROOM) " under Trick Room" else ""} it loses to ${nameList(beaten)}", tone = Tone.WARN))
        if (main.physical && !main.support) {
            val drop = main.attackerIntimidatedLower()
            val cats = b.threats.filter { Role.INTIMIDATE in it.roles }.map { it.name }
            if (drop && cats.isNotEmpty()) add(Reason("stop:intimidate", "Intimidate from ${nameList(cats)} weakens its hits", tone = Tone.WARN))
        }
        val quick = main.damaging.firstOrNull { effectivePriority(it, main.ability, 100.0, Terrain.NONE) > 0 }
        val guards = b.threats.filter { it.ability in PRIORITY_BLOCKERS || it.ability == "psychicsurge" }.map { m -> "${m.name} (${m.ability?.let { b.data.abilitiesById[it]?.name } ?: ""})" }
        if (quick != null && guards.isNotEmpty()) add(Reason("stop:priority", "${quick.name} fails beside ${nameList(guards)}", tone = Tone.WARN))
    }

    private fun Member.attackerIntimidatedLower(): Boolean = (attackerIntimidated.boosts[Stat.ATK] ?: 0) < 0

    // ---------------------------------------------------------------- 4: who helps

    /** The weak types no partner takes or blocks yet, worst first. */
    private fun open(): List<Stopper> {
        if (others.isEmpty()) return stoppers
        val holes = g.needs(slots).switchHoles.filter { it.threatened.slot == main.slot }.mapTo(HashSet()) { attackType(it.threat.member, it.threatened, it.attack) }
        return stoppers.filter { it.type in holes }
    }

    private fun help(): StepView {
        val open = open()
        val lines = stoppers.map { s ->
            if (s in open) Reason("help:open:${s.type}", "Nobody handles ${s.type} yet: ${nameList(s.foes)}", tone = Tone.WARN)
            else {
                val by = others.minByOrNull { it.takesFrom(s.type) }
                val how = by?.let { m -> m.takesFrom(s.type).let { x -> if (x == 0.0) "${m.name} is immune" else if (x < 1.0) "${m.name} resists it" else null } } ?: "a partner takes or blocks it"
                Reason("help:done:${s.type}", "${s.type} is covered: $how", tone = Tone.GOOD)
            }
        }
        if (full) return StepView(BuildStep.HELP, slots, lines)
        val worst = open.firstOrNull() ?: return StepView(
            BuildStep.HELP, slots, lines, choices = listOf(BuilderChoice("Who helps ${main.name}?", null, emptyList(), alreadyFine = if (stoppers.isEmpty()) "No top Pokémon brings a move it is weak to." else "Every type it is weak to is covered.")),
        )
        return StepView(BuildStep.HELP, slots, lines, choices = listOf(choose(r.copy(problem = BuilderProblem.Type(worst.type)), null, cancel)))
    }

    // ---------------------------------------------------------------- 5: support

    private fun support(): StepView {
        val plan = plan()
        val setters = buildList {
            if (plan == SpeedPlan.TAILWIND || plan == SpeedPlan.DUAL) add(Triple(Role.TAILWIND, SpeedPlan.TAILWIND, "Tailwind"))
            if (plan == SpeedPlan.TRICK_ROOM || plan == SpeedPlan.DUAL) add(Triple(Role.TRICK_ROOM, SpeedPlan.TRICK_ROOM, "Trick Room"))
        }
        val team = others + main
        val lines = ArrayList<Reason>()
        val choices = ArrayList<BuilderChoice>()
        for ((role, asPlan, name) in setters) {
            val by = team.firstOrNull { role in it.roles }
            if (by != null) { lines += Reason("support:${role.name}", "${by.name} sets $name", tone = Tone.GOOD); continue }
            lines += Reason("support:${role.name}", "Nobody sets $name yet", tone = Tone.WARN)
            if (!full) choices += laneChoice("Who sets $name?", GuidedLane.SPEED, asPlan) { role in it.roles }
        }
        val jobs = jobsOf(team)
        if (jobs.isNotEmpty()) lines += Reason("support:jobs", "Already on the team: ${inWords(jobs.map { it.words })}", tone = Tone.GOOD)
        // A lane pick may only bring what a partner does for another; in Singles there is none.
        if (!full) choices += laneChoice("Who keeps ${main.name} safe?", GuidedLane.SUPPORT, plan.takeIf { it != SpeedPlan.DUAL && it != SpeedPlan.NONE }) { m -> jobsOf(listOf(m)).any { it !in jobs } }
        return StepView(BuildStep.SUPPORT, slots, lines, choices = choices)
    }

    /** The support jobs [ms] do, in the order a player asks for them. */
    private fun jobsOf(ms: List<Member>): List<SupportJob> = SupportJob.entries.filter { j -> (b.doubles || !j.partnerOnly) && ms.any { j.does(it) } }

    /** [lane]'s picks as one choice: the best with its reasons, the others with when they are the better one. */
    private fun laneChoice(title: String, lane: GuidedLane, plan: SpeedPlan?, keep: (Member) -> Boolean): BuilderChoice {
        val at = slots.indexOfFirst { it.speciesId == null }
        // The engine reads the anchor in the first place.
        val order = listOf(main.slot) + slots.filter { it.speciesId != null && it.speciesId != main.slot.speciesId }
        val picks = g.picks(order + List(TEAM_SIZE - order.size) { TeamSlot() }, lane, LANE_LIMIT, checkCancel = cancel, asPlan = plan)
            .filter { p -> p.candidate.speciesId !in r.exclude && (!r.ownedOnly || p.candidate.owned) && b.member(p.candidate.slot)?.let(keep) == true }
            .filter { p -> p.candidate.owned || b.swapPool == null || b.usageRank(p.candidate.speciesId) != null || pickOf(p, at).gain > 0.0 } // hardly anyone plays it: it has to make the team better
            .take(SUPPORT_PICKS + 1)
        if (picks.isEmpty()) return BuilderChoice(title, null, emptyList(), shortBecause = if (r.ownedOnly) "None of your own Pokémon does this here." else "No Pokémon in use does this without getting in the way of the plan.")
        val best = pickOf(picks[0], at)
        val rest = picks.drop(1).map { p -> compared(pickOf(p, at), best) }
        return BuilderChoice(title, best, rest, shortBecause = if (rest.size < BuilderChoice.SHOWN) "Only ${picks.size} make sense here." else null)
    }

    private fun pickOf(p: GuidedPick, at: Int): BuilderPick {
        val s = p.candidate.slot
        val m = b.member(s)!!
        val (good, bad) = p.reasons.filter { b.doubles || PARTNER_WORDS.none { w -> w in it.text } }.partition { it.tone == Tone.GOOD || it.tone == Tone.INFO }
        val jobs = jobsOf(listOf(m))
        // Both sides, always: a pick without a catch of its own names the top Pokémon it loses to.
        val lost = if (bad.isEmpty()) beatenBy(g, m, if (plan() == SpeedPlan.TRICK_ROOM) SpeedPlan.TRICK_ROOM else SpeedPlan.NONE, b.threats.size).map { it.foe.name } else emptyList()
        val beaten = if (lost.isEmpty()) emptyList() else listOf(Reason("pick:beaten", "One against one it loses to ${nameList(lost)}", tone = Tone.WARN))
        val cost = if (p.gain < 0) listOf(Reason("pick:cost", "The team's score drops by ${oneDecimal(-p.gain)}", tone = Tone.WARN)) else emptyList()
        return BuilderPick(
            m.slot.speciesId!!, at, s, if (jobs.any { it.blocks }) HelpKind.BLOCKS else HelpKind.FILLS,
            good.ifEmpty { listOf(Reason("pick:job", "Brings ${inWords(jobs.map { it.words }).ifEmpty { "a job the team lacks" }}", tone = Tone.GOOD)) }.map(::plain), (bad + beaten + cost).map(::plain), p.gain,
            slots.toMutableList().also { it[at] = s }, p.candidate.owned,
        )
    }

    /** [p] beside the [best] pick: what it does better and worse, and when it is the one to take. */
    private fun compared(p: BuilderPick, best: BuilderPick): BuilderPick {
        val m = b.member(p.set)!!
        val o = b.member(best.set)!!
        val own = jobsOf(listOf(m)) - jobsOf(listOf(o)).toSet()
        val gone = jobsOf(listOf(o)) - jobsOf(listOf(m)).toSet()
        fun wins(x: Member) = x.cellsIn(plan() == SpeedPlan.TRICK_ROOM).count(::beats)
        val better = ArrayList<String>()
        val worse = ArrayList<String>()
        if (own.isNotEmpty()) better += "Also brings ${inWords(own.map { it.words })}"
        if (gone.isNotEmpty()) worse += "No ${orWords(gone.map { it.words })}"
        val d = wins(m) - wins(o)
        if (d > 0) better += "Beats ${wins(m)} of $top one against one, not ${wins(o)}" else if (d < 0) worse += "Beats ${wins(m)} of $top one against one, not ${wins(o)}"
        val gain = p.gain - best.gain
        if (abs(gain) >= 0.05) (if (gain > 0) better else worse) += "${oneDecimal(abs(gain))} points ${if (gain > 0) "more" else "less"} for the team"
        if (better.isEmpty() && worse.isEmpty()) worse += "Nothing sets it apart from ${o.name}"
        val whenBetter = own.firstOrNull()?.whenBetter ?: when {
            d > 0 -> "you want one that also fights"
            m.bulk > o.bulk * 1.1 -> "it has to take hits first"
            m.speed > o.speed && plan() != SpeedPlan.TRICK_ROOM -> "it has to move early"
            else -> "a foe is built to stop ${o.name}"
        }
        return p.copy(betterWhen = whenBetter, betterAt = better, worseAt = worse)
    }

    // ---------------------------------------------------------------- 6: the gaps

    private fun gapLines(): List<Reason> {
        val n = g.needs(slots)
        val holes = n.switchHoles.sortedByDescending { it.threat.weight }.groupBy { it.threat.member.id }.values.map { of ->
            val foe = of[0].threat.member
            Reason("gap:hit:${foe.id}", "Nobody can come in on ${foe.name}'s ${orWords(of.map { typedMoveName(foe.ability, it.attack) }.distinct())}", tone = Tone.BAD)
        }
        val open = n.answerGaps.map { x -> Reason("gap:foe:${x.foe.id}", "No strong hit on ${x.foe.name}" + if (x.would.isEmpty()) "" else ": ${orWords(x.would)} would do it", tone = Tone.WARN) }
        // The one gap a list of foes never shows: everybody attacks from the same side.
        val mix = listOfNotNull(attackMix(b, b.membersOf(slots))?.let { Reason("gap:mix", it.text, tone = Tone.WARN) })
        return (mix + holes + open).ifEmpty { listOf(Reason("gap:none", "Someone can take every top attack, and every top Pokémon takes a strong hit", tone = Tone.GOOD)) }
    }
}

/** Picks asked of a lane before the player's own limits (own Pokémon, left out) cut it. */
private const val LANE_LIMIT = 16

/** What a partner does for the main Pokémon. [partnerOnly]: works on a partner beside it, so not in Singles. */
private enum class SupportJob(val words: String, val blocks: Boolean, val partnerOnly: Boolean, val whenBetter: String, val does: (Member) -> Boolean) {
    FAKE_OUT("Fake Out", false, false, "you need one safe turn at the start", { Role.FAKE_OUT in it.roles }),
    REDIRECTION("a move that draws attacks to it", true, true, "single attacks are what worries you", { Role.REDIRECTION in it.roles }),
    WIDE_GUARD("Wide Guard", true, true, "moves that hit both of you are the worry", { "wideguard" in it.moveIds }),
    INTIMIDATE("Intimidate", true, false, "physical attackers are the worry", { Role.INTIMIDATE in it.roles }),
    SCREENS("screens", true, false, "you want your whole side to last longer", { m -> m.moveIds.any { it in SCREEN_MOVES } }),
    PARTING_SHOT("Parting Shot", false, false, "you want to bring a partner in safely", { "partingshot" in it.moveIds }),
}

private val PARTNER_WORDS = listOf("partner", "Follow Me", "Rage Powder", "Wide Guard", "redirect")

/** The weak types top Pokémon really bring a move for: 4× first, then by how much of the top those moves threaten. */
internal fun stoppersOf(g: GuidedBuild, main: Member): List<Stopper> = g.weakSpots(main).filter { it.hits.isNotEmpty() }
    .sortedWith(compareBy({ if (it.multiplier >= 4.0) 0 else 1 }, { s -> -s.hits.sumOf { h -> h.threat.weight * if (h.threatens) 1.0 else 0.25 } }, { it.type }))
    .map { s -> Stopper(s.type, s.multiplier, s.hits.map { it.threat.member.name }, s.hits.map { "${typedMoveName(it.threat.member.ability, it.attack)}: ${it.low.toInt()} to ${it.top.toInt()}%" }) }

/** "A, B, C and 4 more". */
internal fun nameList(all: List<String>): String = if (all.size <= NAMED + 1) inWords(all) else all.take(NAMED).joinToString(", ") + " and ${all.size - NAMED} more"

private fun orWords(l: List<String>) = if (l.size < 2) l.joinToString() else l.dropLast(1).joinToString(", ") + " or " + l.last()

/** The brain's short knock-out words written out: "beats it: OHKO with Earthquake" becomes "beats it: knocks it out in one hit with Earthquake". */
internal fun plain(r: Reason): Reason {
    val t = r.text
        .replace(Regex("it (O|\\d)HKOs back")) { "it needs ${hits(it.groupValues[1])} back" }
        .replace(Regex("(O|\\d)HKOs (it|(?:[^:,;]+?))(?=( with | through | and \\d+ more|[:,;]|$))")) { "knocks out ${it.groupValues[2]} in ${hits(it.groupValues[1])}" }
        .replace(Regex("(O|\\d)HKO(?= with )")) { "knocks it out in ${hits(it.groupValues[1])}" }
        .replace(Regex("(O|\\d)HKO")) { hits(it.groupValues[1]) }
        .replace("KOs it", "knocks it out").replace("can't KO back", "can't knock it out")
    return if (t == r.text) r else r.copy(text = t)
}

private fun hits(n: String) = when (n) { "O" -> "one hit"; "2" -> "two hits"; "3" -> "three hits"; "4" -> "four hits"; else -> "$n hits" }
