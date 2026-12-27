package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Stat

/**
 * What a nature or Stat Points change does against the top threats (owner 2026-12-26: "every point serves a benchmark"): a Speed line
 * crossed (outspeeds a threat, also under Tailwind; moves before it under Trick Room), a hit survived one more time ("Survives
 * Kingambit's Sucker Punch: 2HKO → 3HKO"), or a KO reached sooner ("2HKOs Rillaboom with Heat Wave (was 3HKO)"). [old] and [new] are
 * the same Pokémon with two sets; [trickRoom]: the team sets Trick Room. Most used threats first, [limit] at most; empty when the
 * change crosses no benchmark, which makes it noise.
 */
fun benchmarks(brain: DefaultTeamBrain, old: TeamSlot, new: TeamSlot, trickRoom: Boolean, limit: Int = 2): List<String> {
    val data = brain.data
    val a = memberFacts(data, old) ?: return emptyList()
    val b = memberFacts(data, new) ?: return emptyList()
    val out = ArrayList<String>()
    // Minimum Speed under Trick Room is a benchmark of its own: it moves first against every Trick Room mirror (the fit's speed rule).
    val minSpeed = trickRoom && b.slow && new.nature.minus == Stat.SPE && new.sp.spe == 0 && b.speed < a.speed
    if (minSpeed) out += "Minimum Speed for Trick Room (Speed ${b.speed}, was ${a.speed})"
    for (th in brain.threats) {
        if (out.size >= limit) break
        if (th.id == b.id) continue
        val line = speedLine(a, b, th, trickRoom) ?: surviveLine(brain, a, b, th) ?: koLine(brain, a, b, th)
        if (line != null) out += line
    }
    return out
}

/** "Outspeeds Kingambit (Speed 81)", "Outspeeds Rillaboom under Tailwind", "Moves before Farigiraf under Trick Room"; null when no line is crossed. */
private fun speedLine(a: Member, b: Member, th: Member, trickRoom: Boolean): String? {
    val s = th.speed
    return when {
        trickRoom && b.slow -> if (b.speed < s && a.speed >= s) "Moves before ${th.name} under Trick Room" else null
        a.speed <= s && b.speed > s -> "Outspeeds ${th.name} (Speed $s)"
        a.speed * 2 <= s && b.speed * 2 > s -> "Outspeeds ${th.name} under Tailwind"
        else -> null
    }
}

/**
 * "Survives Kingambit's Sucker Punch: 2HKO → 3HKO" when the threat's best hit needs one more use on [b] than on [a]. Only from an
 * OHKO or a 2HKO: "5HKO → no KO" changes no battle.
 */
private fun surviveLine(brain: DefaultTeamBrain, a: Member, b: Member, th: Member): String? {
    val before = bestDuelHit(brain.data, th, a, brain.doubles) ?: return null
    val after = bestDuelHit(brain.data, th, b, brain.doubles) ?: return null
    if (hits(before.uses) > MEANINGFUL_HITS || hits(after.uses) <= hits(before.uses)) return null
    // Their move is named only when players run it (liveMove).
    if (!liveMove(brain, th, after.moveId)) return "Survives ${th.name}: ${koWord(before.uses)} → ${koWord(after.uses)}"
    val move = (brain.data.movesById[after.moveId]?.name ?: after.moveId) + hitNote(after)
    return "Survives ${th.name}'s $move: ${koWord(before.uses)} → ${koWord(after.uses)}"
}

/** "2HKOs Rillaboom with Heat Wave (was 3HKO)" when [b]'s best hit needs fewer uses than [a]'s, reaching an OHKO or a 2HKO. */
private fun koLine(brain: DefaultTeamBrain, a: Member, b: Member, th: Member): String? {
    val before = bestDuelHit(brain.data, a, th, brain.doubles)
    val after = bestDuelHit(brain.data, b, th, brain.doubles) ?: return null
    val now = after.uses ?: return null
    if (now > MEANINGFUL_HITS || now >= hits(before?.uses)) return null
    val move = (brain.data.movesById[after.moveId]?.name ?: after.moveId) + hitNote(after)
    return "${koWord(now)}s ${th.name} with $move (was ${koWord(before?.uses)})"
}

private fun hits(uses: Int?): Int = uses ?: Int.MAX_VALUE

/** A KO line counts up to a 2HKO: in Doubles a 3HKO or slower rarely decides who falls first. */
private const val MEANINGFUL_HITS = 2

/** "OHKO", "2HKO", "no KO". */
internal fun koWord(uses: Int?): String = when (uses) { null -> "no KO"; 1 -> "OHKO"; else -> "${uses}HKO" }
