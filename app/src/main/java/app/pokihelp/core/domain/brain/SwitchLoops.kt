package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move

/*
 * Switch loops (guided spec G2, owner 2026-12-27: "pelipper ... is weak to electric so i can switch back into camerupt"). Two members
 * loop when each one safely switches into an attack that threatens the other: Pelipper takes Basculegion's Wave Crash for Camerupt, and
 * Camerupt takes Raichu's Thunderbolt for Pelipper. Read from the switch-in cases against the Top N (the calc, abilities and items
 * counted), never from the type chart alone.
 */

/**
 * [a] and [b] switch into each other: [intoA] is the heaviest case that threatens [a] with [b] as a safe switch-in, [intoB] the heaviest
 * that threatens [b] with [a] as one.
 */
data class SwitchLoop(val a: Member, val b: Member, val intoA: SwitchCase, val intoB: SwitchCase)

/** Pairs at most counted by [SwitchScore.loopCount]: more loops are not more plan. */
const val SWITCH_LOOP_CAP = 2

/** Pairs the Switch-ins row lists at most, the heaviest first. */
const val SWITCH_LOOP_LINES = 3

/** [move] from [att] hits [def] super effectively (its ability and the weather counted): a weakness the loop's partner covers. */
internal fun hitsWeakness(att: Member, move: Move, def: Member): Boolean = def.takesFrom(attackType(att, def, move)) > 1.0

/** The safe pivot of [c] that is [m], or null. */
private fun safePivot(c: SwitchCase, m: Member): Pivot? = c.pivots.firstOrNull { it.member.slot == m.slot && it.safety == SwitchSafety.SAFE }

/**
 * Every loop in [report], the heaviest first (by the lighter of its two cases' threat weights). Both legs hit a weakness: [a] covers an
 * attack [b] is weak to and the other way round, so the pair keeps switching into each other.
 */
fun switchLoops(report: SwitchInReport): List<SwitchLoop> {
    val members = report.cases.map { it.threatened }.distinctBy { it.slot }
    val out = ArrayList<SwitchLoop>()
    for (i in members.indices) for (j in i + 1 until members.size) {
        val a = members[i]
        val b = members[j]
        fun into(x: Member, y: Member) = report.cases.filter { it.threatened.slot == x.slot && safePivot(it, y) != null && hitsWeakness(it.threat.member, it.attack, x) }
            .maxByOrNull { it.threat.weight }
        val intoA = into(a, b) ?: continue
        val intoB = into(b, a) ?: continue
        out += SwitchLoop(a, b, intoA, intoB)
    }
    return out.sortedByDescending { minOf(it.intoA.threat.weight, it.intoB.threat.weight) }
}

/** "Switch loop: Camerupt and Pelipper". */
fun switchLoopLine(l: SwitchLoop): String = "Switch loop: ${l.a.name} and ${l.b.name}"

/**
 * "Pelipper takes Basculegion's Wave Crash (18%) · Camerupt takes Raichu's Thunderbolt: immune (Ground)": what each side switches into.
 */
fun switchLoopDetail(data: GameData, l: SwitchLoop): String {
    fun side(c: SwitchCase, m: Member): String {
        val p = safePivot(c, m) ?: return ""
        val what = if (p.immunity != null) "immune (${immunityName(data, p.immunity)})" else "${p.taken.toInt()}%"
        return "${m.name} takes ${switchAttackName(c)}: $what"
    }
    return side(l.intoA, l.b) + " · " + side(l.intoB, l.a)
}
