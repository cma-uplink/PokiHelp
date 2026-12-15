package app.pokihelp.core.domain.pro.infer

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.parseSpread
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.feature.teams.abilityIds

/** At most this many sets in a prior (spec 6.1). */
const val MAX_SETS = 1000
/** Sets lighter than this fraction of the heaviest are dropped from a prior. */
const val PRUNE_BELOW = 1e-6
/** Usage lists read: top 8 items and spreads. */
const val TOP_LISTED = 8
/** Floor on the "Other item" and synthetic-spread shares, so an unusual set stays explainable when the file says 0. */
const val MIN_OTHER = 0.02
/** Speed SP of the synthetic spreads. */
val SYNTHETIC_SPEED_SP = listOf(0, 8, 16, 24, 32)
/** Items a Pokémon with no usage entry may hold, at equal share with "Other item" (null = nothing). */
val WIDE_ITEMS: List<String?> = listOf(null, "lifeorb", "choiceband", "choicespecs", "choicescarf", "expertbelt", "focussash", "sitrusberry", "leftovers", "assaultvest")

typealias Spread = Pair<Nature, Stats>

/**
 * One battle form's options, each list normalised with its "other" share to sum 1. [listedItems]: the items the file lists
 * (null = "nothing" was listed); [realSpreads]: spreads read from the file (the rest are synthetic).
 */
data class FormOptions(
    val formId: String, val weight: Double,
    val items: List<Pair<String?, Double>>, val otherItem: Double, val listedItems: Set<String?>,
    val abilities: List<Pair<String, Double>>,
    val spreads: List<Pair<Spread, Double>>, val realSpreads: Set<Spread>,
    val moves: List<Share>,
)

/**
 * The 15 synthetic spreads (spec 6.1): Speed SP x a Speed-raising, neutral or Speed-lowering nature that raises the higher attacking
 * stat; 32 SP in that stat; HP takes what is left up to the cap, then the weaker defence.
 */
fun syntheticSpreads(form: Species, rules: Rules): List<Spread> {
    val b = form.baseStats
    val physical = b.atk >= b.spa
    val natures = if (physical) listOf(Nature.JOLLY, Nature.ADAMANT, Nature.BRAVE) else listOf(Nature.TIMID, Nature.MODEST, Nature.QUIET)
    val cap = rules.maxSpPerStat
    return SYNTHETIC_SPEED_SP.flatMap { s ->
        val spe = minOf(s, cap)
        val atk = minOf(cap, rules.maxSpTotal - spe)
        val hp = minOf(cap, rules.maxSpTotal - spe - atk)
        val def = minOf(cap, rules.maxSpTotal - spe - atk - hp)
        val weakerDef = if (b.def <= b.spd) Stat.DEF else Stat.SPD
        val sp = Stats(
            hp = hp, atk = if (physical) atk else 0, def = if (weakerDef == Stat.DEF) def else 0,
            spa = if (physical) 0 else atk, spd = if (weakerDef == Stat.SPD) def else 0, spe = spe,
        )
        natures.map { it to sp }
    }
}

private fun <K> normalised(xs: List<Pair<K, Double>>): List<Pair<K, Double>> {
    val sum = xs.sumOf { it.second }
    return if (sum <= 0.0) xs.map { it.first to 1.0 / xs.size } else xs.map { it.first to it.second / sum }
}

/** A usage entry's options; null when its species is not in [data]. [stones]: every Mega Stone (a base entry can't hold one). */
fun formOptions(data: GameData, mon: UsageMon, weight: Double, stones: Set<String>): FormOptions? {
    val form = data.speciesById[mon.id] ?: return null
    val (items, other, listed) = if (form.isMega && form.megaItem != null) {
        Triple(listOf<Pair<String?, Double>>(form.megaItem to 1.0), 0.0, setOf<String?>(form.megaItem))
    } else {
        val top = mon.items.sortedByDescending { it.p }.take(TOP_LISTED)
        val usable = top.filter { it.id == "" || it.id in data.itemsById && it.id !in data.notInChampionsItems && it.id !in stones }
        val dropped = top.filter { it !in usable }.sumOf { it.p }
        val merged = usable.groupBy { it.id.ifEmpty { null } }.map { (id, s) -> id to s.sumOf { it.p } }
        val all = normalised(merged + (null to maxOf(MIN_OTHER, mon.otherItems + dropped)))
        Triple(all.dropLast(1), all.last().second, merged.mapTo(LinkedHashSet()) { it.first })
    }
    val abilities = if (form.isMega) listOf(form.abilities.slot0 to 1.0) else {
        val legal = abilityIds(form)
        normalised(mon.abilities.filter { it.id in legal }.groupBy { it.id }.map { (id, s) -> id to s.sumOf { it.p } }.ifEmpty { legal.map { it to 1.0 } })
    }
    val read = mon.spreads.sortedByDescending { it.p }.take(TOP_LISTED).mapNotNull { s -> parseSpread(s.spread, data.rules)?.let { it to s.p } }
    val real = read.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
    val synthetic = syntheticSpreads(form, data.rules)
    val synthShare = maxOf(MIN_OTHER, mon.otherSpreads) / synthetic.size
    // A synthetic spread equal to a listed one adds its share to it.
    val spreads = LinkedHashMap(real)
    synthetic.forEach { spreads.merge(it, synthShare, Double::plus) }
    return FormOptions(
        form.id, weight, items, other, listed, abilities, normalised(spreads.toList()), real.keys,
        mon.moves.filter { it.id.isNotEmpty() && it.id in data.movesById },
    )
}

/** Wide options for a species with no usage entry: [WIDE_ITEMS] plus "Other item" at equal share, its abilities, the synthetic spreads. */
fun wideOptions(data: GameData, species: Species): FormOptions {
    val items = WIDE_ITEMS.filter { it == null || it in data.itemsById }
    val share = 1.0 / (items.size + 1)
    val abilities = abilityIds(species)
    val spreads = syntheticSpreads(species, data.rules).distinct()
    return FormOptions(
        species.id, 1.0, items.map { it to share }, share, items.toSet(), abilities.map { it to 1.0 / abilities.size },
        spreads.map { it to 1.0 / spreads.size }, emptySet(), emptyList(),
    )
}

/** p(f, i, a, x) = w_f p(i) p(a) p(x) over [forms], merged, pruned below [PRUNE_BELOW] of the heaviest, capped at [MAX_SETS], summing to 1. */
fun priorSets(forms: List<FormOptions>): List<Weighted<SetGuess>> {
    val out = LinkedHashMap<SetGuess, Double>()
    for (f in forms) {
        val items = f.items.map { Triple(it.first, it.second, false) } + listOfNotNull(Triple(null, f.otherItem, true).takeIf { f.otherItem > 0.0 })
        for ((item, pi, other) in items) for ((ability, pa) in f.abilities) for ((spread, px) in f.spreads) {
            val p = f.weight * pi * pa * px
            if (p <= 0.0) continue
            val set = SetGuess(f.formId, item, ability, spread.first, spread.second, synthetic = other || spread !in f.realSpreads)
            out.merge(set, p, Double::plus)
        }
    }
    val top = out.values.maxOrNull() ?: return emptyList()
    val kept = out.entries.filter { it.value >= top * PRUNE_BELOW }.sortedByDescending { it.value }.take(MAX_SETS)
    val sum = kept.sumOf { it.value }
    return kept.map { Weighted(it.key, it.value / sum) }
}
