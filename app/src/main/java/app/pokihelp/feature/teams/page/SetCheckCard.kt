package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.BeforeAfterLine
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FLAG_GAIN_MIN
import app.pokihelp.core.domain.brain.SetFlag
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.setCheck
import app.pokihelp.core.domain.brain.soundFlags
import app.pokihelp.core.domain.brain.threatSource
import app.pokihelp.feature.teams.brainui.gainText

/** The card's label (coach item 3). */
internal const val SET_CHECK = "Set check"

/** A fix's button. */
internal const val SET_FIX = "Apply fix"

/** What the Set check found in one slot: [flags], the team's score change each one's fix brings ([gains], same order; null when it can't be said), and what it reads. */
internal data class SlotCheck(val flags: List<SetFlag>, val gains: List<Double?>, val source: String) {
    companion object { val NONE = SlotCheck(emptyList(), emptyList(), "") }
}

/** [setCheck] for slot [index] of [team], with what each fix is worth to the team's score ([scoreGain]). A fix that does not raise it is not offered. */
internal fun slotCheck(b: DefaultTeamBrain, team: List<TeamSlot>, index: Int, checkCancel: () -> Unit = {}): SlotCheck {
    val sound = soundFlags(b, team, setCheck(b, team, index), checkCancel)
    if (sound.isEmpty()) return SlotCheck.NONE
    val flags = sound.map { it.first }
    val gains = sound.map { (_, gain) -> gain?.takeIf { it >= FLAG_GAIN_MIN } }
    return SlotCheck(flags.zip(gains) { f, g -> if (g == null) f.copy(fix = null, fixText = null, gain = null, cost = emptyList()) else f }, gains, setCheckSource(b))
}

/** How many points of 100 the team gains when slot [index] becomes [slot]; null when nothing is gained (a loss is never shown as a reason to do it). */
internal fun scoreGain(b: TeamBrain, team: List<TeamSlot>, index: Int, slot: TeamSlot, now: Double, checkCancel: () -> Unit = {}): Double? {
    checkCancel()
    return (b.score(team.toMutableList().also { it[index] = slot }, checkCancel).total - now).takeIf { it >= FLAG_GAIN_MIN }
}

/** What the check reads: "Checked against Battle data · updated 22 Dec 2026 top 20 and its move ranks". */
internal fun setCheckSource(b: TeamBrain): String = "Checked against ${b.context.threatSource().line}"

/** "1 to check", beside the closed Set check. */
internal fun toCheck(n: Int): String = "$n to check"

/**
 * Set check opened (T10f): each problem over its change ("Stomping Tantrum → Poison Jab", ▲ what the team gains) with "Apply fix", then
 * the first duel the fix wins and what it costs, and what the check reads. [onFix] puts the fixed slot in (one Undo step).
 */
@Composable
internal fun SetCheckBody(check: SlotCheck, modifier: Modifier = Modifier, onFix: (TeamSlot) -> Unit) = Column(modifier.fillMaxWidth().padding(bottom = 12.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
    check.flags.forEachIndexed { i, f ->
        if (i > 0) PixelDivider()
        FlagRow(f, check.gains.getOrNull(i), onFix)
    }
    if (check.source.isNotEmpty()) Text(check.source, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

@Composable
private fun FlagRow(f: SetFlag, gain: Double?, onFix: (TeamSlot) -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val fix = f.fix
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(f.text, style = t.body)
            if (fix == null) Text("No safe one-tap fix: change it by hand.", style = t.body, color = soft)
            else f.fixText?.let { FixLine(it, gain) }
            f.gain?.let { Text(it, style = t.caption, color = soft) }
            f.cost.forEach { Text(it, style = t.caption, color = soft) }
        }
        if (fix != null) PixelButton(
            SET_FIX, { onFix(fix) }, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1,
            spokenText = "Apply fix: ${f.fixText}", feedback = Feedback.Success,
        )
    }
}

/** "Protect → Poison Jab" as before and after, or the fix in one phrase, and what the team gains. */
@Composable
private fun FixLine(fixText: String, gain: Double?) = Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    val t = MaterialTheme.pokiType
    val parts = fixText.split(" → ")
    if (parts.size == 2) {
        BeforeAfterLine(Modifier.weight(1f)) {
            Text(parts[0], style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            PixelGlyph(Glyphs.arrowRight)
            Text(parts[1], style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
    } else Text(fixText, Modifier.weight(1f, fill = false), style = t.body, fontWeight = FontWeight.SemiBold, maxLines = 2, overflow = TextOverflow.Ellipsis)
    if (gain != null) ChangeNumber(gainText(gain), true, style = t.label)
}
