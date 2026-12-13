package app.pokihelp.feature.dex

import app.pokihelp.core.domain.Nature
import kotlin.math.roundToInt

/** 18.7 -> "On about 1 in 5 ladder teams". */
fun usageHeadline(percent: Double): String =
    if (percent < 1.0) "On fewer than 1 in 100 ladder teams" else "On about 1 in ${(100 / percent).roundToInt()} ladder teams"

/** "Atk 150 → 200": the stat at 0 SP and neutral nature, then now. */
fun spHeader(row: StatRow): String = "${row.stat.short} ${row.zeroSp} → ${row.value}"

fun spCaption(spLeft: Int, maxTotal: Int, nature: Nature?): String =
    "$spLeft of $maxTotal SP left" + (nature?.let { " · ${it.displayName} nature" } ?: "")

/** Handoff: the SP card's info button expands "Champions' version of EVs…". */
fun spInfo(maxPerStat: Int, maxTotal: Int): String =
    "Champions' version of EVs. Each Pokémon has $maxTotal SP to spend, up to $maxPerStat in one stat. " +
        "At level 50, HP = base + SP + 75, and every other stat = (base + SP + 20) × nature (+10%, neutral or −10%). " +
        "This preview isn't saved."
