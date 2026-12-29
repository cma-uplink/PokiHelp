package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.PixelGlyph
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.EmptySlot
import app.pokihelp.core.designsystem.components.FilterSwitchRow
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SkeletonRows
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.isLargeText
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pixelSurface
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.brain.AnchorBrief
import app.pokihelp.core.domain.brain.AnchorProfile
import app.pokihelp.core.domain.brain.AnchorRole
import app.pokihelp.core.domain.brain.AnchorThreat
import app.pokihelp.core.domain.brain.typedMoveName
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.ExpandRow
import app.pokihelp.feature.teams.page.TopCountButton

/** What the setup shows; [source] names where "most used" comes from (null: no usage, so nothing to skip). */
internal data class BestSixSetupState(
    val mustHave: List<String> = emptyList(), val leaveOut: List<String> = emptyList(), val ownedOnly: Boolean = true, val skipTop: Boolean = false,
    val source: String? = null, val foes: Int, val ownedCount: Int? = null,
)

internal class BestSixSetupActions(
    val onAround: () -> Unit = {}, val onToggleMust: (String) -> Unit = {}, val onToggleOut: (String) -> Unit = {}, val onPick: (String) -> Unit = {},
    val onOwnedOnly: (Boolean) -> Unit = {}, val onSkipTop: (Boolean) -> Unit = {}, val onFoes: (Int) -> Unit = {}, val onOpenOwned: () -> Unit = {},
    val onBuild: () -> Unit = {}, val onSteps: (() -> Unit)? = null,
)

internal const val BEST_SIX_LEAD = "Build the strongest team you can"
internal const val BUILD_TEAM = "Build team"
internal const val BUILD_STEPS = "Build step by step"

/** The setup of Best 6 (B6): whom to build around, who must be in or out, the two switches and the foes; everything has a default. */
@Composable
internal fun BestSixSetup(state: BestSixSetupState, data: GameData, act: BestSixSetupActions, notes: @Composable () -> Unit = {}) = Column {
    Text(BEST_SIX_LEAD, Modifier.padding(bottom = 10.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    notes()
    SelectRow(BUILD_AROUND_TITLE, act.onAround) { Text("None", style = MaterialTheme.pokiType.cardTitle) }
    Box(Modifier.padding(top = 4.dp)) { BestSixChoicesRows(state, data, act) }
    Column(Modifier.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        PixelButton(BUILD_TEAM, act.onBuild, Modifier.fillMaxWidth(), spokenText = "Build my team")
        act.onSteps?.let { PixelButton(BUILD_STEPS, it, Modifier.fillMaxWidth(), style = PixelButtonStyle.Secondary) }
    }
}

/** Must have, Leave out, the switches and the foes: the same rows on Best 6 and, behind "More choices", on Build around. */
@Composable
internal fun BestSixChoicesRows(state: BestSixSetupState, data: GameData, act: BestSixSetupActions) = Column {
    ChoiceSprites(MUST_HAVE, state.mustHave, data, act.onToggleMust, { act.onPick(MUST_HAVE) }, max = MUST_HAVE_MAX)
    PixelDivider()
    ChoiceSprites(LEAVE_OUT, state.leaveOut, data, act.onToggleOut, { act.onPick(LEAVE_OUT) })
    PixelDivider()
    FilterSwitchRow(ONLY_MINE, state.ownedOnly, act.onOwnedOnly)
    if (state.ownedOnly && state.ownedCount != null && state.ownedCount < BEST_SIX_TEAM) OwnedNote(state.ownedCount, act.onOpenOwned)
    PixelDivider()
    if (state.source != null) {
        FilterSwitchRow(SKIP_TOP, state.skipTop, act.onSkipTop, Modifier.semantics { contentDescription = "$SKIP_TOP, by ${state.source}" })
        PixelDivider()
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text("Check against", Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
        TopCountButton(state.foes, act.onFoes, prefix = "vs Top")
    }
}

internal const val ONLY_MINE = "Only my Pokémon"
private const val BEST_SIX_TEAM = 6

/** Under the switch: nothing or too little is marked, so what the build does then, and the way to the list. */
@Composable
private fun OwnedNote(count: Int, onOpen: () -> Unit) = Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
    MarkedLine(if (count == 0) NO_OWNED_TITLE else fewOwnedLine(count), StatusTone.WARN, Modifier.weight(1f))
    PixelButton("Open My Pokémon", onOpen, style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, maxLines = 1)
}

/** "You have marked 3 Pokémon. The rest of the team comes from all Pokémon." */
internal fun fewOwnedLine(count: Int) = "You have marked $count Pokémon. The rest of the team comes from all Pokémon."

/** How many sprites a row [cells] wide shows for [chosen] picks, and whether "+N" stands for the others; the plus keeps its place while [open]. */
internal fun shownChoices(chosen: Int, cells: Int, open: Boolean): Pair<Int, Boolean> {
    val room = cells - if (open) 1 else 0
    return if (chosen <= room) chosen to false else (room - 1).coerceAtLeast(0) to true
}

/** "Must have" or "Leave out": the picked sprites, each with its cross, then the plus that opens the list. */
@Composable
private fun ChoiceSprites(label: String, ids: List<String>, data: GameData, onToggle: (String) -> Unit, onAdd: () -> Unit, max: Int = Int.MAX_VALUE) {
    val known = ids.filter { it in data.speciesById }
    Row(Modifier.fillMaxWidth().heightIn(min = 56.dp), horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        Text(label, if (isLargeText()) Modifier.width(104.dp) else Modifier.width(84.dp), style = MaterialTheme.pokiType.cardTitle)
        BoxWithConstraints(Modifier.weight(1f)) {
            // Each 40dp sprite stands in the middle of a 48dp target, so the gap between two is 8.
            val open = known.size < max
            val (shown, more) = shownChoices(known.size, (maxWidth / CELL).toInt(), open)
            Row {
                known.take(shown).forEach { id ->
                    val s = data.speciesById.getValue(id)
                    val name = displayName(s)
                    Box(
                        Modifier.size(CELL).pixelClickable(role = Role.Button) { onToggle(id) }
                            .clearAndSetSemantics { contentDescription = "Remove $name from $label"; role = Role.Button; onClick { onToggle(id); true } },
                        contentAlignment = Alignment.Center,
                    ) {
                        SpriteSlot(s.spriteId, s.types.first(), Sprites.row, contentDescription = null, peekable = false, tapRetries = false)
                        Box(
                            Modifier.align(Alignment.TopEnd).size(16.dp).pixelSurface(PixelShapes.c2, MaterialTheme.pokiColors.raisedFill, MaterialTheme.colorScheme.outline),
                            contentAlignment = Alignment.Center,
                        ) { PixelGlyph(Glyphs.clear, 8.dp) }
                    }
                }
                if (more) Box(
                    Modifier.size(CELL).pixelClickable(role = Role.Button, onClick = onAdd).clearAndSetSemantics {
                        contentDescription = "${known.size - shown} more in $label"; role = Role.Button; onClick { onAdd(); true }
                    },
                    contentAlignment = Alignment.Center,
                ) { Text("+${known.size - shown}", style = MaterialTheme.pokiType.label) }
                if (open) Box(
                    Modifier.size(CELL).pixelClickable(role = Role.Button, onClick = onAdd).clearAndSetSemantics {
                        contentDescription = "Add to $label"; role = Role.Button; onClick { onAdd(); true }
                    },
                    contentAlignment = Alignment.Center,
                ) { EmptySlot(Sprites.row) }
            }
        }
    }
}

private val CELL: Dp = 48.dp

/** Build around before the build (B10): the Pokémon with its set, how to play it, what partners should bring and who beats it. */
@Composable
internal fun BuildAroundSetup(
    data: GameData, anchor: String, brief: AnchorBrief?, profile: AnchorProfile?, role: AnchorRole, warning: String?, onRole: (AnchorRole) -> Unit,
    state: BestSixSetupState, act: BestSixSetupActions, notes: @Composable () -> Unit = {},
) = Column {
    AnchorHeader(data, anchor, brief?.slot, act.onAround)
    PlayItAs(role, warning, onRole, Modifier.padding(top = 12.dp))
    notes()
    if (brief == null) SkeletonRows(Modifier.padding(top = Spacing.sm), count = 3, sprite = false)
    else {
        if (brief.needs.isNotEmpty()) SectionLabel("Partners should bring", Modifier.padding(top = Spacing.sm))
        brief.needs.forEachIndexed { i, need ->
            if (i > 0) PixelDivider()
            Row(
                Modifier.fillMaxWidth().heightIn(min = 40.dp).semantics(mergeDescendants = true) {}.padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(need.name, Modifier.width(if (isLargeText()) 120.dp else 96.dp), style = MaterialTheme.pokiType.cardTitle)
                Text(need.why, Modifier.weight(1f), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (brief.beatenBy.isNotEmpty()) SectionLabel("Threatened by", Modifier.padding(top = 12.dp))
        brief.beatenBy.forEach { AnchorThreatRow(it) }
    }
    if (profile != null && (profile.strengths.isNotEmpty() || profile.limits.isNotEmpty())) {
        var open by rememberSaveable { mutableStateOf(false) }
        ExpandRow("Strengths and limits", open, { open = !open }, what = "what it brings and what to watch out for")
        if (open) AnchorProfileSections(profile)
        PixelDivider()
    }
    var more by rememberSaveable { mutableStateOf(false) }
    ExpandRow(MORE_CHOICES, more, { more = !more }, what = "who must be in or out and the foes", trailing = choicesWord(state))
    if (more) BestSixChoicesRows(state, data, act)
    else if (state.ownedOnly && state.ownedCount == 0) MarkedLine(NO_OWNED_AROUND_LINE, StatusTone.WARN, Modifier.padding(bottom = Spacing.sm))
    PixelButton(BUILD_TEAM, act.onBuild, Modifier.fillMaxWidth().padding(top = Spacing.xs), spokenText = "Build my team")
    act.onSteps?.let { PixelButton(BUILD_STEPS, it, Modifier.fillMaxWidth().padding(top = Spacing.sm), style = PixelButtonStyle.Secondary) }
}

internal const val MORE_CHOICES = "More choices"

/** What is set behind "More choices", in short: "2 in, 1 out"; null while nobody is chosen. */
internal fun choicesWord(s: BestSixSetupState): String? =
    listOfNotNull(s.mustHave.size.takeIf { it > 0 }?.let { "$it in" }, s.leaveOut.size.takeIf { it > 0 }?.let { "$it out" }).joinToString(", ").ifEmpty { null }

/** One foe that beats the anchor: its sprite, name and types, and the attack that does it. */
@Composable
private fun AnchorThreatRow(threat: AnchorThreat) = Column {
    val foe = threat.foe
    Row(
        Modifier.fillMaxWidth().heightIn(min = Dense.rowMin - 1.dp).semantics(mergeDescendants = true) {}.padding(top = 5.dp, bottom = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(foe.form.spriteId, foe.types.first(), Sprites.inline, contentDescription = null)
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(foe.name, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.cardTitle)
            foe.types.forEach { TypeIcon(it) }
        }
        threatWords(threat)?.let { Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    PixelDivider()
}

/** "Close Combat ×4", or for a neutral hit its damage: "Close Combat 62–73%". Null when it wins without an attack that matters. */
internal fun threatWords(threat: AnchorThreat): String? = threat.best?.let { h ->
    val move = typedMoveName(threat.foe.ability, h.attack)
    when {
        h.effectiveness >= 4.0 -> "$move ×4"
        h.effectiveness >= 2.0 -> "$move ×2"
        else -> "$move ${rangeText(h.low, h.top)}"
    }
}

/** "180–215%": whole percents, one number when both ends round to it. */
internal fun rangeText(low: Double, top: Double): String = low.toInt().let { a -> top.toInt().let { b -> if (a == b) "$a%" else "$a–$b%" } }
