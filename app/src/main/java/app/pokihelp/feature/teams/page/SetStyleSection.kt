package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.components.LeadRow
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.pro.prep.MetaPlan
import app.pokihelp.core.domain.pro.prep.SET_STYLES
import app.pokihelp.core.domain.pro.prep.SetStyle
import app.pokihelp.core.domain.pro.prep.JudgedStyle
import app.pokihelp.core.domain.pro.prep.judgedStyle
import app.pokihelp.feature.calc.SmallSwitch
import app.pokihelp.feature.calc.moveChangeLine
import app.pokihelp.feature.teams.brainui.scorePair
import app.pokihelp.feature.teams.brainui.spreadText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

internal const val STYLE_LABEL = "Style"
internal const val KEEP_MY_MOVES = "Keep my moves"
internal const val USE_THIS_SET = "Use this set"
/** The style would cost the team points: the set it has is the better one, and the new one stays a choice. */
internal const val SET_ALREADY_GOOD = "Your set is already good for this team"
internal const val USE_ANYWAY = "Use it anyway"
internal const val STYLE_FAILED = "This set needs an attack first"
private const val EACH_FOE = "Each foe"

/** What a made set was counted for. */
private data class StyleAsk(val brain: DefaultTeamBrain, val slots: List<TeamSlot>, val index: Int, val style: Int, val keepMoves: Boolean, val top: Int)

/** "KOs 14 → 22 of the top 50": both ways of counting a KO, in one hit or in two. */
internal fun styleHead(s: SetStyle): String = "KOs ${change(s.before.beaten, s.after.beaten)} of the top ${s.after.foes}"

/** "OHKO 4 → 12 · Not OHKO’d by 30 → 26 · Wins the KO race against 11 → 19". */
internal fun styleCounts(s: SetStyle): String = listOf(
    "OHKO ${change(s.before.ohko, s.after.ohko)}", "Not OHKO’d by ${change(s.before.notOhkod, s.after.notOhkod)}",
    "Wins the KO race against ${change(s.before.firsts, s.after.firsts)}",
).joinToString(" · ")

private fun change(a: Int, b: Int) = if (a == b) "$b" else "$a → $b"

private fun buildWords(p: MetaPlan) = "${p.nature.displayName} · ${spreadText(p.sp)}"

/**
 * One tap makes the set for a style against the whole Top N ([top]): the best moves, or the ones it has, with the nature and Stat Points
 * that go with them. The set is shown first; [onSet] gets it when the user takes it. [judgeTeam] false: there is no team, so no team score.
 */
@Composable
internal fun SetStylePart(b: DefaultTeamBrain, slots: List<TeamSlot>, index: Int, top: Int, onSet: (TeamSlot) -> Unit, start: SpreadStart = SpreadStart(), judgeTeam: Boolean = true, nowLabel: String = "Now") {
    var style by rememberSaveable(index) { mutableIntStateOf(SET_STYLES.indexOf(start.style)) }
    var keepMoves by rememberSaveable(index) { mutableStateOf(start.keepMoves) }
    val ask = StyleAsk(b, slots, index, style, keepMoves, top)
    val made by produceState<Pair<StyleAsk, JudgedStyle?>?>(null, ask) {
        if (style >= 0) value = withContext(Dispatchers.Default) {
            ask to try { judgedStyle(b, slots, index, SET_STYLES[style], keepMoves, top, judgeTeam) { ensureActive() } } catch (e: CancellationException) { throw e } catch (e: Exception) { null }
        }
    }
    SetStyleChoice(style, { style = it }, keepMoves) { keepMoves = it }
    if (style < 0) return
    val set = made?.second
    val now = made?.first == ask
    if (made == null || set == null && !now) Row(Modifier.heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically) { LoadingDots() }
    else if (set == null) Text(STYLE_FAILED, Modifier.heightIn(min = 40.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    else SetStyleResult(b.data, set.set, set.score, counting = !now, worse = set.worse, nowLabel = nowLabel) { onSet(set.set.slot) }
}

/** The styles and whether its moves stay. [style]: -1 while none is picked. */
@Composable
internal fun SetStyleChoice(style: Int, onStyle: (Int) -> Unit, keepMoves: Boolean, onKeepMoves: (Boolean) -> Unit) {
    SectionLabel(STYLE_LABEL, Modifier.padding(top = 4.dp))
    SegmentedControl(SET_STYLES.map { it.label }, style, onStyle, Modifier.fillMaxWidth())
    SmallSwitch(KEEP_MY_MOVES, KEEP_MY_MOVES, keepMoves, onKeepMoves, Modifier.fillMaxWidth())
}

/** The made set: what it KOs now and then, each new move with why, what it gives up, the spread over the one now, and "Use this set". */
@Composable
internal fun SetStyleResult(data: GameData, s: SetStyle, score: Pair<Double, Double>?, counting: Boolean = false, worse: Boolean = false, nowLabel: String = "Now", onUse: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    var open by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxWidth().padding(bottom = 8.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        if (worse) Text(SET_ALREADY_GOOD, style = t.cardTitle)
        Text(styleHead(s), Modifier.semantics { liveRegion = LiveRegionMode.Polite }, style = t.cardTitle)
        Text(styleCounts(s), style = t.caption, color = soft)
        s.after.moveChanges.forEach { Text(moveChangeLine(it), style = t.body) }
        if (s.changed) {
            SpreadLine("New", buildWords(s.after), FontWeight.SemiBold)
            SpreadLine(nowLabel, buildWords(s.before), FontWeight.Normal)
        }
        s.loses?.let { Text(it, style = t.caption, color = soft) }
        namesLine("Can’t KO", s.missed)?.let { Text(it, style = t.caption, color = soft) }
        score?.let { (a, c) -> scorePair(a, c).let { (was, will) -> Text(if (was == will) "Team score stays $was" else "Team score $was → $will", style = t.caption, color = soft) } }
        LeadRow(EACH_FOE, { open = !open }, open = open)
        if (open) s.after.rows.forEach { Text(it.text, style = t.caption, color = soft) }
        PixelButton(if (worse) USE_ANYWAY else USE_THIS_SET, onUse, Modifier.fillMaxWidth(), style = if (worse) PixelButtonStyle.Secondary else PixelButtonStyle.Primary, enabled = s.changed && !counting, disabledReason = "This set is already the best for this style".takeIf { !s.changed && !counting })
    }
}
