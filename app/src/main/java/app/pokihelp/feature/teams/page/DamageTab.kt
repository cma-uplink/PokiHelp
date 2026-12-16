package app.pokihelp.feature.teams.page

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.teams.ActionSheet
import app.pokihelp.feature.teams.CounterRowCard
import app.pokihelp.feature.teams.NoteRow
import app.pokihelp.feature.teams.PickerField
import app.pokihelp.feature.teams.SPEED_NOTE
import app.pokihelp.feature.teams.StatusTag
import app.pokihelp.feature.teams.StatusTone
import app.pokihelp.feature.teams.calcInputsFor
import app.pokihelp.feature.teams.choiceAction

/**
 * One foe against each of the six: what it does, what it takes, who moves first. [onFoe] picks another foe by its key; a card opens
 * the calc with everything filled in; "Change its set" opens the counter finder, where the foe's set can be edited. [updating]: newer
 * rows are on their way.
 */
@Composable
internal fun DamageTab(part: DamagePart, updating: Boolean, onFoe: (foe: String) -> Unit, onOpenCalc: (CalcInputs) -> Unit, onOpenCounters: (foe: String?) -> Unit) {
    var picking by rememberSaveable { mutableStateOf(false) }
    val foe = part.foe?.species
    PixelCard {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
            PixelText("Against", Modifier.weight(1f))
            UpdatingText(updating)
            StatusTag(foesLabel(part.foes), PixelIcons.info, StatusTone.NEUTRAL)
        }
        if (foe == null) Text("There is no list of top Pokémon to check against yet.", style = MaterialTheme.pokiType.body)
        else PickerField("Foe", foe.name, { picking = true }, leading = { SpriteSlot(foe.spriteId, foe.types.first(), Dense.listSprite, contentDescription = null) })
        part.setNote?.let { Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
        part.assumed.forEach { NoteRow(it) }
        PixelButton(
            if (foe == null) "Pick any Pokémon" else "Change its set", { onOpenCounters(foe?.id) }, Modifier.fillMaxWidth(),
            style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, spokenText = if (foe == null) "Pick any Pokémon" else "Change ${foe.name}'s set",
        )
    }
    val side = part.foe?.threat?.side
    if (side != null) {
        if (part.rows.isEmpty()) PixelCard { Text("Add Pokémon to see how they do.", style = MaterialTheme.pokiType.body) }
        part.rows.forEach { r ->
            val inputs = calcInputsFor(r, side, part.doubles)
            CounterRowCard(r, null, false, "", "", inputs?.let { { onOpenCalc(it) } })
        }
        if (part.rows.isNotEmpty()) Text(SPEED_NOTE, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
    if (picking) ActionSheet("Pick a foe", part.list.map { f -> choiceAction(f.species.name, f.key == part.foe?.key, PixelIcons.dex) { onFoe(f.key) } }) { picking = false }
}
