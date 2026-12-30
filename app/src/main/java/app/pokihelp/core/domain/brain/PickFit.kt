package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.GENDER_SPLIT_BASES
import app.pokihelp.core.domain.damage.WEATHER_NEGATE

/**
 * A pick's fit with the team it joins (owner 2026-12-25): up to two one-line [notes] and how far it moves in the list ([rank],
 * team score points). The shown team score never changes; only the order does. Every surface that suggests a Pokémon for a team
 * reads it: the slot suggestions, Other picks, Build around and Improve team.
 */
data class PickFit(val notes: List<Reason>, val rank: Double) {
    /** It works against the team's plan: too fast for Trick Room, too slow for a fast team, a Trick Room clash or a weather fight. */
    val clashes: Boolean get() = notes.any { it.key in CLASH_KEYS }

    companion object {
        val NONE = PickFit(emptyList(), 0.0)
    }
}

/** An Iron Ball on a Flying type or Levitate user: a warning, it loses its Ground immunity. */
val GROUNDED_NOTE = Reason("fit:grounded", "Iron Ball grounds it: Ground moves now hit", 0.0, Tone.WARN)

internal val CLASH_KEYS = setOf("fit:toofast", "fit:slowteam", "fit:clash", "fit:negate", "fit:negated", "fit:weather", NO_WEATHER)

/** A pick made for a weather nobody on the team sets: Archaludon without rain, Venusaur without sun. */
internal const val NO_WEATHER = "fit:noweather"

/** How far a pick that fits the speed plan rises, and how far a Trick Room setter on a fast team drops (team score points). */
const val PLAN_FIT_RANK = 1.0
const val PLAN_CLASH_RANK = -3.0

/** Per base Speed point on the wrong side of the plan's line, and the most a pick drops for its Speed (team score points). */
const val SPEED_RANK_PER_POINT = 0.15
const val SPEED_RANK_MAX = 6.0

/** In a fast mode, per base Speed point past [TAILWIND_FAST], and the most it adds: the faster form wins (Indeedee-M over -F). */
const val FAST_RANK_PER_POINT = 0.05
const val FAST_RANK_MAX = 1.0

/** A redirector's Speed counts half: Follow Me and Rage Powder go first anyway, under Trick Room too. */
const val REDIRECT_SPEED_SHARE = 0.5

/** A pick that cancels the team's weather, or a weather setter that fights the team's own (team score points). */
const val WEATHER_CANCEL_RANK = -6.0
const val WEATHER_FIGHT_RANK = -4.0

/**
 * The speed plan of the Pokémon a pick would join. Unlike the grade's [speedPlan], a Trick Room setter alone is enough: the team is
 * built to use it. Trick Room plus Tailwind, or plus two fast members (base Speed [TRICK_ROOM_TOO_FAST] and up, an Iron Ball
 * halving it), is [SpeedPlan.DUAL]. With no Trick Room: Tailwind is [SpeedPlan.TAILWIND]; three fast members, or two with Icy Wind
 * style speed drops or a Choice Scarf, are [SpeedPlan.FAST]. Anything else: [SpeedPlan.NONE].
 */
fun pickPlan(others: List<Member>): SpeedPlan = PlanCounts.of(others).plan

/**
 * What [pickPlan] reads from a team, as counts packed one per byte: members that set Trick Room, set Tailwind, are fast
 * ([Member.planSpeed] at or above [TRICK_ROOM_TOO_FAST]) and bring fast-mode speed control (Choice Scarf, Icy Wind style drops).
 * [minus] takes one member out, so the Best 6 search reads each member's plan from the team's counts with no list per member.
 */
@JvmInline
value class PlanCounts private constructor(private val packed: Int) {
    private fun count(field: Int) = (packed shr (field * 8)) and 0xFF

    val plan: SpeedPlan get() {
        val trickRoom = count(0) > 0
        val tailwind = count(1) > 0
        val fast = count(2)
        return when {
            trickRoom && (tailwind || fast >= 2) -> SpeedPlan.DUAL
            trickRoom -> SpeedPlan.TRICK_ROOM
            tailwind -> SpeedPlan.TAILWIND
            fast >= 3 || fast >= 2 && count(3) > 0 -> SpeedPlan.FAST
            else -> SpeedPlan.NONE
        }
    }

    operator fun minus(m: Member) = PlanCounts(packed - m.fitPart.plan)

    companion object {
        fun of(ms: List<Member>) = PlanCounts(ms.sumOf { it.fitPart.plan })
    }
}

/** Per piece of the wanted style a pick brings that the team lacks, how far it rises (team score points). */
const val STYLE_PIECE_RANK = 4.0

/**
 * [pick]'s fit with [others]: its speed against [plan], its Iron Ball, and the team's weather. Notes: weather first, at most two. [style]:
 * the style the user asked for. For [TeamStyle.BOTH] and [TeamStyle.PERISH_SONG] a pick that brings a missing piece says so first and
 * rises, and with both modes no Speed is wrong; every other style, and null, changes nothing.
 */
fun pickFit(data: GameData, others: List<Member>, pick: Member, plan: SpeedPlan = pickPlan(others), style: TeamStyle? = null): PickFit {
    if (style == TeamStyle.BOTH || style == TeamStyle.PERISH_SONG) {
        val fit = pickFit(data, others, pick, if (style == TeamStyle.BOTH) SpeedPlan.DUAL else plan)
        val pieces = styleGaps(style, others) - styleGaps(style, others + pick)
        val line = (if (pieces <= 0) null else stylePiece(style, others, pick)) ?: return fit
        return PickFit((listOf(Reason("fit:style", line, 0.0, Tone.GOOD)) + fit.notes).take(2), fit.rank + STYLE_PIECE_RANK * pieces)
    }
    val weather = weatherFit(data, others, pick)
    val speed = speedFit(plan, pick)
    val grounded = GROUNDED_NOTE.takeIf { pick.ironBall && pick.airborne }
    val notes = (listOfNotNull(weather?.first) + speed.notes + listOfNotNull(grounded)).distinctBy { it.text }.take(2)
    return PickFit(notes, (weather?.second ?: 0.0) + speed.rank)
}

/** How many pieces of [style] [ms] lack: only both modes ([dualGaps]) and Perish Song ([perishGaps]) are built of pieces; 0 for the rest. */
internal fun styleGaps(style: TeamStyle, ms: List<Member>): Int = when (style) {
    TeamStyle.BOTH -> dualGaps(ms)
    TeamStyle.PERISH_SONG -> perishGaps(ms)
    else -> 0
}

/** The piece of [style] that [pick] brings and [others] lack, in plain words. */
private fun stylePiece(style: TeamStyle, others: List<Member>, pick: Member): String? {
    fun new(r: Role) = r in pick.roles && others.none { r in it.roles }
    return if (style == TeamStyle.BOTH) when {
        new(Role.TRICK_ROOM) -> "Sets Trick Room, your second mode"
        new(Role.TAILWIND) -> "Sets Tailwind, your second mode"
        pick.slow -> "A slow attacker for Trick Room"
        else -> "A fast attacker for Tailwind"
    } else when {
        pick.holdsAll && new(Role.PERISH_SONG) -> "Sings Perish Song and keeps the foes in"
        pick.holdsAll -> "Keeps the foes in for Perish Song"
        new(Role.PERISH_SONG) -> "Sings Perish Song"
        else -> "Buys turns for Perish Song"
    }
}

/**
 * [pickFit]'s rank in its two parts, for the Best 6 search, which weighs thousands of teams: the speed part reads only the plan and
 * the pick, so the search keeps it per plan; the weather part reads the other members (0 for a [weatherNeutral] pick).
 */
fun speedFitRank(plan: SpeedPlan, pick: Member, spe: Int = pick.planSpeed): Double = speedFit(plan, pick, spe).rank

fun weatherFitRank(data: GameData, others: List<Member>, pick: Member): Double = weatherFit(data, others, pick)?.second ?: 0.0

/** [pick]'s Speed against [plan], by its base Speed [spe] ([Member.planSpeed]: an Iron Ball halves it). */
private fun speedFit(plan: SpeedPlan, pick: Member, spe: Int = pick.planSpeed): PickFit {
    // A redirector goes first anyway; on a fast team a Tailwind setter makes its own speed.
    val share = when {
        plan.fastMode && Role.TAILWIND in pick.roles -> 0.0
        Role.REDIRECTION in pick.roles -> REDIRECT_SPEED_SHARE
        else -> 1.0
    }
    fun drop(points: Int) = -minOf(SPEED_RANK_MAX, points * SPEED_RANK_PER_POINT) * share
    // An Iron Ball that brings a Pokémon down to Trick Room speed says so instead of "Slow".
    val ball = pick.ironBall && pick.form.baseStats.spe > SLOW_BASE_SPEED
    val ballNote = Reason("fit:ironball", IRON_BALL_LINE, 0.0, Tone.GOOD)
    val slowNote = if (ball) ballNote else Reason("fit:slow", "Slow: moves first under Trick Room", 0.0, Tone.GOOD)
    return when (plan) {
        SpeedPlan.TRICK_ROOM -> when {
            spe <= SLOW_BASE_SPEED -> PickFit(listOf(slowNote), PLAN_FIT_RANK)
            spe >= TRICK_ROOM_TOO_FAST -> PickFit(listOf(Reason("fit:toofast", "Too fast for Trick Room", 0.0, Tone.WARN)), drop(spe - SLOW_BASE_SPEED))
            else -> PickFit(listOfNotNull(ballNote.takeIf { ball }), drop(spe - SLOW_BASE_SPEED))
        }
        SpeedPlan.DUAL -> when {
            spe <= SLOW_BASE_SPEED -> PickFit(listOf(slowNote), 0.0)
            spe >= TAILWIND_FAST -> PickFit(listOf(Reason("fit:backup", "Fast option for when Trick Room ends", 0.0, Tone.GOOD)), 0.0)
            else -> PickFit.NONE
        }
        SpeedPlan.TAILWIND, SpeedPlan.FAST -> {
            val tailwind = plan == SpeedPlan.TAILWIND
            when {
                Role.TRICK_ROOM in pick.roles && spe <= SLOW_BASE_SPEED ->
                    PickFit(listOf(Reason("fit:second", "Trick Room as a second mode", 0.0, Tone.INFO)), 0.0)
                Role.TRICK_ROOM in pick.roles ->
                    PickFit(listOf(Reason("fit:clash", if (tailwind) "Trick Room clashes with Tailwind" else "Trick Room clashes with your fast team", 0.0, Tone.WARN)), PLAN_CLASH_RANK)
                spe >= TAILWIND_FAST ->
                    PickFit(
                        listOf(Reason("fit:fast", if (tailwind) "Fast: makes the most of Tailwind" else "Fast: fits your fast team", 0.0, Tone.GOOD)),
                        PLAN_FIT_RANK + minOf(FAST_RANK_MAX, (spe - TAILWIND_FAST) * FAST_RANK_PER_POINT),
                    )
                spe <= SLOW_BASE_SPEED && share > 0 ->
                    PickFit(listOf(Reason("fit:slowteam", if (tailwind) "Slow even with Tailwind" else "Slow for your fast team", 0.0, Tone.WARN)), drop(TAILWIND_FAST - spe))
                else -> PickFit(emptyList(), drop(TAILWIND_FAST - spe))
            }
        }
        SpeedPlan.NONE -> PickFit.NONE
    }
}

/**
 * The weather [others] play in: ability setters first, then move setters, then Pokémon whose ability needs it (Swift Swim,
 * Chlorophyll, Sand Rush, Slush Rush, Solar Power...), then moves that lean on it. Empty with no weather.
 */
fun teamWeather(others: List<Member>): List<FieldKind> {
    val abilitySet = others.mapNotNull { it.fitPart.sets }
    val moveSet = others.flatMap { it.fitPart.moveSets }
    val needs = others.mapNotNull { it.fitPart.needs }
    // Moves that lean on one weather (Thunder, Hurricane, Solar Beam, Blizzard), two or more across the team; Weather Ball fits any.
    val moveNeeds = FieldKind.entries.filter { f -> f.weather && others.sumOf { it.fitPart.lean[f.ordinal] } >= 1.0 }
    return (abilitySet + moveSet + needs + moveNeeds).distinct()
}

/**
 * One member's part of a team's fit, worked out once per member (the Best 6 search reads it for every team it weighs): [plan], its
 * [PlanCounts] (sets Trick Room, sets Tailwind, fast, fast-mode speed control; one per byte), and its part of [teamWeather]: the
 * weather its ability sets, the weathers its moves set, the weather its ability needs, and per [FieldKind] how far its moves lean on
 * that weather (Weather Ball fits any, so it counts for none). [neutral]: see [weatherNeutral].
 */
class FitPart(val plan: Int, val sets: FieldKind?, val moveSets: List<FieldKind>, val needs: FieldKind?, val lean: DoubleArray, val neutral: Boolean)

internal fun fitPartOf(m: Member): FitPart {
    fun bit(b: Boolean) = if (b) 1 else 0
    val plan = bit(Role.TRICK_ROOM in m.roles) or (bit(Role.TAILWIND in m.roles) shl 8) or (bit(m.planSpeed >= TRICK_ROOM_TOO_FAST) shl 16) or
        (bit(m.scarf || Role.SPEED_DROP in m.roles) shl 24)
    val sets = FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it.weather }
    val needs = FIELD_USER_ABILITIES[m.ability]?.takeIf { (f, w) -> f.weather && w >= 1.0 }?.first
    val lean = DoubleArray(FieldKind.entries.size) { i ->
        val f = FieldKind.entries[i]
        if (!f.weather) 0.0 else m.moves.sumOf { mv -> if (mv.id == "weatherball") 0.0 else FIELD_USER_MOVES[mv.id]?.firstOrNull { it.first == f }?.second ?: 0.0 }
    }
    return FitPart(plan, sets, m.sets.keys.filter { it.weather }, needs, lean, m.ability !in WEATHER_NEGATE && sets == null && needs == null && m.ownWeather == null)
}

/**
 * The rain or sun [m]'s ability brings although nobody else on [team] gains from it: no Pokémon made for it, no Water attack
 * from a Water type in rain, no Fire attack from a Fire type in sun, no move that leans on it. Null when somebody does, and for a Mega,
 * whose weather comes with it.
 */
fun idleWeather(m: Member, team: List<Member>): FieldKind? {
    val f = FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it == FieldKind.RAIN || it == FieldKind.SUN } ?: return null
    if (m.isMega) return null
    val type = if (f == FieldKind.RAIN) "Water" else "Fire"
    return f.takeIf { team.none { o -> o.slot != m.slot && (o.ownWeather == f || (o.uses[f] ?: 0.0) >= 0.5 || type in o.types && o.damaging.any { it.type == type }) } }
}

/**
 * Weather notes: a Cloud Nine or Air Lock pick on a weather team ("Cloud Nine cancels your rain"), a weather pick on a team with
 * one ("Your Cloud Nine cancels its rain"), and a setter whose weather fights the team's own ("Rain and sun setters fight each other").
 */
private fun weatherFit(data: GameData, others: List<Member>, pick: Member): Pair<Reason, Double>? {
    if (pick.weatherNeutral) return null
    fun abilityName(id: String?) = id?.let { data.abilitiesById[it]?.name } ?: "Cloud Nine"
    if (pick.ability in WEATHER_NEGATE) {
        val weather = teamWeather(others)
        if (weather.isNotEmpty()) return Reason("fit:negate", "${abilityName(pick.ability)} cancels your ${weather.first().label}", 0.0, Tone.BAD) to WEATHER_CANCEL_RANK
    }
    val sets = pick.fitPart.sets
    val own = sets ?: pick.ownWeather ?: pick.fitPart.needs ?: return null
    val negator = others.firstOrNull { it.ability in WEATHER_NEGATE }
    if (negator != null) {
        return Reason("fit:negated", "Your ${abilityName(negator.ability)} cancels its ${own.label}", 0.0, Tone.WARN) to WEATHER_FIGHT_RANK
    }
    val rival = others.firstNotNullOfOrNull { m -> m.fitPart.sets?.takeIf { it != sets } }
    if (sets != null && rival != null) return Reason("fit:weather", weatherFightText(rival, sets), 0.0, Tone.BAD) to WEATHER_FIGHT_RANK
    val made = pick.ownWeather
    if (made != null && !teamSetsOwnWeather(pick, others + pick)) return Reason(NO_WEATHER, "Made for ${made.label}, which nobody on your team sets", 0.0, Tone.WARN) to WEATHER_FIGHT_RANK
    return null
}

/**
 * No weather note can touch it: no Cloud Nine or Air Lock, and its ability neither sets nor needs a weather. Its [pickFit] rank then
 * reads only the plan, so the Best 6 search keeps one per plan.
 */
val Member.weatherNeutral: Boolean get() = fitPart.neutral

/** "Rain and sun setters fight each other": the team's weather first. Also the grade's line for two weathers. */
fun weatherFightText(vararg kinds: FieldKind): String =
    kinds.joinToString(" and ") { it.label }.replaceFirstChar { it.uppercase() } + " setters fight each other"

/**
 * A pick's reasons with its [fit] notes: the notes always show, last, and the team reasons fill the rest, [max] lines in all and no
 * text twice.
 */
fun withFit(reasons: List<Reason>, fit: PickFit, max: Int = 3): List<Reason> {
    val notes = fit.notes.take(max - 1)
    val rest = reasons.filter { r -> notes.none { it.text == r.text } }
    return rest.take(max - notes.size) + notes
}

/**
 * Forms a list shows once, as the best of them: a male and female form with their own stats ("Indeedee-M" and "Indeedee-F") share
 * a key, so the form whose stats fit the team wins; every other species is its own.
 */
fun formKey(species: Species): String =
    if (species.baseSpecies in GENDER_SPLIT_BASES) species.baseSpecies + if (species.isMega) ":mega" else "" else species.id

/** The list with the best of a male and female form only ([formKey]), in its order: the form whose stats fit the team stays. */
fun List<Suggestion>.oneFormEach(data: GameData): List<Suggestion> =
    distinctBy { s -> data.speciesById[s.candidate.speciesId]?.let(::formKey) ?: s.candidate.speciesId }
