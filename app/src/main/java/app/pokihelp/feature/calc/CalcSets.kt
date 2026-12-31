package app.pokihelp.feature.calc

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.SpreadFrom
import app.pokihelp.core.data.meta.spreadSources
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.liveSpreadPaired
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import app.pokihelp.feature.teams.page.LIVE_SET_NOTE
import app.pokihelp.feature.meta.bestShortSource
import app.pokihelp.feature.teams.usageMon
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.ASKING_MOVES
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTeamForm
import app.pokihelp.feature.teams.legalSp
import app.pokihelp.feature.teams.threatSide
import java.util.Locale

/**
 * A team slot (a Showdown paste, a usage set) as a calc side built on [base] (its status and HP stay). A base form holding its
 * Mega Stone becomes the Mega, as the calc lists Megas. The calc's one move is [base]'s move when the set has it, else the
 * set's first move the calc supports. Null when the species can't be used in the calc.
 */
fun calcSideFromSlot(data: GameData, slot: TeamSlot, base: Side? = null): Side? {
    val species = battleSpecies(data, slot)?.takeIf { it.status == "legal" && !it.isBattleOnly } ?: return null
    val supported = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
    val keep = base?.moveId?.takeIf { (it in supported || it in ASKING_MOVES) && it in slot.moves }
    val ability = slot.ability?.takeIf { !species.isMega && it in data.abilitiesById }
    return (base ?: Side(species.id, Nature.SERIOUS, Stats.ZERO, null, null)).copy(
        speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp),
        item = if (species.isMega) species.megaItem else slot.item?.takeIf { isCalcItem(data, it) },
        moveId = keep ?: slot.moves.firstOrNull { it in supported } ?: defaultMoveId(data, species),
        ability = ability, abilityOn = false, hits = null, boost = 0, stages = emptyMap(),
        intimidate = (ability ?: defaultAbility(species)) == "intimidate",
        moveOn = false, stockpiles = 1, helpers = emptyList(),
        shiny = false, setMoves = emptyList(), // pasted, Meta and Counters sets are never the user's own Pokémon
    )
}

/**
 * [slot] as the calc's attacker from a team: [calcSideFromSlot] (a Mega Stone makes the Mega) plus the whole set and shiny. Its
 * Intimidate switch starts off (it would only bite after a Swap). Null when the species can't attack in the calc.
 */
fun calcAttackerFromSlot(data: GameData, slot: TeamSlot): Side? {
    val side = calcSideFromSlot(data, slot) ?: return null
    if (data.speciesById.getValue(side.speciesId) !in attackerRoster(data, calcRoster(data))) return null
    return side.copy(intimidate = false, shiny = slot.shiny, setMoves = slot.moves.filterNotNull())
}

/**
 * [side] with its own teammates as Beat Up's helpers: the first others of the saved team that holds this set. A set without Beat Up,
 * one that already has helpers, or one no team holds stays as it is.
 */
internal fun withTeamHelpers(teams: List<Team>, side: Side, data: GameData): Side {
    if ("beatup" !in side.setMoves || side.helpers.isNotEmpty()) return side
    val base = calcBaseForm(data, data.speciesById[side.speciesId] ?: return side).id
    val team = teams.firstOrNull { t -> t.slots.any { it.speciesId == base && it.moves.filterNotNull() == side.setMoves } } ?: return side
    return side.copy(helpers = team.slots.mapNotNull { it.speciesId }.filter { it != base && it in data.speciesById }.take(maxHelpers(doubles = true)))
}

/** A meta set and the usage it came from (for its source line): [best] itself, or its Smogon [BestUsage.fallback]. */
data class SourcedSet(val side: Side, val from: BestUsage)

/**
 * Data policy (live first, Smogon fallback, a typical build only when neither exists): [side]'s meta set from [best]; for a live
 * Pokémon whose live set is not held yet (loading, or offline with cached ranks) its Smogon set from [BestUsage.fallback]. Null
 * when neither has one: the caller then uses the plain build.
 */
fun sourcedMetaSet(data: GameData, best: BestUsage?, side: Side): SourcedSet? {
    best ?: return null
    best.format?.let { metaSet(data, it, side) }?.let { return SourcedSet(it, best) }
    val fallback = best.fallback ?: return null
    return fallback.format?.let { metaSet(data, it, side) }?.let { SourcedSet(it, fallback) }
}

/** The note under a side holding a [SourcedSet] from the Smogon fallback: "Smogon, Nov 2026 set: its live set isn't loaded yet". */
fun fallbackSetNote(from: BestUsage): String = "${metaSourceText(from)} set: its live set isn't loaded yet"

/** B1: the most used real set for [side]'s Pokémon in [format], on top of [side]; null when the format has no entry for it. */
fun metaSet(data: GameData, format: UsageFormat, side: Side): Side? =
    TopSetMemo.get(data, format, side.speciesId)?.let { calcSideFromSlot(data, keepBaseForm(data, format, side, it), side) }

/**
 * Owner 2026-12-26: a base form picked by hand stays the base form. Its most used set may hold its Mega Stone (Camerupt and
 * Cameruptite), which [calcSideFromSlot] would turn into the Mega; then it takes its most used item that is not a Mega Stone
 * instead, or nothing. A pasted or team set holding the stone still becomes the Mega.
 */
private fun keepBaseForm(data: GameData, format: UsageFormat, side: Side, slot: TeamSlot): TeamSlot {
    val picked = data.speciesById[side.speciesId] ?: return slot
    val stones = megaStones(data)
    if (picked.isMega || slot.item !in stones) return slot
    val next = usageMon(format, side.speciesId)?.items.orEmpty().sortedByDescending { it.p }
        .firstOrNull { it.id == "" || (it.id in data.itemsById && it.id !in data.notInChampionsItems && it.id !in stones) }
        ?.id?.takeIf { it.isNotEmpty() }
    return slot.copy(item = next)
}

/**
 * [side] as a newly picked [species]: its meta set in [format] when there is one, else the counter finder's plain build (spec
 * ruling 16: +nature, 32 SP in the better attack and Speed, no item; a Mega holds its stone). The old Pokémon's item, nature
 * and SP never carry over: they were chosen for it. Status and HP stay, as on any species change.
 */
fun newSpeciesSide(data: GameData, side: Side, species: Species, best: BestUsage?): Side {
    val blank = withSpecies(side, species, data)
    return sourcedMetaSet(data, best, blank)?.side ?: threatSide(data, species).let { blank.copy(nature = it.nature, sp = it.sp, item = it.item) }
}

/** [newSpeciesSide] from one usage format, with no Smogon fallback. */
fun newSpeciesSide(data: GameData, side: Side, species: Species, format: UsageFormat?): Side {
    val blank = withSpecies(side, species, data)
    return format?.let { metaSet(data, it, blank) } ?: threatSide(data, species).let { blank.copy(nature = it.nature, sp = it.sp, item = it.item) }
}

/** buildState asks for both sides' top sets on every slider tick; each species' set is worked out once per format and data. */
private object TopSetMemo {
    private var format: UsageFormat? = null
    private var data: GameData? = null
    private val sets = HashMap<String, TeamSlot?>()

    @Synchronized fun get(data: GameData, format: UsageFormat, speciesId: String): TeamSlot? {
        if (format !== this.format || data !== this.data) { sets.clear(); this.format = format; this.data = data }
        return sets.getOrPut(speciesId) { usageMon(format, speciesId)?.let { topSet(it, data) } } // a live rank alone is no set
    }
}

/** "Smogon, Nov 2026" (the file's own label, as the other screens name it), or "Sample" for the bundled sample file. */
fun metaSourceText(label: String, month: String): String = if (label == SAMPLE_LABEL) SAMPLE_LABEL else "$label, ${monthText(month)}"

/** Where the calc's meta sets come from: "Pokémon Champions Battle Data, updated 22 Dec 2026" when live, else [metaSourceText]. */
fun metaSourceText(b: BestUsage): String =
    if (b.live) bestShortSource(b)!! else metaSourceText(b.label.orEmpty(), b.format?.month.orEmpty())

/**
 * The note for [speciesId]'s set read from live [best]: the ladder's most common choices, or the typical-build wording when its
 * nature and SP are not the ladder's own rows (see liveSpreadPaired). Null for Smogon or sample sets, which carry their source.
 */
fun liveSetNote(data: GameData, best: BestUsage?, speciesId: String): String? {
    if (best?.live != true) return null
    // A ranked Pokémon whose sets are not held yet (the speed tiers' liveSpeedUsage) is on a typical spread too.
    val mon = usageMon(best.format, speciesId) ?: best.format?.pokemon?.firstOrNull { it.id == speciesId } ?: return null
    return if (liveSpreadPaired(mon, data)) LIVE_SET_NOTE else LIVE_GUESS_NOTE
}

/** True when any of [ids]' live sets in [best] took a typical nature and SP instead of the ladder's own rows. */
fun liveSpreadGuessed(data: GameData, best: BestUsage?, ids: Collection<String>): Boolean =
    best?.live == true && ids.any { liveSetNote(data, best, it) == LIVE_GUESS_NOTE }

/** How the meta speed list reads each Pokémon's Speed: the most used spread on Smogon, the ladder's most common choices when live. */
fun metaSpeedSetsNote(data: GameData, best: BestUsage?, m: MetaSpeedShare): String {
    if (best?.live != true) return "Each uses its most used nature and Speed SP, with no boosts."
    val from = spreadSources(data, best, (m.outspeeds + m.ties + m.outspedBy).map { it.id })
    val smogon = SpreadFrom.SMOGON in from
    val typical = SpreadFrom.TYPICAL in from
    val head = "Each uses the most common choices on the ladder, with no boosts."
    return when {
        smogon && typical -> "$head Some use their Smogon spread or a typical nature and SP instead."
        smogon -> "$head Some use their Smogon spread instead."
        typical -> "$head Some have a typical nature and SP instead."
        else -> head
    }
}

/** [side] as a team slot for Showdown text: a Mega is its base form holding the stone, as Showdown writes it. */
fun sideToSlot(data: GameData, side: Side): TeamSlot {
    val species = data.speciesById.getValue(side.speciesId)
    return TeamSlot(
        speciesId = if (species.isMega) megaTeamForm(data, species) else species.id,
        ability = if (species.isMega) null else abilityOf(side, species),
        item = side.item, nature = side.nature, sp = side.sp,
        moves = List(MOVES_PER_SLOT) { if (it == 0) side.moveId else null },
    )
}

/** "32+ Atk" (SP, then + or - when the nature raises or lowers the stat). */
private fun statPart(side: Side, stat: Stat): String {
    val sign = when (stat) { side.nature.plus -> "+"; side.nature.minus -> "-"; else -> "" }
    return "${side.sp[stat]}$sign ${stat.short}"
}

/**
 * The calc as one line in the Smogon calc's style (SP in place of EVs), for sharing, with what changed the number:
 * "+1 32+ Atk Life Orb Garchomp Earthquake vs. 32 HP / 32+ Def Sitrus Berry Incineroar in Sun through Reflect: 95-112 (47.5 - 56%) -- Guaranteed 2HKO".
 * Abilities are named when they changed the result; Foul Play shows the target's Atk.
 */
fun calcShareText(state: CalcUiState, data: GameData): String {
    val i = state.inputs
    val a = i.attacker
    val d = i.defender
    val r = state.result
    val f = calcField(i)
    val effects = r.effects.mapTo(HashSet()) { it.id }
    fun ability(view: SideView) = view.ability.takeIf { it.id in effects }?.let { " ${it.name}" }.orEmpty()
    val foul = state.move.id in TARGET_ATTACK
    // The stage in play: the stepper plus the defender's Intimidate, as the attacker's ability takes it (Smogon writes "-1").
    val stage = data.movesById[a.moveId]?.let { m -> attackerBattler(data, a, m, intimidates(data, d)).boosts[offenseStat(m)] } ?: 0
    val boost = if (foul || stage == 0) "" else if (stage > 0) "+$stage " else "$stage "
    val aStat = if (foul) "" else "${statPart(a, offenseStat(state.move))} "
    val aItem = a.item?.let { " ${itemName(data, it)}" }.orEmpty()
    val dItem = d.item?.let { " ${itemName(data, it)}" }.orEmpty()
    val dStats = "${d.sp.hp} HP / ${statPart(d, defenseStat(state.move))}" + if (foul) " / ${statPart(d, Stat.ATK)}" else ""
    val field = buildList {
        if (f.weather != Weather.NONE) add("in ${enumLabel(f.weather)}")
        if (f.terrain != Terrain.NONE) add("in ${enumLabel(f.terrain)} Terrain")
        if (f.auroraVeil) add("through Aurora Veil") else if (state.move.category == "Physical" && f.reflect) add("through Reflect")
        else if (state.move.category == "Special" && f.lightScreen) add("through Light Screen")
        if (f.helpingHand) add("with Helping Hand")
        if (f.friendGuard) add("with Friend Guard")
        (ALLY_ABILITIES + FIELD_WIDE_ABILITIES).forEach { (id, name) -> if (id in f.fieldAbilities) add("with $name") }
        if (f.crit) add("on a critical hit")
        if (f.doubles && f.spreadHitsMultiple && state.move.target in SPREAD_TARGETS) add("(spread)") // one target: full damage, not a spread hit
    }.joinToString("") { " $it" }
    fun p(x: Double) = String.format(Locale.ROOT, "%.1f", x).removeSuffix(".0")
    return "$boost$aStat${ability(state.attacker).trim().let { if (it.isEmpty()) "" else "$it " }}${aItem.trim().let { if (it.isEmpty()) "" else "$it " }}" +
        "${displayName(state.attacker.species)} ${state.move.name} vs. $dStats${ability(state.defender)}$dItem ${displayName(state.defender.species)}$field: " +
        "${r.min}-${r.max} (${p(r.minPercent)} - ${p(r.maxPercent)}%) -- ${state.verdict.text}"
}
