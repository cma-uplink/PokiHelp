package app.pokihelp.feature.builder

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.statusGlyph
import app.pokihelp.core.designsystem.components.statusInk
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.builder.OwnFit
import app.pokihelp.core.domain.builder.OwnVerdict
import app.pokihelp.feature.teams.brainui.EngineFailed
import app.pokihelp.feature.teams.brainui.EngineGain
import app.pokihelp.feature.teams.brainui.EngineProgress
import app.pokihelp.feature.teams.brainui.EngineSheetBody
import app.pokihelp.feature.teams.brainui.MarkedLine
import app.pokihelp.feature.teams.brainui.SpeciesChoice
import app.pokihelp.feature.teams.brainui.appUsage
import app.pokihelp.feature.teams.page.FixSprite

internal const val ADD_ANYWAY = "Add anyway"
internal const val SEE_BETTER = "See better fits"
internal const val OWN_FAILED = "The check can't run right now. Your team is not changed."

internal fun fitTone(fit: OwnFit): StatusTone = when (fit) { OwnFit.GREAT -> StatusTone.GOOD; OwnFit.CATCH -> StatusTone.WARN; OwnFit.RISKY -> StatusTone.BAD }

/** "Takes the place of Incineroar", "Takes the empty place 4". */
internal fun placeLine(place: Int, slots: List<TeamSlot>, data: GameData): String =
    slots.getOrNull(place)?.takeIf { it.speciesId != null }?.let { "Takes the place of ${slotName(data, it)}" } ?: "Takes the empty place ${place + 1}"

/** The player's own Pokémon: an honest verdict with both sides, and always a way to add it. [slots]: the team it would join. */
@Composable
internal fun OwnChoiceSheet(own: OwnUi, slots: List<TeamSlot>, data: GameData, onAdd: (OwnVerdict) -> Unit, onBetter: () -> Unit, onRetry: () -> Unit, onDismiss: () -> Unit) {
    val v = own.verdict
    val shown = v?.slots?.let { s -> v.place?.let(s::getOrNull) } ?: TeamSlot(own.speciesId)
    PixelBottomSheet(onDismiss, title = slotName(data, shown)) {
        EngineSheetBody(
            bottom = if (v == null) null else ({
                if (v.slots != null) PixelButton(if (v.fit == OwnFit.GREAT) "Add" else ADD_ANYWAY, { onAdd(v) }, Modifier.fillMaxWidth())
                PixelButton(SEE_BETTER, onBetter, Modifier.fillMaxWidth().padding(top = if (v.slots != null) Spacing.sm else 0.dp), style = PixelButtonStyle.Secondary)
            }),
        ) {
            when {
                own.failed -> EngineFailed(OWN_FAILED, onRetry)
                v == null -> EngineProgress("Checking how it fits", null, null, null)
                v.impossible != null -> MarkedLine(v.impossible, StatusTone.BAD)
                else -> OwnVerdictView(v, slots, data)
            }
        }
    }
}

/** The verdict: how well it fits, whose place it takes, and both sides. */
@Composable
internal fun OwnVerdictView(v: OwnVerdict, slots: List<TeamSlot>, data: GameData, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
    val shown = v.slots?.let { s -> v.place?.let(s::getOrNull) } ?: TeamSlot(v.speciesId)
    val tone = fitTone(v.fit)
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp).semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Polite }, Arrangement.spacedBy(10.dp), Alignment.CenterVertically) {
        FixSprite(data, shown, size = Sprites.row)
        Column(Modifier.weight(1f)) {
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                statusGlyph(tone)?.let { PixelGlyph(it, height = 12.dp, tint = statusInk(tone)) }
                Text(v.fit.label, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.cardTitle)
                v.gain?.takeIf { v.slots?.let(::gainCounts) == true }?.let { EngineGain(it) }
            }
            v.place?.let { Text(placeLine(it, slots, data), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        }
    }
    BothSides(v.good, v.catches)
}

/** Chooses one Pokémon in a card over the page: search, types and the usage ranking. */
@Composable
internal fun PickSpeciesDialog(title: String, data: GameData, usage: @Composable () -> BestUsage?, onPick: (String) -> Unit, onDismiss: () -> Unit) =
    PickerDialog(title, onDismiss) { SpeciesChoice(data, usage(), { onPick(it); onDismiss() }, Modifier.weight(1f, fill = false)) }

/** The usage of the format the app is set to. */
internal val AppUsage: @Composable (GameData) -> BestUsage? = { appUsage(it) }
