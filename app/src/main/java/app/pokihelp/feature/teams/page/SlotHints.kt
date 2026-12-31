package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.SpreadFrom
import app.pokihelp.core.data.meta.TOP_THREATS
import app.pokihelp.core.data.meta.setsWithFallback
import app.pokihelp.core.data.meta.spreadSources
import app.pokihelp.core.data.meta.threatSets
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.data.TEAM_FOE_COUNT_DEFAULT
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.FINAL_GAMBIT
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.speedPlan
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.damage.defenseStat
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.bulkToSurvive
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.koWithin
import app.pokihelp.feature.meta.rememberSpeedUsage
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.usageSourceLabel
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/*
 * The slot sheet's two meta lines under the Stat Points slider (Wisp ideas spec, 2 and 3): how this Speed sits in the meta, and
 * the SP to survive the most used threat that KOs this slot now. Both read the same usage (live with Smogon fallback).
 */

/** Only a threat this high in the list earns the "No spread survives" line; lower ones stay quiet. */
internal const val IMPOSSIBLE_TOP = 5

/**
 * "Faster than Garchomp and 11 of the top 50": how many of the compared meta Pokémon this Speed beats, led by the fastest of them (the
 * most used on equal Speed), then the ties (" · ties 2"). [trickRoom]: the slow side of a Trick Room team counts the faster ones instead
 * ("Slower than 12 of the top 50"). One, none and all read as words. Null when nothing was compared.
 */
internal fun speedLine(share: MetaSpeedShare, trickRoom: Boolean): String? {
    val n = share.total
    if (n == 0) return null
    val count = if (trickRoom) share.outspedBy.size else share.outspeeds.size
    val best = if (trickRoom || count == 0 || count == n) null else share.outspeeds.maxByOrNull { it.speed }?.name
    val many = when {
        count == 0 -> "none of the top $n"
        count == n -> "all of the top $n"
        best == null -> "$count of the top $n"
        count == 1 -> "$best in the top $n"
        else -> "$best and ${count - 1} of the top $n"
    }
    val ties = if (share.ties.isEmpty()) "" else " · ties ${share.ties.size}"
    return (if (trickRoom) "Slower than " else "Faster than ") + many + ties
}

/** [slot]'s battle Speed, a held Choice Scarf counted; null for an empty slot or one the data lacks. */
internal fun slotSpeed(data: GameData, slot: TeamSlot): Int? = memberFacts(data, slot)?.speed

/** Slot [index] is a slow member of a Trick Room team ([speedPlan]): its Speed line counts who it moves before under Trick Room. */
internal fun trickRoomSlot(data: GameData, slots: List<TeamSlot>, index: Int): Boolean {
    val me = slots.getOrNull(index)?.let { memberFacts(data, it) } ?: return false
    return me.slow && speedPlan(slots.mapNotNull { memberFacts(data, it) }) == SpeedPlan.TRICK_ROOM
}

/** A meta threat for the survive hint: its shown name and its most used set. The list is by usage rank, most used first. */
internal data class ThreatPick(val name: String, val slot: TeamSlot)

/** What the survive line says about one threat's best hit. */
internal sealed interface SurviveHint {
    val threat: String
    val move: String

    /** [sp]: the slot's whole spread after the change; [change]: what moves, "+4 HP" or "+6 HP and −4 Def" ([spChange]). */
    data class Plan(override val threat: String, override val move: String, val change: String, val sp: Stats) : SurviveHint

    /** No spread in the SP budget survives it. */
    data class Impossible(override val threat: String, override val move: String) : SurviveHint
}

internal fun surviveText(h: SurviveHint): String = when (h) {
    is SurviveHint.Plan -> "Survives ${h.threat}’s ${h.move} with ${h.change}"
    is SurviveHint.Impossible -> "No spread survives ${h.threat}’s ${h.move}"
}

/** What a spread moves from [from] to [to]: "+4 HP", "+6 HP and −4 Def"; what is added comes first. */
internal fun spChange(from: Stats, to: Stats): String =
    Stat.entries.map { it to to[it] - from[it] }.filter { it.second != 0 }.sortedBy { it.second < 0 }
        .joinToString(" and ") { (s, d) -> (if (d > 0) "+" else "−") + "${kotlin.math.abs(d)} ${s.short}" }

/**
 * The line for a threat at list place [rank] (0 = most used) whose hit KOs the slot now. [plan]: [bulkToSurvive]'s spread, or null
 * when none survives. It re-splits HP and [stat] from zero, so either may go up or down (the line says what moves). Null (no line) when the plan is today's HP and [stat] (it survives
 * already), or when an impossible threat is below the top five.
 */
internal fun surviveOutcome(threat: String, move: String, rank: Int, current: Stats, plan: Stats?, stat: Stat): SurviveHint? {
    if (plan == null) return if (rank < IMPOSSIBLE_TOP) SurviveHint.Impossible(threat, move) else null
    return if (plan.hp == current.hp && plan[stat] == current[stat]) null else SurviveHint.Plan(threat, move, spChange(current, plan), plan)
}

/**
 * The survive line for [slot] against [threats] (by usage rank): the first threat whose strongest hit (highest max %) can KO the
 * slot in one hit now, as the calc sees both sets, with no Intimidate. Null when none can, or see [surviveOutcome]. The plan keeps
 * the slot's nature and every other SP, and never spends past the SP budget.
 * [checkCancel] runs before every trial calc: the search runs many calcs, off the main thread.
 */
internal fun surviveHint(data: GameData, slot: TeamSlot, threats: List<ThreatPick>, doubles: Boolean, checkCancel: () -> Unit = {}): SurviveHint? {
    val form = battleSpecies(data, slot) ?: return null
    val me = memberSide(data, slot, form).copy(intimidate = false)
    threats.forEachIndexed { rank, t ->
        checkCancel()
        val theirForm = battleSpecies(data, t.slot) ?: return@forEachIndexed
        val them = memberSide(data, t.slot, theirForm).copy(intimidate = false)
        val field = broughtField(data, them, me, doubles)
        val best = t.slot.moves.filterNotNull().distinct().mapNotNull(data.movesById::get).filter(::calcSupports)
            .map { m -> m to damageOf(data, CalcInputs(them.copy(moveId = m.id), me, field)) }
            .filter { it.second.effectiveness > 0.0 }
            .maxByOrNull { it.second.maxPercent } ?: return@forEachIndexed
        val move = best.first
        val inputs = CalcInputs(them.copy(moveId = move.id), me, field)
        if (koWithin(data, inputs, 1) == 0.0) return@forEachIndexed
        val plan = bulkToSurvive(data, inputs, 1, me.nature, checkCancel = checkCancel)
        // Final Gambit deals the user's HP: a spread that takes HP away is no help to it.
        if (FINAL_GAMBIT in slot.moves && plan != null && plan.hp < me.sp.hp) return null
        return surviveOutcome(t.name, move.name, rank, me.sp, plan, defenseStat(move))
    }
    return null
}

/** How long the slider must rest before the survive search starts again: a drag asks once, at the end. */
private const val HINT_SETTLE_MS = 300L

/** The lines under the Stat Points: the Speed line ([ahead]: it beats somebody), the survive hint, and the usage both read. */
internal data class SlotHints(val speed: String? = null, val ahead: Boolean = false, val survive: SurviveHint? = null, val source: String? = null)

/** [SlotHints] from the shown meta: live first (data policy), the user's Top N of the ladder as soon as its ranks are shown, from cached sets only. */
@Composable
internal fun rememberSlotHints(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean): SlotHints {
    val slot = slots.getOrNull(index) ?: return SlotHints()
    val container = LocalAppContainer.current
    // The user's own Top N, as the Set check beside it counts.
    val top by remember(container) { container.preferences.teamFoeCount }.collectAsStateWithLifecycle(TEAM_FOE_COUNT_DEFAULT)
    val best = rememberSpeedUsage(data, doubles, top) ?: return SlotHints()
    val format = best.format ?: return SlotHints()
    val trickRoom = remember(data, slots, index) { trickRoomSlot(data, slots, index) }
    val share by produceState<MetaSpeedShare?>(null, data, slot, format, top) {
        value = withContext(Dispatchers.Default) { slotSpeed(data, slot)?.let { s -> MetaSpeed.outspeedShare(s, data, format, top) } }
    }
    // Keyed on the slot itself: a change cancels the search under way (produceState's scope), and a new one waits for the slider to rest.
    val hint by produceState<SurviveHint?>(null, data, slot, format, doubles) {
        value = null
        delay(HINT_SETTLE_MS)
        value = withContext(Dispatchers.Default) {
            // Live sets first; a ranked Pokémon whose live set is not held yet uses its Smogon set (setsWithFallback), never a moveless one.
            val threats = threatSets(setsWithFallback(best) ?: format, data, TOP_THREATS).map { ThreatPick(it.label, it.slot) }
            surviveHint(data, slot, threats, doubles) { ensureActive() }
        }
    }
    // Names what the lines used: live Battle Data (with the typical-spread note when some top-50 sets are not held yet), else Smogon.
    val source = remember(best, share) { best.label?.let { speedSourceLabel(usageSourceLabel(best.live, best.updated, it, format), data, best, share) } }
    return SlotHints(share?.let { speedLine(it, trickRoom) }, share?.let { if (trickRoom) it.outspedBy.isNotEmpty() else it.outspeeds.isNotEmpty() } == true, hint, source)
}

/** The hints as lines (T10): "✓" for what this spread already does, "!" for what is one small step away, with its "Apply". */
@Composable
internal fun SlotHintRows(hints: SlotHints, onApply: (Stats) -> Unit) = Column {
    hints.speed?.let { HintRow(if (hints.ahead) StatusTone.GOOD else StatusTone.NEUTRAL, it, 24.dp) }
    hints.survive?.let { h ->
        val plan = h as? SurviveHint.Plan
        HintRow(surviveTone(h), surviveText(h), if (plan != null) 40.dp else 24.dp) {
            if (plan != null) PixelButton(
                "Apply", { onApply(plan.sp) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1,
                spokenText = "Apply: ${surviveText(h)}", feedback = Feedback.Success,
            )
        }
    }
}

/**
 * [label] for the speed line, saying where the spreads came from when not all are the ladder's own (spreadSources): live Pokémon
 * whose sets are not held yet run their Smogon spread ([SMOGON_SPREADS]), else a typical one ([TYPICAL_SPREADS]).
 */
internal fun speedSourceLabel(label: String, data: GameData, best: BestUsage, share: MetaSpeedShare?): String {
    val ids = share?.let { (it.outspeeds + it.ties + it.outspedBy).map { e -> e.id } }.orEmpty()
    val from = spreadSources(data, best, ids)
    val notes = listOfNotNull(SMOGON_SPREADS.takeIf { SpreadFrom.SMOGON in from }, TYPICAL_SPREADS.takeIf { SpreadFrom.TYPICAL in from })
    return (listOf(label) + notes).joinToString(" · ")
}

internal const val SMOGON_SPREADS = "some spreads from Smogon"
internal const val TYPICAL_SPREADS = "some spreads typical"

/** The survive line's mark: "!" when a re-split can make it survive (Apply), the triangle when no spread can. */
internal fun surviveTone(h: SurviveHint): StatusTone = when (h) {
    is SurviveHint.Plan -> StatusTone.WARN
    is SurviveHint.Impossible -> StatusTone.BAD
}

/** One hint: the [tone]'s mark in a 12dp column, the [text], then [trailing]. */
@Composable
private fun HintRow(tone: StatusTone, text: String, height: Dp, trailing: @Composable () -> Unit = {}) =
    Row(Modifier.fillMaxWidth().heightIn(min = height), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        LineMark(tone, Modifier.width(12.dp))
        Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        trailing()
    }

/** The status glyph as the slot editor's lines draw it: 10dp high at the start of its room, nothing for a neutral line. */
@Composable
internal fun LineMark(tone: StatusTone, modifier: Modifier = Modifier) = Box(modifier, contentAlignment = Alignment.CenterStart) {
    val glyph = when (tone) { StatusTone.GOOD -> Glyphs.check; StatusTone.WARN -> Glyphs.watch; StatusTone.BAD -> Glyphs.problem; StatusTone.NEUTRAL -> null }
    if (glyph != null) PixelGlyph(glyph, 10.dp, tint = statusInk(tone))
}

/** A note under a field of the editor: "! Held by Incineroar"; [onClick] opens what solves it. */
@Composable
internal fun FieldNote(text: String, tone: StatusTone = StatusTone.WARN, modifier: Modifier = Modifier, onClick: (() -> Unit)? = null) = Row(
    modifier.fillMaxWidth().then(if (onClick != null) Modifier.pixelClickable(role = Role.Button, onClick = onClick) else Modifier).heightIn(min = if (onClick != null) 48.dp else 24.dp),
    horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
) {
    LineMark(tone)
    Text(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body)
}
