package app.pokihelp.feature.calc

import androidx.compose.runtime.getValue
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.setsWithFallback
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.Bans
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.pro.prep.FoeRow
import app.pokihelp.core.domain.pro.prep.MetaOptimum
import app.pokihelp.core.domain.pro.prep.MetaPlan
import app.pokihelp.core.domain.pro.prep.MetaSetup
import app.pokihelp.core.domain.pro.prep.MetaSpeed
import app.pokihelp.core.domain.pro.prep.MoveChange
import app.pokihelp.core.domain.pro.prep.SpreadRole
import app.pokihelp.core.domain.pro.prep.metaSecondLine
import app.pokihelp.core.domain.pro.prep.metaSummary
import app.pokihelp.core.domain.pro.prep.optimizeVsMeta
import app.pokihelp.core.domain.brain.usualChoiceItems
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.pro.prep.slotUsageFromMon
import app.pokihelp.feature.teams.megaTeamForm

/** A row of the Max damage card: what it is, the build, what it does, and the build Use applies. */
data class MaxDamageRow(val label: String, val build: String, val result: String, val apply: DamageBuild?)

/** The Max damage card as words. [status]: "Mega: item stays Cameruptite", "Already the most damage" or why nothing changes. */
data class MaxDamageView(val title: String, val status: String?, val rows: List<MaxDamageRow>, val note: String?)

/** The card's words for [inputs]. */
fun maxDamageView(data: GameData, inputs: CalcInputs, usage: BestUsage? = null, checkCancel: () -> Unit = {}): MaxDamageView {
    // Without a usage row nobody knows who runs what: every item is then tried, as a plain calculator does.
    val mine = usage?.let { myUsageMon(data, inputs.attacker, setsWithFallback(it)) }?.let { slotUsageFromMon(data, it, live = false) }
    val r = maxDamage(data, inputs, mine?.let(::usualChoiceItems) ?: CHOICE_ITEMS, checkCancel)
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

/**
 * The calc attacker as an Optimize vs meta setup (S5: the same fields the team's [app.pokihelp.core.domain.pro.prep.metaSetupFor] fills):
 * its moves, the calc's speed mode, whether its job needs Speed, S4's move choice and what players run on it ([usage], else [format]'s row).
 * [bans]: what the user asked not to be suggested for every team.
 */
fun calcMetaSetup(
    data: GameData, inputs: CalcInputs, format: UsageFormat?, keepMoves: Boolean, usage: app.pokihelp.core.domain.brain.SlotUsage? = null,
    bans: Bans = Bans.NONE,
): MetaSetup {
    val side = inputs.attacker
    val moves = vsMetaMoves(data, side, format)
    val speed = vsMetaSpeed(inputs).first
    val speedNeeded = moves.any { it == "tailwind" || it == "icywind" || it == "electroweb" || it == "thunderwave" } && speed != MetaSpeed.TRICK_ROOM
    return MetaSetup(
        side, moves, speed, inputs.field.doubles, speedNeeded = speedNeeded, chooseMoves = !keepMoves,
        usage = usage ?: myUsageMon(data, side, format)?.let { slotUsageFromMon(data, it, live = false) },
        bannedItems = bans.items - setOfNotNull(side.item), bannedMoves = bans.moves,
    )
}

/** The usage row for [side]'s battle form, else its team species'. */
internal fun myUsageMon(data: GameData, side: Side, format: UsageFormat?): app.pokihelp.core.data.meta.UsageMon? {
    val species = data.speciesById[side.speciesId]
    val team = species?.let { if (it.isMega) megaTeamForm(data, it) else it.id }
    return format?.pokemon?.firstOrNull { it.id == side.speciesId } ?: format?.pokemon?.firstOrNull { it.id == team && it.base == null }
}

/** "Close Combat → Knock Off: adds an OHKO on Gholdengo, Kingambit"; a move for an empty place "Knock Off: …"; a dropped move "Swords Dance: dropped …". */
fun moveChangeLine(c: MoveChange): String = "${listOfNotNull(c.from, c.to).joinToString(" → ")}: ${c.reason}"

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
    /** S4: the moveset Use gives it (null: its moves stay), each changed move with why, and what the new moves give up. */
    val moves: List<String>? = null, val moveLines: List<String> = emptyList(), val moveCost: String? = null,
    val moveNames: List<String> = emptyList(),
    /** What the plan gains over the spread it has: foes it OHKOs, and foes that don't OHKO it, before and after. */
    val ohko: Gain = Gain(0, 0), val safe: Gain = Gain(0, 0), val foes: List<MetaFoeLine> = emptyList(),
)
/** A count now and with the plan. */
data class Gain(val now: Int, val new: Int) { val by: Int get() = new - now }
/** One foe of "Each foe": the hit of the spread as it is and with the plan ("62\u201374%" to "80\u201395%"), each null when nothing hits it. */
data class MetaFoeLine(val spriteId: String?, val type: String, val name: String, val before: String?, val after: String?, val text: String)
/** "Adamant · HP 2 · Atk 32 · Spe 32". */
fun spreadWords(nature: Nature, sp: Stats): String = (listOf(nature.displayName) + Stat.entries.filter { sp[it] > 0 }.map { "${it.short} ${sp[it]}" }).joinToString(" · ")

/** Optimize vs meta for the calc: plans for Attack, Balanced and Bulk, the source line and what it assumed. */
data class VsMetaView(val plans: Map<SpreadRole, VsMetaPlanView>, val now: String, val source: String, val speed: String, val notes: List<String>, val top: Int, val nowSpread: String = "")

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
    keepMoves: Boolean = false, bans: Bans = Bans.NONE,
): VsMetaView? {
    // Live first (the speed tiers' usage: ranks as soon as shown), a ranked Pokémon without a live set on its Smogon one.
    val format = usage?.let(::setsWithFallback) ?: return null
    val threats = threatSets(format, data, n)
    val speedWords = vsMetaSpeed(inputs).second
    val side = inputs.attacker
    val setup = calcMetaSetup(data, inputs, format, keepMoves, bans = bans)
    val r: MetaOptimum = optimizeVsMeta(data, setup, threats, CALC_META_ROLES, checkCancel, progress) ?: return null
    fun view(p: MetaPlan): VsMetaPlanView {
        val newMoves = p.moves.takeIf { p.moveChanges.isNotEmpty() }
        return VsMetaPlanView(
            p.role, metaBuildLine(data, p.nature, p.sp, p.item), metaSummary(p, n), metaSecondLine(p), p.rows.map { it.text }, p.nature, p.sp, p.item,
            same = p.nature == side.nature && p.sp == side.sp && p.item == side.item && newMoves == null,
            moves = newMoves, moveLines = p.moveChanges.map(::moveChangeLine), moveCost = p.moveCost,
            moveNames = newMoves.orEmpty().map { data.movesById[it]?.name ?: it },
            ohko = Gain(r.now.ohko, p.ohko), safe = Gain(r.now.notOhkod, p.notOhkod),
            foes = p.rows.map { f ->
                fun hit(x: FoeRow?) = x?.takeIf { it.myMove != null }?.let { formatRange(it.myMin, it.myMax) }
                val sp = data.speciesById[f.speciesId]
                MetaFoeLine(sp?.spriteId, sp?.types?.first() ?: "Normal", f.name, hit(r.now.rows.firstOrNull { it.speciesId == f.speciesId && it.name == f.name }), hit(f), f.text)
            },
        )
    }
    return VsMetaView(
        r.plans.mapValues { view(it.value) }, "Now: ${metaBuildLine(data, side.nature, side.sp, side.item)} · ${metaSummary(r.now, n)}",
        "Top $n · ${metaSourceText(usage)}", speedWords, r.notes, n, spreadWords(side.nature, side.sp),
    )
}
