package app.pokihelp.feature.ranked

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
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.pro.MatchRecord
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.LoadingDots
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusMark
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.LossReport
import app.pokihelp.core.domain.brain.LossSearch
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.ui.LocalAppContainer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext

internal const val AFTER_LOSS = "Fix what beat you"
internal const val AFTER_LOSS_WORKING = "Reading the match…"
internal const val AFTER_LOSS_FAILED = "Couldn't read this match."
internal const val AFTER_LOSS_FIX = "Find a fix"
internal const val AFTER_LOSS_EDITED = "Your team has changed since this match. This reads it as it is now."
internal const val AFTER_LOSS_COVERED = "Your team as it is now has an answer to each Pokémon they brought."

/** A search this short shows no waiting line. */
private const val WAIT_SHOWN_MS = 200L

internal fun worstLossTitle(r: LossReport): String? = r.worst?.let { "${it.name} did the most against you" }

/** "It beats 3 of your 4": [LossReport.of] counts the ones brought, when the log has them. */
internal fun worstLossLine(r: LossReport): String = if (r.losing > 0) "It beats ${r.losing} of your ${r.of}" else "None of your ${r.of} beats it"

/** What the sheet knows: [report] once the loss is read and the [foes] as they were seen; [searching] until then, or [failed]. */
internal data class LossRead(val report: LossReport? = null, val foes: List<TeamSlot> = emptyList(), val searching: Boolean = true, val failed: Boolean = false)

/** The sheet's content without the reading. [onFix]: the builder, asked about this match. [edited]: the team is another version than the one that lost. [record]: how that version did ([versionRecord]). */
@Composable
internal fun AfterLossBody(read: LossRead, edited: Boolean, onOpenTeam: () -> Unit = {}, onFix: () -> Unit = {}, record: String? = null) {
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
        when {
            read.failed -> { Line(StatusTone.WARN, AFTER_LOSS_FAILED, strong = true); Open(onOpenTeam) }
            read.searching -> {
                var waiting by remember { mutableStateOf(false) }
                LaunchedEffect(Unit) { delay(WAIT_SHOWN_MS); waiting = true }
                Row(Modifier.fillMaxWidth().heightIn(min = 80.dp).semantics { liveRegion = LiveRegionMode.Polite }, horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (waiting) { LoadingDots(); Text(AFTER_LOSS_WORKING, style = t.body, color = soft) }
                }
            }
            report == null || worst == null -> { Line(StatusTone.GOOD, AFTER_LOSS_COVERED, strong = true); Open(onOpenTeam) }
            else -> Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Open team", onOpenTeam, Modifier.weight(1f), style = PixelButtonStyle.Secondary)
                PixelButton(AFTER_LOSS_FIX, onFix, Modifier.weight(1f), spokenText = "$AFTER_LOSS_FIX for ${worst.name}")
            }
        }
    }
}

@Composable
private fun Open(onOpenTeam: () -> Unit) = PixelButton("Open team", onOpenTeam, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary)

/**
 * What a saved lost [match] of [team] says about the team as it is now, and the way to the builder with that match filled in ([onFix]). [log]:
 * every match, for the record of its version. The team page keeps the version the match led to ([MatchRecord.fixedVersion]).
 */
@Composable
internal fun AfterLossSheet(data: GameData, match: MatchRecord, log: List<MatchRecord>, team: Team, onOpenTeam: () -> Unit, onDismiss: () -> Unit, onFix: (BuilderProblem) -> Unit) {
    val container = LocalAppContainer.current
    val brain by remember(data, team.id) { container.brainHub.brains(data, team.id) }.collectAsStateWithLifecycle(null)
    val b = brain as? DefaultTeamBrain
    val slots = team.slots
    val search = remember(b, slots, match) { b?.let { LossSearch(it, slots, match, team.main) } }
    val read by produceState(LossRead(), search) {
        value = LossRead()
        if (search != null) try {
            value = withContext(Dispatchers.Default) { LossRead(search.worst(), search.seen(), searching = false) }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            value = LossRead(searching = false, failed = true)
        }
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
            AfterLossBody(read, about.second, onOpenTeam, { onFix(lostMatch(read.foes)) }, record = about.first)
        }
    }
}

/** The builder's question about a lost match against [foes]. */
internal fun lostMatch(foes: List<TeamSlot>): BuilderProblem.LostMatch = BuilderProblem.LostMatch(foes.mapNotNull { s -> s.speciesId?.let { BuilderProblem.Foe(it, s) } })
