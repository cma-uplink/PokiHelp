package app.pokihelp.feature.prep

import androidx.compose.runtime.saveable.listSaver
import app.pokihelp.core.domain.pro.prep.CalcCell
import app.pokihelp.core.domain.pro.prep.MassOptions
import app.pokihelp.core.domain.pro.prep.MassRow
import app.pokihelp.core.domain.pro.prep.SpeedCompare
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.speed.Order
import kotlin.math.ceil

/** Whom the stat drops of the test reach. */
enum class DropsOn(val label: String) { BOTH("Both"), YOU("You"), THEM("Them") }

/** What Vs the meta tests against (C14a). [worstFirst]: losses at the top, else the foes by rank. The drops are off by default: the plain matchup. */
data class VsMetaSetup(
    val top: Int = 20, val topSpreads: Boolean = false, val worstFirst: Boolean = false,
    val intimidate: Boolean = false, val icyWind: Boolean = false, val snarl: Boolean = false, val partingShot: Boolean = false, val dropsOn: DropsOn = DropsOn.BOTH,
) {
    val anyDrop: Boolean get() = intimidate || icyWind || snarl || partingShot
    val spreads: Int get() = if (topSpreads) 3 else 1

    /** The mass calc's options for this setup. */
    fun options(doubles: Boolean): MassOptions {
        val me = dropsOn != DropsOn.THEM
        val them = dropsOn != DropsOn.YOU
        return MassOptions(
            doubles, spreads,
            myAtkDrop = intimidate && me, theirAtkDrop = intimidate && them, mySpaDrop = snarl && me, theirSpaDrop = snarl && them,
            myIcyWind = icyWind && me, theirIcyWind = icyWind && them, myPartingShot = partingShot && me, theirPartingShot = partingShot && them,
        )
    }

    companion object {
        val TOPS = listOf(10, 20, 30, 40, 50)

        /** Kept through a rotation and process death. */
        val Saver = listSaver<VsMetaSetup, Any>(
            { listOf(it.top, it.topSpreads, it.worstFirst, it.intimidate, it.icyWind, it.snarl, it.partingShot, it.dropsOn.name) },
            {
                VsMetaSetup(it[0] as Int, it[1] as Boolean, it[2] as Boolean, it[3] as Boolean, it[4] as Boolean, it[5] as Boolean, it[6] as Boolean, DropsOn.valueOf(it[7] as String))
            },
        )
    }
}

/**
 * The test in one line: "Top 20 · 1 spread · 4 attacks", with attacks left out "3 of 4 attacks", then each drop that is on, with whom
 * it reaches when that is one side: "Top 20 · 1 spread · 4 attacks · Intimidate, Snarl on you".
 */
internal fun setupLine(s: VsMetaSetup, enabledMoves: Int, totalMoves: Int, foes: Int = s.top): String {
    val moves = when {
        totalMoves <= 0 -> "No attacks"
        enabledMoves >= totalMoves -> if (totalMoves == 1) "1 attack" else "$totalMoves attacks"
        else -> "$enabledMoves of $totalMoves attacks"
    }
    val drops = listOf(s.intimidate to "Intimidate", s.icyWind to "Icy Wind", s.snarl to "Snarl", s.partingShot to "Parting Shot").filter { it.first }.joinToString(", ") { it.second }
    val on = when (s.dropsOn) { DropsOn.BOTH -> ""; DropsOn.YOU -> " on you"; DropsOn.THEM -> " on them" }
    return "Top $foes · " + (if (s.topSpreads) "3 spreads" else "1 spread") + " · $moves" + if (drops.isEmpty()) "" else " · $drops$on"
}

/** The hits a KO takes with the lowest roll every time: "1 hit", "2 hits"; "5+ hits" when the calc counts no KO. */
internal fun lowRollHits(cell: CalcCell, maxHits: Int = MAX_HITS): String {
    val ko = cell.ko ?: return "$maxHits+ hits"
    val sure = if (ko.chance >= 1.0) ko.hits else maxOf(ko.hits + 1, ceil(100.0 / cell.minPercent).toInt())
    return if (sure > maxHits) "$maxHits+ hits" else if (sure == 1) "1 hit" else "$sure hits"
}

/** The verdict in one line, from the first Pokémon's side. */
internal fun verdictLine(me: String, foe: String, row: MassRow, verdict: Verdict): String = when (verdict) {
    Verdict.WIN -> "$me gets the KO first"
    Verdict.LOSE -> "$foe gets the KO first"
    Verdict.EVEN -> when {
        matchupVerdict(row) != Verdict.EVEN -> "It depends on ${foe}\u2019s set"
        row.myHit?.ko == null && row.theirHit?.ko == null -> "Neither gets a KO"
        else -> "A Speed tie decides"
    }
}

/** Who moves first by name: "Garchomp first" and "154 vs 112", mine first; "Speed tie". */
internal fun speedFirst(me: String, foe: String, s: SpeedCompare): String = when (s.order) {
    Order.FIRST -> "$me first"
    Order.LAST -> "$foe first"
    Order.TIE -> "Speed tie"
}

/** A row's average damage from the chosen side, for the damage line; null when nothing lands. */
internal fun averageDamage(row: MassRow, take: Boolean): Double? =
    (if (take) row.theirHit else row.myHit)?.let { (it.minPercent + it.maxPercent) / 2 }?.takeIf { it.isFinite() && it > 0.0 }
