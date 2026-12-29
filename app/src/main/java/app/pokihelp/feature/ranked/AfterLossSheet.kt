package app.pokihelp.feature.ranked

import kotlinx.coroutines.NonCancellable
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.components.statusGlyph
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.data.pro.versionKey
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.ChangeNumber
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.ChangeKind
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.LossSearch
import app.pokihelp.core.domain.brain.MatchupFix
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.feature.teams.page.FIX_AGAIN
import app.pokihelp.feature.teams.page.FIX_FAILED
import app.pokihelp.feature.teams.page.FIX_NONE
import app.pokihelp.feature.teams.page.FIX_OUT_OF_TIME
import app.pokihelp.feature.teams.page.anchorFromName
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

internal const val AFTER_LOSS = "Fix what beat you"
internal const val AFTER_LOSS_WORKING = "Trying single changes…"
internal const val AFTER_LOSS_EDITED = "Your team has changed since this match. This reads it as it is now."
internal const val AFTER_LOSS_COVERED = "Your team as it is now has an answer to each Pokémon they brought."

/** A search this short shows no waiting line. */
private const val WAIT_SHOWN_MS = 200L

internal fun worstLossTitle(r: LossReport): String? = r.worst?.let { "${it.name} did the most against you" }

/** "It beats 3 of your 4": [LossReport.of] counts the ones brought, when the log has them. */
internal fun worstLossLine(r: LossReport): String = if (r.losing > 0) "It beats ${r.losing} of your ${r.of}" else "None of your ${r.of} beats it"

/** What the sheet knows: [report] once the loss is read ([searching] until the changes are tried), or [failed]. */
internal data class LossRead(val report: LossReport? = null, val searching: Boolean = true, val failed: Boolean = false)

/** The sheet's content without the search. [edited]: the team is another version than the one that lost. [record]: how that version did ([versionRecord]). */
@Composable
internal fun AfterLossBody(read: LossRead, edited: Boolean, data: GameData, slots: List<TeamSlot>, onOpenTeam: () -> Unit = {}, onAgain: () -> Unit = {}, onApply: (MatchupFix) -> Unit = {}, record: String? = null) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    val report = read.report
    @Composable fun Line(tone: StatusTone, text: String, strong: Boolean = false) = Row(
        Modifier.fillMaxWidth().heightIn(min = if (strong) 56.dp else 20.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = if (strong) Alignment.CenterVertically else Alignment.Top,
    ) {
        // A strong line stands alone; the others line up under each other.
        if (strong) statusGlyph(tone)?.let { PixelGlyph(it, tint = statusInk(tone)) }
        else Box(Modifier.width(12.dp).padding(top = 1.dp), contentAlignment = Alignment.Center) { StatusMark(tone) }
        Text(text, Modifier.weight(1f), style = if (strong) t.cardTitle else t.body)
    }
    Column(Modifier.padding(horizontal = 16.dp).padding(bottom = 16.dp)) {
        val worst = report?.worst
        if (worst != null) {
            Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                SpriteSlot(worst.form.spriteId, worst.form.types.first(), 48.dp, contentDescription = null)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(worstLossTitle(report)!!, style = t.cardTitle)
                    Text(worstLossLine(report), style = t.caption, color = soft)
                }
            }
            PixelDivider(Modifier.padding(top = 8.dp))
        }
        if (!read.searching) listOfNotNull(record, AFTER_LOSS_EDITED.takeIf { edited }).forEach { Text(it, Modifier.padding(top = 8.dp), style = t.caption, color = soft) }
        val fix = report?.fix
        when {
            read.failed -> { Line(StatusTone.WARN, FIX_FAILED, strong = true); Open(onOpenTeam) }
            read.searching -> {
                var waiting by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { delay(WAIT_SHOWN_MS); waiting = true }
                Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (waiting) { LoadingDots(); Text(AFTER_LOSS_WORKING, style = t.body, color = soft) }
                }
            }
            report == null || worst == null -> { Line(StatusTone.GOOD, AFTER_LOSS_COVERED, strong = true); Open(onOpenTeam) }
            fix != null -> {
                val change = fix.change
                val shown = if (change.kind == ChangeKind.SWAP) applyChanges(slots, listOf(change)) else slots
                val sp = shown.getOrNull(change.slot)?.speciesId?.let(data.speciesById::get)
                Row(Modifier.fillMaxWidth().heightIn(min = 64.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    SpriteSlot(sp?.spriteId, sp?.types?.first() ?: "normal", 40.dp, contentDescription = null)
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text(change.who, style = t.label)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                            Text(change.from, Modifier.weight(1f, fill = false), style = t.body, color = soft)
                            PixelGlyph(Glyphs.arrowRight, tint = soft, contentDescription = "to")
                            Text(change.to, Modifier.weight(1f, fill = false), style = t.cardTitle)
                        }
                    }
                }
                PixelDivider()
                Column(Modifier.padding(top = 8.dp, bottom = 4.dp)) {
                    val gain = Math.round(fix.after * 10) - Math.round(fix.before * 10)
                    Row(Modifier.fillMaxWidth().heightIn(min = 32.dp).semantics(mergeDescendants = true) {}, horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text(buildAnnotatedString {
                            append("Score "); withStyle(SpanStyle(color = soft, fontWeight = FontWeight.Normal)) { append(one(fix.before)) }; append(" → ${one(fix.after)}")
                        }, style = t.title)
                        if (gain != 0L) ChangeNumber((if (gain > 0) "+" else "\u2212") + one(kotlin.math.abs(gain) / 10.0), gain > 0, style = t.label)
                    }
                    Line(StatusTone.GOOD, fix.fixes)
                    fix.costs?.lines()?.forEach { Line(StatusTone.WARN, it) }
                }
                Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("Open team", onOpenTeam, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                    PixelButton("Apply", { onApply(fix) }, Modifier.weight(1f), spokenText = "Apply: ${fix.line}")
                }
            }
            report.timedOut -> {
                Line(StatusTone.WARN, FIX_OUT_OF_TIME, strong = true)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PixelButton("Open team", onOpenTeam, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                    PixelButton(FIX_AGAIN, onAgain, Modifier.weight(1f))
                }
            }
            else -> { Line(StatusTone.WARN, FIX_NONE, strong = true); Open(onOpenTeam) }
        }
    }
}

@Composable
private fun Open(onOpenTeam: () -> Unit) = PixelButton("Open team", onOpenTeam, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)

private fun one(x: Double) = String.format(Locale.US, "%.1f", x)

/**
 * The sheet and the search for a saved lost [match] of [team], as the team is now. The search stops when the sheet closes. [log]: every match, for the
 * record of its version. After Apply the match keeps the key of the version it led to ([MatchRecord.fixedVersion]). [onResult] gets
 * "Changed Archaludon" with its Undo (it runs after the sheet is gone; false when the team was edited since) after Apply, or what went wrong without one.
 */
@Composable
internal fun AfterLossSheet(data: GameData, match: MatchRecord, log: List<MatchRecord>, team: Team, onOpenTeam: () -> Unit, onDismiss: () -> Unit, onResult: (text: String, undo: (suspend () -> Boolean)?) -> Unit) {
    val container = LocalAppContainer.current
    val scope = rememberCoroutineScope()
    val brain by remember(data, team.id) { container.brainHub.brains(data, team.id) }.collectAsStateWithLifecycle(null)
    val b = brain as? DefaultTeamBrain
    val slots = team.slots
    var runs by remember(b, slots, match) { mutableIntStateOf(0) }
    val search = remember(b, slots, match) { b?.let { LossSearch(it, slots, match, anchorFromName(data, team.name, slots)) } }
    val read by produceState(LossRead(), search, runs) {
        value = LossRead()
        if (search != null) try {
            withContext(Dispatchers.Default) {
                value = LossRead(search.worst())
                value = LossRead(search.run({ ensureActive() }), searching = false)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value = LossRead(searching = false, failed = true)
        }
    }
    /** Puts [next] in the team's place, only where it still holds [from]. */
    suspend fun put(from: List<TeamSlot>, next: List<TeamSlot>): Boolean {
        var changed = false
        return container.teams.update { l -> l.map { if (it.id == team.id && it.slots == from) it.copy(slots = next).also { changed = true } else it } } && changed
    }
    suspend fun link(version: String) = withContext(NonCancellable) {
        container.matches.update { l -> l.map { if (it.id == match.id) it.copy(fixedVersion = version) else it } }
    }
    // Matches of older app versions hold only the hash of their exact six: the team's history knows its version.
    val about by produceState<Pair<String?, Boolean>>(null to false, log, match, slots) {
        value = withContext(Dispatchers.Default) {
            val known = knownVersions(container.teamHistory.all(listOf(team.id)).versions.values.flatten().map { it.team.slots } + listOf(slots), log)
            versionRecord(log, match, known) to editedSince(match, slots, known)
        }
    }
    PixelBottomSheet(onDismiss, title = AFTER_LOSS) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            AfterLossBody(read, about.second, data, slots, onOpenTeam, { runs++ }, record = about.first, onApply = { fix ->
                val next = applyChanges(slots, listOf(fix.change))
                scope.launch {
                    if (!put(slots, next)) onResult(CHANGE_FAILED, null)
                    else {
                        link(versionKey(next))
                        onResult("Changed ${fix.change.who}") { put(next, slots).also { if (it) link(match.fixedVersion) } }
                    }
                }
            })
        }
    }
}

internal const val CHANGE_FAILED = "Couldn't change the team. Try again."
