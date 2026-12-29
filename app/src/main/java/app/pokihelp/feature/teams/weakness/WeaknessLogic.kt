package app.pokihelp.feature.teams.weakness

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.brain.MemberExposure
import app.pokihelp.core.domain.brain.ThreatHit
import app.pokihelp.core.domain.brain.ThreatUse
import app.pokihelp.core.domain.brain.WeaknessDetail
import app.pokihelp.feature.calc.formatRange
import java.util.Locale

/** "×0", "×¼", "×½", "×1", "×2", "×4"; anything else (Dry Skin's 1.25) as a plain number. */
fun timesText(m: Double): String = "×" + when (m) {
    0.0 -> "0"; 0.25 -> "¼"; 0.5 -> "½"; 1.0 -> "1"; 2.0 -> "2"; 4.0 -> "4"
    else -> String.format(Locale.ROOT, "%.2f", m).trimEnd('0').trimEnd('.')
}

/** "×4 Weak", "Neutral", "×½ Resists", "Immune", then " (Levitate)" when the ability changed it. */
fun exposureWords(e: MemberExposure): String {
    val word = when {
        e.multiplier == 0.0 -> "Immune"
        e.multiplier < 1.0 -> "${timesText(e.multiplier)} Resists"
        e.multiplier == 1.0 -> "Neutral"
        else -> "${timesText(e.multiplier)} Weak"
    }
    return word + (e.byAbility?.let { " ($it)" } ?: "")
}

fun exposureTone(m: Double): StatusTone = when {
    m > 1.0 -> StatusTone.BAD
    m == 1.0 -> StatusTone.NEUTRAL
    else -> StatusTone.GOOD
}

/** "Heatran, takes 4 times damage, weak"; "Rotom-Wash, takes no damage, immune, Levitate". */
fun exposureSpoken(name: String, e: MemberExposure): String {
    val m = e.multiplier
    val takes = when (m) {
        0.0 -> "takes no damage"; 0.25 -> "takes a quarter damage"; 0.5 -> "takes half damage"; 1.0 -> "takes normal damage"
        else -> "takes ${timesText(m).drop(1)} times damage"
    }
    val word = when { m == 0.0 -> "immune"; m < 1.0 -> "resists"; m == 1.0 -> "neutral"; else -> "weak" }
    return listOfNotNull(name, takes, word, e.byAbility).joinToString(", ")
}

/** The chips: the team's weak types, plus [extra] (the route's type and the open one) when missing, each once. */
fun chipTypes(detail: WeaknessDetail, vararg extra: String): List<String> = (detail.teamWeakTypes + extra).distinct()

/** "84.0–100.0%": the brain's damage range for one member; its KO words come from the brain's [ThreatHit.text]. */
fun hitRange(hit: ThreatHit): String = formatRange(hit.minPercent, hit.maxPercent)

/** The members of one row: the word they share, and them. */
data class ExposureGroup(val word: String, val tone: StatusTone, val members: List<MemberExposure>)

/** Weak, Neutral, Resists, in this order; a row without members is not drawn. */
fun exposureGroups(members: List<MemberExposure>): List<ExposureGroup> = listOf(
    ExposureGroup("Weak", StatusTone.BAD, members.filter { it.multiplier > 1.0 }),
    ExposureGroup("Neutral", StatusTone.NEUTRAL, members.filter { it.multiplier == 1.0 }),
    ExposureGroup("Resists", StatusTone.GOOD, members.filter { it.multiplier < 1.0 }),
).filter { it.members.isNotEmpty() }

/** The moves Grassy Terrain halves. */
private val HALVED_BY_GRASS = setOf("earthquake", "bulldoze", "magnitude")

/** What the team has against a type already: [name] of the Pokémon [speciesId], and what it does. */
data class TerrainNote(val speciesId: String?, val name: String, val note: String)

/** The member whose terrain already softens [type]: Grassy Terrain against Earthquake and Bulldoze, Misty Terrain against Dragon moves. */
fun terrainLine(data: GameData, team: Team, detail: WeaknessDetail): TerrainNote? {
    fun holder(ability: String, move: String) = team.slots.firstOrNull { it.speciesId != null && (it.ability == ability || move in it.moves) }
    val (slot, name, what) = when (detail.type) {
        "Ground" -> {
            val halved = detail.threats.map { it.moveId }.filter { it in HALVED_BY_GRASS }.distinct().ifEmpty { return null }
            Triple(holder("grassysurge", "grassyterrain"), "Grassy Terrain", halved.joinToString(" and ") { data.movesById[it]?.name ?: it })
        }
        "Dragon" -> Triple(holder("mistysurge", "mistyterrain"), "Misty Terrain", "Dragon moves")
        else -> return null
    }
    return slot?.let { TerrainNote(it.speciesId, name, "Halves $what, you have it") }
}

/** How often [use]'s Pokémon runs its move, from [format]; null when that is not known. */
fun carryShare(use: ThreatUse, format: UsageFormat?): Double? =
    format?.pokemon?.firstOrNull { it.id == use.threat.speciesId }?.moves?.firstOrNull { it.id == use.moveId }?.p

/** The tag on the Threats card: "Sample" only when the threats truly are sample (or unknown), else the real source's short name. */
fun threatsTagLabel(t: BrainThreats?): String = if (t == null || t.isSample) "Sample" else t.short

/** What the weakness screen shows. */
sealed interface WeaknessUi {
    data object Loading : WeaknessUi
    /** An old link: the team or the type is not there. */
    data object NotFound : WeaknessUi
    data class Problem(val title: String, val body: String) : WeaknessUi
    /** [hasMeta]: false when no sample teams could be read; the threats card then says so. */
    data class Ready(val team: Team, val detail: WeaknessDetail, val chips: List<String>, val hasMeta: Boolean, val threats: BrainThreats? = null) : WeaknessUi
}

/** Spec 7.3 edge cases, in order; null means "analyse [type] for [team]". */
fun weaknessProblem(team: Team?, storeError: Boolean, type: String?): WeaknessUi? = when {
    team == null && storeError -> WeaknessUi.Problem("Couldn't read your teams", "Try again in a moment.")
    team == null || type == null -> WeaknessUi.NotFound
    team.slots.none { it.speciesId != null } -> WeaknessUi.Problem("No Pokémon yet", "Add Pokémon to your team first.")
    else -> null
}
