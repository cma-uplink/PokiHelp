package app.pokihelp.feature.dex

import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.weaknessLabel
import app.pokihelp.core.domain.ALL_TYPES
import kotlin.math.roundToInt

/** 18.7 -> "On about 1 in 5 ladder teams". */
fun usageHeadline(percent: Double): String =
    if (percent < 1.0) "On fewer than 1 in 100 ladder teams" else "On about 1 in ${(100 / percent).roundToInt()} ladder teams"

/** "32 of 66 SP": the Stat Points spent, at the end of the Stat Points label (the Stats tab's and the team slot editor's). */
fun spSpent(total: Int, maxTotal: Int): String = "$total of $maxTotal SP"

/**
 * What the Stats tab's Stat Points "?" opens: "Champions' version of EVs…", the level-50 formula, and a worked example for a
 * base 100 stat with [maxPerStat] SP (the same sums as `statsAt50`).
 */
fun spHelp(maxPerStat: Int, maxTotal: Int): HelpTopic {
    val raw = 100 + maxPerStat + 20
    return HelpTopic(
        "Stat Points",
        listOf(
            "Champions' version of EVs.",
            "Each Pokémon has $maxTotal SP to spend, up to $maxPerStat in one stat.",
            "At level 50, HP = base + SP + 75, and every other stat = (base + SP + 20) × nature (+10%, neutral or −10%).",
            "On the bars, green is your Stat Points, orange what the nature adds and red what it takes away.",
            "This preview isn't saved.",
        ),
        "Base 100 Speed and $maxPerStat SP: 100 + $maxPerStat + 20 = $raw at level 50, or ${raw * 110 / 100} with a nature that raises Speed.",
    )
}

/**
 * What the Matchups tab's "Damage taken" "?" opens: how many types hit [name] for neutral damage (those not in [groups]), the
 * ability rule, and the first listed hit as the example ("Ice hits Garchomp for ×4.").
 */
fun matchupHelp(groups: List<Pair<Double, List<String>>>, name: String): HelpTopic {
    val neutral = ALL_TYPES.size - groups.sumOf { it.second.size }
    val first = groups.firstOrNull { it.second.isNotEmpty() }
    return HelpTopic(
        "Damage taken",
        listOf("Neutral (×1) from the other $neutral types.", ABILITY_RULE_NOTE),
        if (first == null) "Every type hits $name for ×1." else "${first.second.first()} hits $name for ${weaknessLabel(first.first).first}.",
    )
}
