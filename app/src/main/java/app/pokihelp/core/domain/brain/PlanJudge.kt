package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.damage.finalSpeed
import app.pokihelp.core.domain.damage.intimidateBoosts
import app.pokihelp.core.domain.pro.CHOICE_ITEMS
import app.pokihelp.core.domain.pro.prep.takesSandChip
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.abilityIds

/**
 * A member against one top threat: who wins, the share of the threat's HP our opening move really takes, the turns each side
 * needs to knock the other out (null: it can't), who acts first, and the share of our HP their opening move takes.
 */
class Bout(val value: Double, val damage: Double, val mineUses: Int?, val theirUses: Int?, val first: Boolean, val taken: Double)

/**
 * One member judged for a plan, all numbers from the damage engine. [on]: its bouts with the plan up, [off]: without it.
 * [firstOn], [firstOff]: how many of the meta Pokémon it moves before. [setter]: how well it sets the plan up (0: it doesn't),
 * [gain]: how much it gains from it, [hurt]: how much the plan works against it, [protects]: cover for the setter. All 0..1.
 * [gainsBy]: what it gains, or null; only Pokémon with one count as gaining.
 */
class PlanFacts(
    val m: Member, val on: List<Bout>, val off: List<Bout>, val firstOn: Int, val firstOff: Int,
    val setter: Double, val gain: Double, val hurt: Double, val protects: Double, val gainsBy: Gain? = null,
) {
    val winsOn get() = on.count { it.value >= 1.0 }
    val winsOff get() = off.count { it.value >= 1.0 }
    /** Mean share of a top threat's HP its best hit takes, 0..1. */
    val powerOn = on.map { minOf(1.0, it.damage) }.averageOrZero()
    val powerOff = off.map { minOf(1.0, it.damage) }.averageOrZero()
    /** Top threats whose best hit leaves it standing [hits] times. */
    fun survives(hits: Int) = off.count { it.theirUses == null || it.theirUses > hits }
    val attacker: Boolean get() = !m.support
}

private fun List<Double>.averageOrZero() = if (isEmpty()) 0.0 else average()

/** What a plan gives a Pokémon: turn order, damage, or a move that only works (or works at once) with it up. */
enum class Gain { SPEED, DAMAGE, MOVE }

/** One way a species sets a plan up: an ability it needs, a move it must run, a Mega Stone it must hold. */
data class SetterWay(val ability: String? = null, val move: String? = null, val stone: String? = null)

/**
 * Scores members and teams for one [plan] (Best 6 plans spec 4). The team score stays the base: [total] only judges the meta
 * matchups on the plan's field too, and adds the plan fit.
 */
class PlanJudge(private val brain: DefaultTeamBrain, val plan: TeamPlan) {
    private val data = brain.data
    private val weather = plan.weather?.asWeather() ?: Weather.NONE
    private val tailwind = plan == TeamPlan.TAILWIND
    private val trickRoom = plan == TeamPlan.TRICK_ROOM
    private val plain = Field(doubles = brain.doubles)
    private val field = plain.copy(weather = weather)
    private val threats = brain.threats
    /** Every meta Pokémon, for turn order. */
    private val foes = brain.metaMembers
    val foeCount get() = foes.size
    val threatCount get() = threats.size
    private val threatBattlers = threats.map(::battler)
    private val foeBattlers = foes.map(::battler)
    private val foeSpeedOn = foeBattlers.map { finalSpeed(it, false, field) }
    private val foeSpeedOff = foeBattlers.map { finalSpeed(it, false, plain) }
    private val cache = HashMap<TeamSlot, PlanFacts>() // guarded by itself

    /** The calc's battler with its ability and weight, which today's duels leave out: plans turn on abilities. */
    private fun battler(m: Member): Battler =
        m.attacker.copy(ability = m.ability, weightKg = m.form.weightkg, speciesId = m.form.id, itemRemovable = !m.isMega)

    fun facts(m: Member): PlanFacts {
        synchronized(cache) { cache[m.slot]?.let { return it } }
        val f = work(m)
        synchronized(cache) { if (cache.size >= MEMBER_CACHE) cache.clear(); cache[m.slot] = f }
        return f
    }

    private fun work(m: Member): PlanFacts {
        val me = battler(m)
        val speedOn = finalSpeed(me, tailwind, field)
        val speedOff = finalSpeed(me, false, plain)
        fun duels(f: Field) = threats.mapIndexed { k, t ->
            val foe = threatBattlers[k]
            Duel(
                data, Fighter(if (t.ability == INTIMIDATE) me.copy(boosts = intimidateBoosts(m.ability)) else me, m.moves, m.slot.item == "sitrusberry"),
                Fighter(if (m.ability == INTIMIDATE) foe.copy(boosts = intimidateBoosts(t.ability)) else foe, t.moves, t.slot.item == "sitrusberry"), f,
            )
        }
        fun bouts(duels: List<Duel>, speed: Int, f: Field, reversed: Boolean) = duels.mapIndexed { k, d ->
            val t = threats[k]
            val r = d.result(speed, finalSpeed(threatBattlers[k], false, f), reversed) { move, mine, hp -> priorityOf(move, if (mine) m.ability else t.ability, hp * 100, Terrain.NONE) }
            Bout(r.value, (r.mine?.mean ?: 0.0) / t.stats.hp, r.mine?.uses, r.theirs?.uses, r.order == Order.FIRST, (r.theirs?.mean ?: 0.0) / m.stats.hp)
        }
        val duelsOff = duels(plain)
        val off = bouts(duelsOff, speedOff, plain, reversed = false)
        val on = if (weather == Weather.NONE && !tailwind && !trickRoom) off else bouts(if (weather == Weather.NONE) duelsOff else duels(field), speedOn, field, trickRoom)
        val firstOn = foeSpeedOn.count { orderOf(speedOn, it, trickRoom) == Order.FIRST }
        val firstOff = foeSpeedOff.count { speedOff > it }
        val raw = PlanFacts(m, on, off, firstOn, firstOff, 0.0, 0.0, 0.0, 0.0)
        val setter = setterValue(raw)
        val protects = if (m.roles.any { it == Role.FAKE_OUT || it == Role.REDIRECTION }) 0.6 else 0.0
        val by = gainsBy(raw)
        return PlanFacts(m, on, off, firstOn, firstOff, setter, if (by == null) 0.0 else gainOf(raw, me), hurtOf(raw, me, setter, protects), protects, by)
    }

    private fun share(n: Int) = if (foes.isEmpty()) 0.5 else n.toDouble() / foes.size
    private fun shareOfThreats(n: Int) = if (threats.isEmpty()) 0.5 else n.toDouble() / threats.size
    /** 0..1: how hard it hits the top threats with the plan up; 0.65 of their HP per hit is already excellent. */
    private fun strength(f: PlanFacts) = if (threats.isEmpty()) 0.7 else (f.powerOn / 0.65).coerceAtMost(1.0)

    fun sets(m: Member): Boolean = when (plan) {
        TeamPlan.TRICK_ROOM -> Role.TRICK_ROOM in m.roles
        TeamPlan.TAILWIND -> Role.TAILWIND in m.roles
        else -> plan.weather != null && plan.weather in m.sets
    }

    /** A setter that would knock itself out. Never proposed; a build the user saved keeps its moves. */
    fun throwsItselfAway(m: Member): Boolean = plan.needsSetter && sets(m) && m.moveIds.any { it in SELF_KO_MOVES }

    /** Brings a weather that would replace the plan's. */
    fun clashes(m: Member): Boolean = plan.weather != null && FIELD_SETTER_ABILITIES[m.ability]?.let { it.weather && it != plan.weather } == true

    private fun setterValue(f: PlanFacts): Double {
        if (!sets(f.m)) return 0.0
        val lives = shareOfThreats(f.survives(1))
        val m = f.m
        return when {
            trickRoom -> 0.4 + 0.45 * lives + (if (m.form.baseStats.spe <= PLAN_SLOW_SPEED) 0.1 else 0.0) + if (m.ability in TAUNT_PROOF) 0.05 else 0.0
            tailwind -> 0.35 + 0.6 * maxOf(lives * 0.8, if (m.ability == "prankster" || m.ability == "galewings") 1.0 else share(f.firstOff))
            FIELD_SETTER_ABILITIES[m.ability] == plan.weather -> 0.65 + 0.25 * lives + (if (plan != TeamPlan.SNOW || "auroraveil" in m.moveIds) 0.1 else 0.0) - if (m.isMega) 0.05 else 0.0 // a Mega sets it a turn later
            m.ability == "prankster" || "chillyreception" in m.moveIds -> 0.55
            else -> 0.3 // a plain weather move: it costs a turn and the foe moves first
        }
    }

    /** The one thing that makes it gain, biggest first; null when it would do the same without the plan. */
    private fun gainsBy(f: PlanFacts): Gain? {
        val w = plan.weather
        val sooner = f.firstOn - f.firstOff
        return when {
            trickRoom || tailwind -> Gain.SPEED.takeIf { f.attacker && sooner * 4 >= foes.size && sooner > 0 }
            w == null -> null
            doublesSpeedIn(f.m.ability, weather) && sooner > 0 -> Gain.SPEED
            f.powerOff > 0 && f.powerOn / f.powerOff >= REAL_GAIN -> Gain.DAMAGE
            weatherMove(f.m) != null -> Gain.MOVE
            else -> null
        }
    }

    /** A move of [m] that needs this weather: no charge turn, never misses, or works at all. */
    fun weatherMove(m: Member) = m.moves.firstOrNull { plan.weather != null && (WEATHER_CHARGE_MOVES[it.id] == plan.weather || WEATHER_SURE_MOVES[it.id] == plan.weather) }

    private fun gainOf(f: PlanFacts, me: Battler): Double {
        val m = f.m
        return when {
            trickRoom -> if (!f.attacker) 0.0 else (share(f.firstOn - f.firstOff) / 0.6).coerceIn(0.0, 1.0) * strength(f)
            tailwind -> if (!f.attacker) 0.0 else (share(f.firstOn - f.firstOff) / 0.5).coerceAtMost(1.0) * strength(f)
            plan.weather != null -> {
                val use = weatherUse(m)
                val stronger = f.powerOn - f.powerOff
                if (use == 0.0 && stronger < 0.04) return 0.0
                val speed = if (doublesSpeedIn(m.ability, weather)) share(f.firstOn - f.firstOff) else 0.0
                val wall = if (plan == TeamPlan.SAND && "Rock" in me.types || plan == TeamPlan.SNOW && "Ice" in me.types) 0.15 else 0.0
                ((0.6 * use + 2.0 * stronger + speed + wall) * (0.2 + 0.8 * strength(f))).coerceIn(0.0, 1.0)
            }
            else -> 0.0
        }
    }

    /** The tables' user weight, with the charge moves that skip their turn in this weather. */
    private fun weatherUse(m: Member): Double {
        val w = plan.weather ?: return 0.0
        // Weather Ball works in every weather, but only its user's own type makes it a reason to be here.
        val ball = if ("weatherball" in m.moveIds && FIELD_TYPE_USERS.getValue(w).type !in m.types) 0.5 else 0.0
        val charge = m.moves.any { WEATHER_CHARGE_MOVES[it.id] == w && (it.type in m.types || w == FieldKind.RAIN) }
        return maxOf((m.uses[w] ?: 0.0) - ball, if (charge) 0.7 else 0.0)
    }

    private fun hurtOf(f: PlanFacts, me: Battler, setter: Double, protects: Double): Double {
        val m = f.m
        val late = when {
            trickRoom -> if (!f.attacker || setter > 0 || Role.PRIORITY in m.roles && share(f.firstOn) > 0.2) 0.0 else ((0.45 - share(f.firstOn)) / 0.45).coerceAtLeast(0.0)
            tailwind -> if (!f.attacker || setter > 0) 0.0 else ((0.6 - share(f.firstOn)) / 0.6).coerceAtLeast(0.0)
            plan.weather != null -> ((f.powerOff - f.powerOn - 0.02) / 0.12).coerceIn(0.0, 1.0) + if (plan == TeamPlan.SAND && takesSandChip(me)) 0.15 else 0.0
            else -> 0.0
        }
        val against = if (tailwind && Role.TRICK_ROOM in m.roles || trickRoom && Role.TAILWIND in m.roles) 0.4 else 0.0
        return late * (if (protects > 0) 0.5 else 1.0) + against
    }

    /** 0..100: how well [ms] do the plan's jobs. [star]: the chosen Pokémon's id of [TeamPlan.AROUND]. */
    fun fit(ms: List<Member>, star: String? = null): Double = fitOf(ms.map(::facts), star).coerceIn(0.0, 100.0)

    /**
     * The blueprint (spec 9): weighted jobs a good Doubles team fills, the plan's own ones about half of it. One Pokémon may fill
     * several. On top come pairs that help each other; what works against the plan is taken off.
     */
    private fun fitOf(fs: List<PlanFacts>, star: String?): Double =
        own(fs, star) + COMMON.sumOf { (job, weight) -> weight * fills(job, fs) } + pairs(fs) - 12 * fs.sumOf { it.hurt }

    /** The plan's own jobs, 0..[OWN]. */
    private fun own(fs: List<PlanFacts>, star: String?): Double = OWN * when (plan) {
        TeamPlan.ATTACK -> {
            val each = fs.map { it.powerOff.coerceAtMost(0.75) / 0.75 * (0.45 + 0.55 * share(it.firstOff)) + if (Role.PRIORITY in it.m.roles) 0.1 else 0.0 }
            0.45 * minOf(1.0, each.sum() / 6 / 0.85) + 0.45 * shareOfThreats(knockedFirst(fs)) + 0.1 * minOf(1.0, fs.count { Role.PRIORITY in it.m.roles } / 2.0)
        }
        TeamPlan.BULKY -> {
            val stand = fs.sumOf { 0.4 * shareOfThreats(it.survives(1)) + 0.6 * shareOfThreats(it.survives(2)) } / 6
            0.6 * minOf(1.0, stand / 0.75) + 0.15 * minOf(1.0, fs.count(::heals) / 2.0) + 0.25 * minOf(1.0, fs.count { softens(it.m) } / 3.0)
        }
        TeamPlan.AROUND -> fs.firstOrNull { it.m.id == star }?.let { s ->
            val others = fs.filter { it !== s }
            val bad = s.off.indices.filter { s.off[it].value < 1.0 }
            val helped = if (bad.isEmpty()) 1.0 else bad.sumOf { k -> answerLevel(others.sumOf { it.off[k].value }) } / bad.size
            val weak = ALL_TYPES.indices.filter { s.m.takes[it] > 1.0 }
            val covered = if (weak.isEmpty()) 1.0 else weak.count { t -> others.count { it.m.takes[t] < 1.0 } >= 2 }.toDouble() / weak.size
            0.6 * helped + 0.25 * covered + 0.15 * if (others.any { it.protects > 0 || it.m.speedSources.any { x -> !x.item } }) 1.0 else 0.0
        } ?: 0.0
        TeamPlan.OVERALL -> {
            val answered = if (threats.isEmpty()) 1.0 else threats.indices.sumOf { k -> answerLevel(fs.sumOf { it.off[k].value }) } / threats.size
            0.6 * answered + 0.4 * minOf(1.0, fs.sumOf { it.powerOff } / 6 / 0.65)
        }
        else -> {
            val setters = fs.map { it.setter }.filter { it > 0 }.sortedDescending()
            // Three that really gain are enough; more of them only pile up the same weaknesses.
            0.45 * (setters.firstOrNull() ?: 0.0) + 0.55 * minOf(1.0, fs.map { it.gain }.sortedDescending().take(3).sum() / 2.2)
        }
    }

    /** How well [job] is filled, 0..1. */
    private fun fills(job: TeamJob, fs: List<PlanFacts>): Double = when (job) {
        TeamJob.FAKE_OUT -> if (fs.any { FAKE_OUT in it.m.moveIds }) 1.0 else 0.0
        // A speed plan has its control; what it lacks is a second one for when the first is stopped.
        TeamJob.SPEED -> if (trickRoom || tailwind) minOf(1.0, fs.count { it.setter > 0 } / 2.0) else brain.scorer.speedScore(fs.map { it.m })
        TeamJob.PIVOT -> if (fs.any { f -> f.m.moveIds.any { it in PIVOT_MOVES } }) 1.0 else 0.0
        TeamJob.INTIMIDATE -> if (fs.any { it.m.ability == INTIMIDATE }) 1.0 else 0.0
        TeamJob.REDIRECTION -> if (fs.any { Role.REDIRECTION in it.m.roles }) 1.0 else 0.0
        TeamJob.INDEPENDENT -> if (!plan.needsSetter || fs.any(::independent)) 1.0 else 0.0
        TeamJob.MEGA -> if (fs.any { it.m.isMega && helps(it) }) 1.0 else 0.0
        else -> 0.0
    }

    /** The [jobs] nobody in the team does. */
    fun lacking(fs: List<PlanFacts>, jobs: Set<TeamJob>): List<TeamJob> = jobs.filter { job ->
        when (job) {
            TeamJob.SETTER -> plan.needsSetter && fs.none { it.setter > 0 }
            TeamJob.GAINER -> plan.needsSetter && fs.none { it.gainsBy != null }
            TeamJob.SPEED -> fs.none { f -> f.m.speedSources.any { !it.item } }
            else -> fills(job, fs) <= 0.0
        }
    }

    /** A member with a part in the plan: it sets it, gains from it, protects the setter, or does its work anyway. */
    fun helps(f: PlanFacts): Boolean = !plan.needsSetter || f.setter > 0 || f.gainsBy != null || f.protects > 0 || independent(f)

    /** Teammates whose own-type attacks a member's weather weakens: rain on Fire attackers, sun on Water ones. */
    fun soured(ms: List<Member>): Int = ms.sumOf { setter ->
        val type = when (FIELD_SETTER_ABILITIES[setter.ability]) { FieldKind.RAIN -> "Fire"; FieldKind.SUN -> "Water"; else -> null } ?: return@sumOf 0
        ms.count { it !== setter && type in it.types && it.damaging.any { m -> m.type == type } }
    }

    /** A member with no job at all: none of the plan's, none of the blueprint's, and no clear answer to the top threats. */
    fun idle(f: PlanFacts): Boolean {
        val jobs = f.setter > 0 || f.gainsBy != null || f.protects > 0 || independent(f) || f.m.ability == INTIMIDATE ||
            f.m.moveIds.any { it in PIVOT_MOVES } || f.m.speedSources.any { !it.item }
        return !jobs && (threats.isEmpty() || f.winsOff * 2 < threats.size)
    }

    /** Does its work with or without the plan: no setter, gains nothing from it and wins its share anyway. */
    fun independent(f: PlanFacts) = f.setter == 0.0 && f.gainsBy == null && f.attacker && (threats.isEmpty() || f.winsOff * 5 >= threats.size * 2)

    /** Partners that help each other, from rules only: up to [PAIRS_MAX] points. */
    private fun pairs(fs: List<PlanFacts>): Double {
        var v = 0.0
        val turnSetter = fs.any { it.setter > 0 && (plan.weather == null || FIELD_SETTER_ABILITIES[it.m.ability] != plan.weather) }
        if (turnSetter && fs.any { it.protects > 0 }) v += 4 // Fake Out or redirection beside a setter that needs its turn
        if (plan.weather != null && fs.any { it.setter > 0 } && fs.any { doublesSpeedIn(it.m.ability, weather) }) v += 4
        if (fs.any { it.m.ability == INTIMIDATE } && fs.any { it.m.ability != INTIMIDATE && it.m.frail && it.attacker }) v += 2
        // A move that hits its own partner wants one that takes nothing from it.
        for (f in fs) f.m.damaging.firstOrNull { it.target == "allAdjacent" && it.id !in SELF_KO_MOVES }?.let { mv ->
            if (fs.any { it !== f && it.m.takesFrom(mv.type) == 0.0 }) v += 1
        }
        return minOf(PAIRS_MAX, v)
    }

    /** The checklist the result shows: who does each job and how, and the ones nobody does. */
    fun checklist(ms: List<Member>): List<JobLine> {
        val fs = ms.map(::facts)
        fun line(job: TeamJob, how: (PlanFacts) -> String?) = JobLine(job, fs.mapNotNull { f -> how(f)?.let { f.m.name to it } })
        fun move(f: PlanFacts, ids: Collection<String>) = f.m.moves.firstOrNull { it.id in ids }?.name
        fun ability(f: PlanFacts) = data.abilitiesById[f.m.ability]?.name ?: f.m.ability
        return buildList {
            if (plan.needsSetter) {
                add(line(TeamJob.SETTER) { f -> if (f.setter <= 0) null else if (plan.weather != null && FIELD_SETTER_ABILITIES[f.m.ability] == plan.weather) ability(f) else move(f, SETTER_MOVES) })
                add(line(TeamJob.GAINER) { f -> when (f.gainsBy) { null -> null; Gain.SPEED -> "Speed"; Gain.DAMAGE -> "damage"; Gain.MOVE -> weatherMove(f.m)?.name } })
            }
            if (brain.doubles) add(line(TeamJob.FAKE_OUT) { f -> move(f, listOf(FAKE_OUT)) })
            if (!trickRoom && !tailwind) add(line(TeamJob.SPEED) { f -> f.m.speedSources.firstOrNull { !it.item }?.label })
            add(line(TeamJob.PIVOT) { f -> move(f, PIVOT_MOVES) })
            add(line(TeamJob.INTIMIDATE) { f -> ability(f).takeIf { f.m.ability == INTIMIDATE } })
            if (brain.doubles) add(line(TeamJob.REDIRECTION) { f -> move(f, REDIRECT_MOVES) })
            if (plan.needsSetter) add(line(TeamJob.INDEPENDENT) { f -> "beats ${f.winsOff} of $threatCount without it".takeIf { independent(f) && threatCount > 0 } })
            add(line(TeamJob.MEGA) { f -> data.itemsById[f.m.slot.item]?.name.takeIf { f.m.isMega } })
        }
    }

    /** Top threats some member knocks out in one hit before they move. */
    fun knockedFirst(fs: List<PlanFacts>): Int = threats.indices.count { k -> fs.any { it.off[k].first && it.off[k].mineUses == 1 } }
    fun heals(f: PlanFacts) = f.m.moveIds.any { it in HEAL_MOVES } || f.m.ability == "regenerator"
    fun softens(m: Member) = m.ability == INTIMIDATE || Role.REDIRECTION in m.roles || m.moveIds.any { it in SOFTEN_MOVES || it in SCREEN_MOVES }

    /** Top threats the team has at least one winner against, with the plan up or without it. */
    fun beaten(fs: List<PlanFacts>, up: Boolean) = threats.indices.count { k -> fs.any { (if (up) it.on else it.off)[k].value >= 1.0 } }

    /** The search's value for a team: the normal score with matchups judged on the plan's field too, plus the blueprint. */
    fun total(fs: List<PlanFacts>, star: String? = null): Double {
        val ms = fs.map { it.m }
        val base = brain.scorer.score(ms, explain = false)
        var points = base.total
        if (threats.isNotEmpty() && ms.isNotEmpty()) {
            val max = brain.scorer.max(Part.THREATS)
            points -= base.parts.first { it.part == Part.THREATS }.points
            fun level(up: Boolean) = threats.indices.sumOf { k -> answerLevel(fs.sumOf { (if (up) it.on else it.off)[k].value }) } / threats.size
            points += max * (PLAN_UP_SHARE * level(true) + (1 - PLAN_UP_SHARE) * level(false))
        }
        // The type balance part bottoms out early, so a pile-up nobody resists keeps costing.
        val stacked = ALL_TYPES.indices.sumOf { t ->
            val weak = ms.count { it.takes[t] > 1.0 }
            if (weak < 2) 0 else (weak - 1 - ms.count { it.takes[t] < 1.0 }).coerceAtLeast(0) + (weak - 3).coerceAtLeast(0)
        }
        return points + PLAN_WEIGHT * fitOf(fs, star) / 100 - PLAN_STACK_COST * stacked - IDLE_COST * fs.count(::idle) - SKY_COST * soured(ms)
    }

    /** Orders candidates before the search: what they do for the plan, then their own strength. */
    fun prior(m: Member): Double = facts(m).run { 2.0 * gain + setter + 0.5 * protects - hurt } + brain.soloValue(m)

    /**
     * False for an item that works against the plan: a Choice item on a Pokémon with Fake Out or a status move, a Scarf where Speed
     * is already settled, a damage item on a bulky build, or a Mega that loses the plan's ability or brings another weather.
     */
    fun allows(bare: Member, held: Member, others: List<Member>): Boolean {
        val item = held.slot.item
        if (item in CHOICE_ITEMS && (bare.status.isNotEmpty() || FAKE_OUT in bare.moveIds)) return false
        // A Band or Specs boosts one kind of attack: worth it only when every attack is of that kind.
        if (item == "choiceband" && bare.coverage.any { it.category == "Special" } || item == "choicespecs" && bare.coverage.any { it.category == "Physical" }) return false
        if (plan == TeamPlan.BULKY && (item in CHOICE_ITEMS || item in DAMAGE_ITEMS || item in TYPE_BOOSTERS)) return false
        if (item == "choicescarf") return !trickRoom && !tailwind && !doublesSpeedIn(bare.ability, weather)
        if (item == "ironball") return trickRoom
        if (!held.isMega) return true
        // The team's one Mega goes to a Pokémon that has a part in the plan.
        if (!helps(facts(held))) return false
        val sky = FIELD_SETTER_ABILITIES[held.ability]?.takeIf { it.weather }
        if (clashes(held) || sky != null && others.any { o -> FIELD_SETTER_ABILITIES[o.ability]?.let { it.weather && it != sky } == true }) return false
        val (a, b) = facts(bare) to facts(held)
        return b.setter >= a.setter - 0.05 && b.gain - b.hurt >= a.gain - a.hurt - 0.05
    }

    // What a species could do for the plan, before any build exists.

    fun setterWays(s: Species): List<SetterWay> = when {
        trickRoom -> if ("trickroom" in s.learnset) listOf(SetterWay(move = "trickroom")) else emptyList()
        tailwind -> if ("tailwind" in s.learnset) listOf(SetterWay(move = "tailwind")) else emptyList()
        plan.weather != null -> buildList {
            abilityIds(s).firstOrNull { FIELD_SETTER_ABILITIES[it] == plan.weather }?.let { add(SetterWay(ability = it)) }
            brain.megasOf(s).filter { FIELD_SETTER_ABILITIES[it.abilities.slot0] == plan.weather }.forEach { add(SetterWay(stone = it.megaItem)) }
            if (isEmpty() && plan == TeamPlan.SNOW && "chillyreception" in s.learnset) add(SetterWay(move = "chillyreception"))
            val move = FIELD_SETTER_MOVES.entries.first { it.value == plan.weather }.key
            if (isEmpty() && "prankster" in abilityIds(s) && move in s.learnset) add(SetterWay("prankster", move))
        }
        else -> emptyList()
    }

    /** The Mega Stones (null: none) [s] could use to gain from the plan; empty when it wouldn't gain. Base data only, so it is instant. */
    fun gainWays(s: Species): List<String?> {
        fun power(f: Species) = maxOf(f.baseStats.atk, f.baseStats.spa)
        val forms = listOf(s) + brain.megasOf(s)
        return forms.filter { f ->
            val b = f.baseStats
            when {
                trickRoom -> b.spe <= PLAN_SLOW_SPEED && power(f) >= 90
                tailwind -> !f.isMega && power(f) >= 90 && b.spe in 55..105
                plan == TeamPlan.BULKY -> !f.isMega && b.hp * (b.def + b.spd) >= 15_000
                plan == TeamPlan.ATTACK -> !f.isMega && power(f) >= 110 && b.spe >= 80
                plan.weather != null -> {
                    val w = plan.weather
                    val ability = (if (f.isMega) listOf(f.abilities.slot0) else abilityIds(f)).any { FIELD_USER_ABILITIES[it]?.let { (k, v) -> k == w && v >= 1.0 } == true }
                    val type = !f.isMega && FIELD_TYPE_USERS[w]?.let { it.type in f.types && (!it.stab || power(f) >= 80) } == true
                    val charge = !f.isMega && w == FieldKind.RAIN && "electroshot" in s.learnset
                    ability || type || charge
                }
                else -> false
            }
        }.map { if (it.isMega) it.megaItem else null }
    }
}

/** Hits this much harder with the weather up: a gain worth naming. */
const val REAL_GAIN = 1.1

/** Moves that never miss in a weather, or (Aurora Veil) only work in it. */
private val WEATHER_SURE_MOVES = mapOf("thunder" to FieldKind.RAIN, "hurricane" to FieldKind.RAIN, "blizzard" to FieldKind.SNOW, "auroraveil" to FieldKind.SNOW)

private val DAMAGE_ITEMS = setOf("lifeorb", "expertbelt", "muscleband", "wiseglasses", "weaknesspolicy")

/** The share of the blueprint that is the plan's own work, and what every good Doubles team has on top. */
private const val OWN = 52.0
private val COMMON = listOf(
    TeamJob.FAKE_OUT to 11.0, TeamJob.SPEED to 12.0, TeamJob.PIVOT to 8.0, TeamJob.INTIMIDATE to 4.0, TeamJob.REDIRECTION to 3.0,
    TeamJob.INDEPENDENT to 5.0, TeamJob.MEGA to 5.0,
)
private const val PAIRS_MAX = 10.0
/** Search points per teammate whose attacks a member's weather weakens. */
private const val SKY_COST = 8.0
/** Search points a member with no job costs. */
private const val IDLE_COST = 6.0
private val SETTER_MOVES = setOf("trickroom", "tailwind") + FIELD_SETTER_MOVES.keys

/** Abilities that keep Taunt off the user. */
val TAUNT_PROOF = setOf("aromaveil", "oblivious", "magicbounce")
