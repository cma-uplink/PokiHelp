package app.pokihelp.feature.calc

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.setsWithFallback
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.MetaOptimum
import app.pokihelp.core.domain.pro.prep.MetaPlan
import app.pokihelp.core.domain.pro.prep.MetaSetup
import app.pokihelp.core.domain.pro.prep.MetaSpeed
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.metaSecondLine
import app.pokihelp.core.domain.pro.prep.metaSummary
import app.pokihelp.core.domain.pro.prep.optimizeVsMeta
import app.pokihelp.feature.teams.megaTeamForm

/** A row of the Max damage card: what it is, the build, what it does, and the build Use applies. */
data class MaxDamageRow(val label: String, val build: String, val result: String, val apply: DamageBuild?)

/** The Max damage card as words. [status]: "Mega: item stays Cameruptite", "Already the most damage" or why nothing changes. */
data class MaxDamageView(val title: String, val status: String?, val rows: List<MaxDamageRow>, val note: String?)

/** The card's words for [inputs]. */
fun maxDamageView(data: GameData, inputs: CalcInputs, checkCancel: () -> Unit = {}): MaxDamageView {
    val r = maxDamage(data, inputs, checkCancel)
    val a = inputs.attacker
    val move = data.movesById.getValue(a.moveId!!).name
    val foe = displayName(data.speciesById.getValue(inputs.defender.speciesId))
    val title = "Max damage: $move into $foe"
    val notes = buildList {
        if (r.accuracy < 1.0) add("${Math.round(r.accuracy * 100)}% to hit")
        if (r.bothFoes) add("both foes, ×0.75 each")
        addAll(r.notes)
    }.joinToString(" · ").ifEmpty { null }
    if (r.immune) return MaxDamageView(title, "No effect: no build changes that", emptyList(), null)
    val best = r.best ?: return MaxDamageView(title, null, emptyList(), notes)
    val rows = buildList {
        add(MaxDamageRow("Most damage", damageBuildLine(data, best, r.stat), damageBuildResult(best), best.takeIf { !r.alreadyBest }))
        r.fewest?.let { f ->
            val tier = if (r.fewestHits == 1) "OHKO" else "2HKO"
            add(MaxDamageRow("Fewest SP for a sure $tier", damageBuildLine(data, f, r.stat), "${damageBuildResult(f)} · SP left ${f.spLeft}", f))
        }
        r.mega?.let { m -> add(MaxDamageRow("With its Mega Stone", damageBuildLine(data, m, r.stat, mega = true), damageBuildResult(m), m)) }
    }
    val status = when {
        r.stat == null -> "$move uses the target's Attack: only the item changes it"
        r.alreadyBest -> "Already the most damage"
        r.fewestHits == null -> "No sure OHKO or 2HKO with any build"
        else -> null
    }
    return MaxDamageView(title, status, rows, notes)
}

/** The moves Optimize vs meta uses: the set's own, else the ladder's most used set for this Pokémon, with the calc's move. */
fun vsMetaMoves(data: GameData, side: Side, format: UsageFormat?): List<String> {
    if (side.setMoves.isNotEmpty()) return (side.setMoves + listOfNotNull(side.moveId)).distinct()
    val species = data.speciesById[side.speciesId]
    val team = species?.let { if (it.isMega) megaTeamForm(data, it) else it.id }
    val mon = format?.pokemon?.firstOrNull { it.id == side.speciesId } ?: format?.pokemon?.firstOrNull { it.id == team && it.base == null }
    val moves = mon?.let { topSet(it, data) }?.moves?.filterNotNull().orEmpty()
    return (listOfNotNull(side.moveId) + moves).distinct()
}

/** How Optimize vs meta reads Speed for the calc attacker, and the words for it. */
fun vsMetaSpeed(inputs: CalcInputs): Pair<MetaSpeed, String> {
    val a = inputs.attacker
    return when {
        inputs.trickRoom -> MetaSpeed.TRICK_ROOM to "Speed: Trick Room (on in the calc)"
        inputs.tailwind -> MetaSpeed.TAILWIND to "Speed: Tailwind (on in the calc)"
        a.nature.minus == Stat.SPE && a.sp.spe == 0 -> MetaSpeed.TRICK_ROOM to "Speed: Trick Room (its −Speed nature and 0 Speed SP)"
        else -> MetaSpeed.PLAIN to "Speed: no Trick Room or Tailwind"
    }
}

/** One role's plan in words, and the build Use spread applies. */
data class VsMetaPlanView(
    val role: SpreadRole, val build: String, val summary: String, val extra: String?, val rows: List<String>, val nature: Nature, val sp: Stats, val item: String?, val same: Boolean,
)

/** Optimize vs meta for the calc: plans for Attack, Balanced and Bulk, the source line and what it assumed. */
data class VsMetaView(val plans: Map<SpreadRole, VsMetaPlanView>, val now: String, val source: String, val speed: String, val notes: List<String>, val top: Int)

/** The three calc modes: Attack, Balanced and Bulk. */
val CALC_META_ROLES = listOf(SpreadRole.OFFENSE, SpreadRole.BALANCED, SpreadRole.DEFENSIVE)

/** The calc's labels for [CALC_META_ROLES]. */
val CALC_META_LABELS = listOf("Attack", "Balanced", "Bulk")

/** "Quiet · HP 32 · Def 2 · SpA 32 · Life Orb". */
fun metaBuildLine(data: GameData, nature: Nature, sp: Stats, item: String?): String =
    (listOf(nature.displayName) + Stat.entries.filter { sp[it] > 0 }.map { "${it.short} ${sp[it]}" } + itemName(data, item)).joinToString(" · ")

/** Optimize vs meta for the calc attacker of [inputs] against the top [n] of [usage]; null without usage, a move or foes. */
fun vsMetaView(
    data: GameData, inputs: CalcInputs, usage: BestUsage?, n: Int, checkCancel: () -> Unit = {}, progress: (Float) -> Unit = {},
): VsMetaView? {
    // Live first (the speed tiers' usage: ranks as soon as shown), a ranked Pokémon without a live set on its Smogon one.
    val format = usage?.let(::setsWithFallback) ?: return null
    val threats = threatSets(format, data, n)
    val (speed, speedWords) = vsMetaSpeed(inputs)
    val side = inputs.attacker
    val setup = MetaSetup(side, vsMetaMoves(data, side, format), speed, inputs.field.doubles)
    val r: MetaOptimum = optimizeVsMeta(data, setup, threats, CALC_META_ROLES, checkCancel, progress) ?: return null
    fun view(p: MetaPlan) = VsMetaPlanView(
        p.role, metaBuildLine(data, p.nature, p.sp, p.item), metaSummary(p, n), metaSecondLine(p), p.rows.map { it.text }, p.nature, p.sp, p.item,
        same = p.nature == side.nature && p.sp == side.sp && p.item == side.item,
    )
    return VsMetaView(
        r.plans.mapValues { view(it.value) }, "Now: ${metaBuildLine(data, side.nature, side.sp, side.item)} · ${metaSummary(r.now, n)}",
        "Top $n · ${metaSourceText(usage)}", speedWords, r.notes, n,
    )
}
