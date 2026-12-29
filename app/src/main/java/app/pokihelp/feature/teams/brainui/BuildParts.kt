package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TypeChip
import app.pokihelp.core.designsystem.components.TypeChipFlow
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.feature.teams.megaTypesByItem
import app.pokihelp.feature.teams.page.StripPlace
import app.pokihelp.feature.teams.page.stripSprite
import kotlinx.coroutines.flow.first

internal const val EDIT_SET = "Edit its set"

/** The six sprites with their items in one row, empty places as raised tiles; [onTap] gets the place, [spoken] says what a tap does with that name. */
@Composable
internal fun SixStrip(slots: List<TeamSlot>, data: GameData, modifier: Modifier = Modifier, onTap: ((Int) -> Unit)? = null, spoken: (String) -> String = { it }) = BoxWithConstraints(modifier.fillMaxWidth()) {
    val side = stripSprite(maxWidth.value, StripPlace.ROW).dp
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    Row(horizontalArrangement = Arrangement.spacedBy(StripPlace.ROW.gap)) {
        repeat(TEAM_SIZE) { i ->
            val slot = slots.getOrNull(i) ?: TeamSlot()
            val s = battleSpecies(data, slot)
            Box(
                Modifier.size(side, 48.dp).then(
                    if (s == null) Modifier.clearAndSetSemantics { contentDescription = "Place ${i + 1}, empty" }
                    else if (onTap == null) Modifier.clearAndSetSemantics { contentDescription = displayName(s) }
                    else Modifier.pixelClickable(role = Role.Button) { onTap(i) }
                        .clearAndSetSemantics { contentDescription = displayName(s); role = Role.Button; onClick(spoken(displayName(s))) { onTap(i); true } },
                ),
                contentAlignment = Alignment.Center,
            ) {
                if (s == null) EmptySlot(side, plus = false)
                else SpriteSlot(s.spriteId, s.types.first(), side, shiny = slot.shiny, contentDescription = null, itemId = slot.item, itemMegaTypes = slot.item?.let(megaTypes::get))
            }
        }
    }
}

/** Accent words with an arrow at a row's end that open and close what is under the row: 48dp high, at least 48 wide. [twoLines]: a word a line, so the text beside it keeps its room. */
@Composable
internal fun AccentToggle(label: String, open: Boolean, spoken: String, twoLines: Boolean = false, onToggle: () -> Unit) = Row(
    Modifier.heightIn(min = 48.dp).pixelClickable(role = Role.Button, onClick = onToggle)
        .clearAndSetSemantics { contentDescription = spoken; role = Role.Button; stateDescription = if (open) "Expanded" else "Collapsed"; onClick(if (open) "Close" else "Open") { onToggle(); true } },
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val accent = MaterialTheme.colorScheme.primary
    Text(if (twoLines) label.replace(' ', '\n') else label, style = MaterialTheme.pokiType.label, color = accent, maxLines = if (twoLines) 2 else 1, softWrap = false)
    PixelGlyph(if (open) Glyphs.chevronUp else Glyphs.chevronDown, tint = accent)
}

/** The Pokémon the team is built around: sprite with its item, name, types and Change, then its set in one line. */
@Composable
internal fun AnchorHeader(data: GameData, anchorId: String, slot: TeamSlot?, onChange: (() -> Unit)?) = Column {
    val species = data.speciesById[anchorId] ?: return@Column
    val name = displayName(species)
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    Row(Modifier.fillMaxWidth().heightIn(min = 72.dp), horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
        SpriteSlot(species.spriteId, species.types.first(), Sprites.hero, contentDescription = null, itemId = slot?.item, itemMegaTypes = slot?.item?.let(megaTypes::get))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            TypeChipFlow { species.types.forEach { TypeChip(it) } }
        }
        if (onChange != null) PixelButton("Change", onChange, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change $name", maxLines = 1)
    }
    if (slot != null) Text(buildSummary(slot, data), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
}
