package app.pokihelp.feature.prep

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.ThreatSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.Goal
import app.pokihelp.core.domain.pro.prep.SpreadPlan
import app.pokihelp.core.domain.pro.prep.optimizeSpread
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.defaultMoveId
import app.pokihelp.feature.calc.withSpecies
import app.pokihelp.feature.speed.SpeedMods
import app.pokihelp.feature.speed.effectiveSpeed
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.bestHit
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.memberSide

/** What a goal asks for. */
enum class GoalKind(val label: String) { SURVIVE("Survive a hit"), KO("KO a Pokémon"), OUTSPEED("Outspeed") }

/** The foe's build: its usage set, or one of the presets. */
enum class FoeBuild(val label: String, val preset: Preset?) {
    TOP("Usual set", null), MAX_ATK("Max Atk", Preset.MAX_ATK), MAX_SPA("Max SpA", Preset.MAX_SPA), BULKY("Bulky", Preset.BULKY), NO_SP("No SP", Preset.NONE),
}

/** The Speed an Outspeed goal counts for the foe. */
enum class FoeSpeed(val label: String) { USUAL("Usual set"), NEUTRAL("Neutral"), HIGHEST("Highest"), SCARF("Choice Scarf"), NUMBER("A number") }

/**
 * The fields of "Add goal" (C16a). [build] and [speed] null: the foe's usage set when it is one of the threats, else Max Atk and the
 * highest Speed. [theirMove] null: the hit that does the most to me. [strict]: always and guaranteed, else 15 of 16 rolls and 50% or more.
 */
data class GoalForm(
    val kind: GoalKind = GoalKind.SURVIVE, val foe: String? = null, val build: FoeBuild? = null, val item: String? = null, val theirMove: String? = null, val myMove: String? = null,
    val hits: Int = 1, val strict: Boolean = true, val speed: FoeSpeed? = null, val number: Int = 150, val myTailwind: Boolean = false, val theirTailwind: Boolean = false,
    val myScarf: Boolean = false, val trickRoom: Boolean = false, val must: Boolean = false,
) {
    /** Another foe: its build, item, move and Speed start again. */
    fun withFoe(id: String) = copy(foe = id, build = null, item = null, theirMove = null, speed = if (speed == FoeSpeed.USUAL) null else speed)
}

/** A goal in the list with the fields it was made from, so a tap can open them again. */
data class GoalEntry(val form: GoalForm, val goal: Goal)

/** A [form] worked out: the foe as the calc sees it, the field its ability brings, the move used, the Speed to beat, and the goal (null while a field is missing). */
internal data class GoalDraft(val foe: Side?, val build: FoeBuild, val field: Field, val moveId: String?, val speed: FoeSpeed, val target: Int?, val goal: Goal?)

/** The foe's Speed for an Outspeed goal; null when [threat] is needed and missing. Tailwind is counted apart. */
internal fun foeSpeedOf(data: GameData, speciesId: String, threat: ThreatSet?, speed: FoeSpeed, number: Int, tailwind: Boolean): Int? {
    val per = data.rules.maxSpPerStat
    fun full(nature: Nature) = statsAt50(data.speciesById.getValue(speciesId).baseStats, Stats(0, 0, 0, 0, 0, per), nature, per).spe
    val base = when (speed) {
        FoeSpeed.USUAL -> threat?.let { threatSpeed(data, it) } ?: return null
        FoeSpeed.NEUTRAL -> full(Nature.SERIOUS)
        FoeSpeed.HIGHEST -> maxSpeed(data, speciesId)
        FoeSpeed.SCARF -> effectiveSpeed(maxSpeed(data, speciesId), SpeedMods(scarf = true))
        FoeSpeed.NUMBER -> number
    }
    return if (tailwind) base * 2 else base
}

/** [form] as a goal for [me], with the foe's usage set from [threats] when that is its build. */
internal fun goalDraft(data: GameData, me: Side, doubles: Boolean, threats: List<ThreatSet>, form: GoalForm): GoalDraft {
    val species = form.foe?.let(data.speciesById::get)
    val threat = species?.let { s -> threats.firstOrNull { battleSpecies(data, it.slot)?.id == s.id || it.mon.id == s.id } }
    val build = (form.build ?: FoeBuild.TOP).let { if (it == FoeBuild.TOP && threat == null) FoeBuild.MAX_ATK else it }
    val foe = when {
        species == null -> null
        build.preset == null -> threat?.let { t -> battleSpecies(data, t.slot)?.let { memberSide(data, t.slot, it) } }
        else -> withSpecies(Side(species.id, build.preset.nature, legalSp(data, build.preset.sp), null, null), species, data)
            .copy(nature = build.preset.nature, sp = legalSp(data, build.preset.sp), item = if (species.isMega) species.megaItem else form.item)
    }
    val field = foe?.let { broughtField(data, it, me, doubles) } ?: Field(doubles = doubles)
    val speed = (form.speed ?: FoeSpeed.USUAL).let { if (it == FoeSpeed.USUAL && threat == null) FoeSpeed.HIGHEST else it }
    val target = if (form.kind == GoalKind.OUTSPEED) species?.let { foeSpeedOf(data, it.id, threat, speed, form.number, form.theirTailwind) } else null
    val moveId = when (form.kind) {
        GoalKind.KO -> form.myMove ?: me.moveId
        GoalKind.OUTSPEED -> null
        GoalKind.SURVIVE -> form.theirMove ?: foe?.let { f ->
            val moves = if (build == FoeBuild.TOP && threat != null) slotMoves(data, threat.slot) else listOfNotNull(defaultMoveId(data, data.speciesById.getValue(f.speciesId)))
            bestHit(data, f, moves, me, doubles)?.move?.id ?: moves.firstOrNull()
        }
    }
    val goal = when (form.kind) {
        GoalKind.SURVIVE -> if (foe == null || moveId == null) null else Goal.Survive(foe.copy(moveId = moveId), form.hits, field, if (form.strict) 0.0 else 1.0 / 16, form.must)
        GoalKind.KO -> if (foe == null || moveId == null) null else Goal.Ko(foe.copy(moveId = null), moveId, form.hits, field, if (form.strict) 1.0 else 0.5, form.must)
        GoalKind.OUTSPEED -> if (species == null || target == null) null else {
            val label = displayName(species) + (if (speed == FoeSpeed.SCARF) " with Choice Scarf" else "") + if (form.theirTailwind) " in Tailwind" else ""
            Goal.Outspeed(target, label, SpeedMods(tailwind = form.myTailwind, scarf = form.myScarf), form.trickRoom, form.must)
        }
    }
    return GoalDraft(foe, build, field, moveId, speed, target, goal)
}

internal fun Goal.withMust(on: Boolean): Goal = when (this) {
    is Goal.Survive -> copy(must = on)
    is Goal.Ko -> copy(must = on)
    is Goal.Outspeed -> copy(must = on)
}

/**
 * A goal in words: "Survive 2 hits: Kingambit's Kowtow Cleave", "2HKO Incineroar with Earthquake", "Outspeed Mega Charizard Y", then what
 * is not the usual: "15 of 16 rolls", the weather it counts, my Tailwind. [short]: only the first part without the move, as a plan lists it.
 */
internal fun goalWords(data: GameData, goal: Goal, short: Boolean = false): String {
    fun move(id: String?) = id?.let { data.movesById[it]?.name ?: it } ?: "?"
    val (first, rest) = when (goal) {
        is Goal.Survive -> {
            val head = "Survive ${goal.hits} ${if (goal.hits == 1) "hit" else "hits"}: ${displayName(data, goal.attacker.speciesId)}"
            (if (short) head else "$head\u2019s ${move(goal.attacker.moveId)}") to (if (goal.maxKoChance > 0.0) " · 15 of 16 rolls" else "") + fieldWords(goal.field)
        }
        is Goal.Ko -> {
            val head = "${if (goal.hits == 1) "OHKO" else "${goal.hits}HKO"} ${displayName(data, goal.defender.speciesId)}"
            (if (short) head else "$head with ${move(goal.moveId)}") to (if (goal.minKoChance < 1.0) " · 50% or more" else "") + fieldWords(goal.field)
        }
        is Goal.Outspeed -> (if (goal.under) "Slower than ${goal.label}" else "Outspeed ${goal.label}") to
            listOfNotNull("Trick Room".takeIf { goal.under }, "my Tailwind".takeIf { goal.mods.tailwind }, "my Choice Scarf".takeIf { goal.mods.scarf }).joinToString("") { " · $it" }
    }
    return if (short) first else first + rest
}

/** "HP 9 · Atk 12 · Def 13 · Spe 32". */
internal fun spWords(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" · ") { "${it.short} ${sp[it]}" }.ifEmpty { "No SP" }

private val STAT_WORDS = mapOf(Stat.HP to "HP", Stat.ATK to "Attack", Stat.DEF to "Defense", Stat.SPA to "Sp. Atk", Stat.SPD to "Sp. Def", Stat.SPE to "Speed")

/** The "Leftover to" value: one stat by its full name, several in order, or nowhere. */
internal fun leftoverWords(order: List<Stat>): String = when (order.size) {
    0 -> "Nothing"
    1 -> STAT_WORDS.getValue(order.single())
    else -> order.joinToString(", ") { it.short }
}

/**
 * The search's answer: [plans] that meet every Must goal, or, when there are none, the plan that meets the most goals ([closest]).
 */
internal data class SpreadAnswer(val plans: List<SpreadPlan>, val closest: SpreadPlan? = null)

internal fun spreadAnswer(data: GameData, me: Side, goals: List<Goal>, order: List<Stat>, checkCancel: () -> Unit = {}): SpreadAnswer {
    val plans = optimizeSpread(data, me, goals, order, checkCancel)
    return SpreadAnswer(plans, if (plans.isEmpty()) optimizeSpread(data, me, goals.map { it.withMust(false) }, order, checkCancel).firstOrNull() else null)
}
