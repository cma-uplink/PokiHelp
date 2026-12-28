package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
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
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.META_SPEED_TOP
import app.pokihelp.core.domain.MetaSpeed
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.Stat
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
import app.pokihelp.feature.ranked.OneLineText
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.broughtField
import app.pokihelp.feature.teams.memberSide
import app.pokihelp.feature.teams.usageSourceLabel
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
 * "Faster than 34 of the top 50, up to Garchomp · ties 2": how many of the compared meta Pokémon this Speed beats, the fastest of
 * them (the most used on equal Speed), then the ties. [trickRoom]: the slow side of a Trick Room team counts the faster ones
 * instead ("Slower than 12 of the top 50"). None and all read as words. Null when nothing was compared.
 */
internal fun speedLine(share: MetaSpeedShare, trickRoom: Boolean): String? {
    val n = share.total
    if (n == 0) return null
    val count = if (trickRoom) share.outspedBy.size else share.outspeeds.size
    val many = when (count) { 0 -> "none"; n -> "all"; else -> "$count" }
    val upTo = if (!trickRoom && count in 1 until n) share.outspeeds.maxByOrNull { it.speed }?.let { ", up to ${it.name}" }.orEmpty() else ""
    val ties = if (share.ties.isEmpty()) "" else " · ties ${share.ties.size}"
    return (if (trickRoom) "Slower than" else "Faster than") + " $many of the top $n" + upTo + ties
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

    /** [sp]: the slot's whole spread after the change; [more]: how many more SP it spends on HP and the hit's defence (0 or less: the same or fewer, split another way). */
    data class Plan(override val threat: String, override val move: String, val more: Int, val sp: Stats) : SurviveHint

    /** No spread in the SP budget survives it. */
    data class Impossible(override val threat: String, override val move: String) : SurviveHint
}

internal fun surviveText(h: SurviveHint): String = when (h) {
    is SurviveHint.Plan -> "Survives ${h.threat}'s ${h.move} with " + when {
        h.more > 0 -> "${h.more} more SP"
        h.more < 0 -> "${-h.more} fewer SP"
        else -> "the same SP, split differently"
    }
    is SurviveHint.Impossible -> "No spread survives ${h.threat}'s ${h.move}"
}

/**
 * The line for a threat at list place [rank] (0 = most used) whose hit KOs the slot now. [plan]: [bulkToSurvive]'s spread, or null
 * when none survives. It re-splits HP and [stat] from zero, so the SP asked for is the plan's HP + [stat] less today's: more, the
 * same split another way, or fewer (the line says which). Null (no line) when the plan is today's HP and [stat] (it survives
 * already), or when an impossible threat is below the top five.
 */
internal fun surviveOutcome(threat: String, move: String, rank: Int, current: Stats, plan: Stats?, stat: Stat): SurviveHint? {
    if (plan == null) return if (rank < IMPOSSIBLE_TOP) SurviveHint.Impossible(threat, move) else null
    val more = plan.hp + plan[stat] - (current.hp + current[stat])
    return if (plan.hp == current.hp && plan[stat] == current[stat]) null else SurviveHint.Plan(threat, move, more, plan)
}

/**
 * The survive line for [slot] against [threats] (by usage rank): the first threat whose strongest hit (highest max %) can KO the
 * slot in one hit now, as the calc sees both sets, with no Intimidate. Null when none can, or see [surviveOutcome]. The plan keeps
 * the slot's nature and every other SP, and never spends past the SP budget, so "N more SP" always fits the SP left.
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
        return surviveOutcome(t.name, move.name, rank, me.sp, plan, defenseStat(move))
    }
    return null
}

/** How long the slider must rest before the survive search starts again: a drag asks once, at the end. */
private const val HINT_SETTLE_MS = 300L

/**
 * The two lines in the Stat Points card: the Speed line, then the survive line with its "Apply" text action (a text action, so the
 * sheet's gold Autofill stays its one action). [onApply] sets the plan's spread through the editor, one undo step. A caption names
 * the usage these lines read when it is not the source the sheet's footer names ([footerSource]).
 */
@Composable
internal fun SlotHintLines(data: GameData, slots: List<TeamSlot>, index: Int, doubles: Boolean, footerSource: String?, onApply: (Stats) -> Unit) {
    val slot = slots.getOrNull(index) ?: return
    // Live first (data policy): the ladder's top 50 as soon as its ranks are shown, from cached sets only (the sheet never fetches here).
    val best = rememberSpeedUsage(data, doubles, META_SPEED_TOP) ?: return
    val format = best.format ?: return
    val trickRoom = remember(data, slots, index) { trickRoomSlot(data, slots, index) }
    val share by produceState<MetaSpeedShare?>(null, data, slot, format) {
        value = withContext(Dispatchers.Default) { slotSpeed(data, slot)?.let { s -> MetaSpeed.outspeedShare(s, data, format) } }
    }
    val speed = share?.let { speedLine(it, trickRoom) }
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
    // Names what the line used: live Battle Data (with the typical-spread note when some top-50 sets are not held yet), else Smogon.
    val source = remember(best, share) { best.label?.let { speedSourceLabel(usageSourceLabel(best.live, best.updated, it, format), data, best, share) } }
    if (speed == null && hint == null) return
    val t = MaterialTheme.pokiType
    // The compact look: one-line rows, each led by the status system's mark (the Speed line is a plain fact: no mark, its room kept).
    Column {
        speed?.let { HintRow(StatusTone.NEUTRAL, it) }
        hint?.let { h ->
            HintRow(surviveTone(h), surviveText(h)) {
                if (h is SurviveHint.Plan) Box(
                    Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, feedback = Feedback.Success, onClick = { onApply(h.sp) })
                        .semantics { contentDescription = "Apply: ${surviveText(h)}" }.padding(horizontal = Spacing.sm),
                    contentAlignment = Alignment.Center,
                ) {
                    Text("Apply", style = t.body, fontWeight = FontWeight.SemiBold, color = MaterialTheme.colorScheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
        if (source != null && source != footerSource) {
            Text("Meta: $source", Modifier.padding(start = Dense.glyph + HINT_GAP), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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

private val HINT_GAP = 6.dp

/** One hint: the [tone]'s mark (room kept for a neutral one), the [text] on one line (shrinks, then ellipsis), then [trailing]. */
@Composable
private fun HintRow(tone: StatusTone, text: String, trailing: @Composable () -> Unit = {}) =
    Row(Modifier.fillMaxWidth().heightIn(min = 28.dp), horizontalArrangement = Arrangement.spacedBy(HINT_GAP), verticalAlignment = Alignment.CenterVertically) {
        StatusMark(tone, keepSpace = true)
        OneLineText(text, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        trailing()
    }
