package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.MOVES_PER_SLOT
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.core.domain.damage.offenseStat
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.legalSp
import java.util.Locale

/**
 * A team slot (a Showdown paste, a usage set) as a calc side built on [base] (its status and HP stay). A base form holding its
 * Mega Stone becomes the Mega, as the calc lists Megas. The calc's one move is [base]'s move when the set has it, else the
 * set's first move the calc supports. Null when the species can't be used in the calc.
 */
fun calcSideFromSlot(data: GameData, slot: TeamSlot, base: Side? = null): Side? {
    val species = battleSpecies(data, slot)?.takeIf { it.status == "legal" && !it.isBattleOnly } ?: return null
    val supported = moveOptions(data, species).filter { it.supported }.mapTo(HashSet()) { it.move.id }
    val keep = base?.moveId?.takeIf { it in supported && it in slot.moves }
    val ability = slot.ability?.takeIf { !species.isMega && it in data.abilitiesById }
    return (base ?: Side(species.id, Nature.HARDY, Stats.ZERO, null, null)).copy(
        speciesId = species.id, nature = slot.nature, sp = legalSp(data, slot.sp),
        item = if (species.isMega) species.megaItem else slot.item?.takeIf { isCalcItem(data, it) },
        moveId = keep ?: slot.moves.firstOrNull { it in supported } ?: defaultMoveId(data, species),
        ability = ability, abilityOn = false, hits = null, boost = 0,
        intimidate = (ability ?: defaultAbility(species)) == "intimidate",
    )
}

/** B1: the most used real set for [side]'s Pokémon in [format], on top of [side]; null when the format has no entry for it. */
fun metaSet(data: GameData, format: UsageFormat, side: Side): Side? {
    val mon = format.pokemon.firstOrNull { it.id == side.speciesId } ?: return null
    return topSet(mon, data)?.let { calcSideFromSlot(data, it, side) }
}

/** "Showdown ladder, Nov 2026", or "Sample" for the bundled sample file. */
fun metaSourceText(label: String, month: String): String = if (label == SAMPLE_LABEL) SAMPLE_LABEL else "Showdown ladder, ${monthText(month)}"

/** [side] as a team slot for Showdown text: a Mega is its base form holding the stone, as Showdown writes it. */
fun sideToSlot(data: GameData, side: Side): TeamSlot {
    val species = data.speciesById.getValue(side.speciesId)
    return TeamSlot(
        speciesId = if (species.isMega) species.baseSpecies else species.id,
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
 * The calc as one line in the Smogon calc's style (SP in place of EVs), for sharing:
 * "+1 32+ Atk Life Orb Garchomp Earthquake vs. 32 HP / 32+ Def Sitrus Berry Incineroar: 95-112 (47.5 - 56%) -- Guaranteed 2HKO".
 */
fun calcShareText(state: CalcUiState, data: GameData): String {
    val a = state.inputs.attacker
    val d = state.inputs.defender
    val r = state.result
    val boost = if (a.boost > 0) "+${a.boost} " else if (a.boost < 0) "${a.boost} " else ""
    val aItem = a.item?.let { " ${itemName(data, it)}" }.orEmpty()
    val dItem = d.item?.let { " ${itemName(data, it)}" }.orEmpty()
    val def = defenseStat(state.move)
    fun p(x: Double) = String.format(Locale.ROOT, "%.1f", x).removeSuffix(".0")
    return "$boost${statPart(a, offenseStat(state.move))}$aItem ${state.attacker.species.name} ${state.move.name} vs. " +
        "${d.sp.hp} HP / ${statPart(d, def)}$dItem ${state.defender.species.name}: ${r.min}-${r.max} (${p(r.minPercent)} - ${p(r.maxPercent)}%) -- ${state.verdict.text}"
}
