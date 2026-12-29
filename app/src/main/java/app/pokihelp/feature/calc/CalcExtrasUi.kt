package app.pokihelp.feature.calc

import android.content.ActivityNotFoundException
import android.content.Intent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SelectedRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.drawnHeight
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.MetaSpeedEntry
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.brain.SlotUsage
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.feature.teams.copyText
import app.pokihelp.feature.teams.page.UsageSourceLine
import app.pokihelp.feature.teams.page.sharePercent
import app.pokihelp.feature.teams.share.ShareIcons
import java.util.Locale
import kotlinx.coroutines.launch

// ---- Help (J0 HelpButton topics, one per calc tool) ----

val DAMAGE_HELP = HelpTopic(
    "Damage calc",
    listOf(
        "Pick an attacker, its move and a defender. The card on top shows the damage as a share of the defender's HP. Scroll and a short version stays pinned; tap it to see it in full.",
        "Attacker and Defender switch the panel under them; tap the chosen one again to change the Pokémon. The button beside the spread fills the most used set, pastes or copies a Showdown set, and shares the calc.",
        "Open Field for weather, screens and ally effects, and More conditions for HP, status and stat stages. Every boost the calc used is listed on the Applied line. Stat tiers, Counters and the prep tools are under Pro tools.",
    ),
    "Garchomp's Earthquake into Incineroar: the top card shows the damage range, the KO odds and who moves first.",
)

val REVERSE_HELP = HelpTopic(
    "Reverse calc",
    listOf(
        "Turns the calc around: it finds the fewest Stat Points that meet a goal.",
        "Pick Survive or KO, then 1 hit or 2 hits. The card on top asks the full question and lists a nature and the SP for each stat, with the final stats.",
        "Tap Use to put that build into the calc. A second build with a nature that boosts the stat can follow it. If no build works, it says how close you can get.",
    ),
    "Pick \"survive 2 hits of Earthquake\": the table shows a nature and the fewest HP and Def SP that do it.",
)

val SAVED_HELP = HelpTopic(
    "Saved and recent",
    listOf(
        "Save keeps a calc here until you delete it.",
        "Recent keeps your last calcs by itself, newest first.",
        "Tap a row to open it on the Damage tab.",
    ),
    "Save \"Garchomp Earthquake vs Incineroar\" to check it again before a match.",
)

val COMPARE_HELP = HelpTopic(
    "Compare",
    listOf(
        "Compare saves the attacker and the field as they are now: that is A.",
        "Change the attacker or the field: the live one is B. Both hit the same defender.",
        "The banner says which one does better. The table under it shows only what differs.",
    ),
    "Pin Garchomp with Life Orb, then give it Choice Band: the banner says which one hits harder, and the table shows the two items.",
)

/** The Damage tab's second topic behind the top bar's "?" (after the tool's and Compare's): what the calc doesn't model. */
val CALC_FOOTNOTE_HELP = HelpTopic(
    FOOTNOTE_TITLE,
    CALC_FOOTNOTE_LINES + SPEED_FOOTNOTE,
    "Rock Slide has 90% accuracy. The accuracy line counts the misses, but not a target that raised its evasion.",
)

fun helpFor(tool: CalcTool): HelpTopic = when (tool) {
    CalcTool.REVERSE -> REVERSE_HELP
    CalcTool.SAVED -> SAVED_HELP
    else -> DAMAGE_HELP
}

// ---- Meta set and Showdown text (B1, spec 4) ----

/** Why the side has no meta set (its button is hidden then; the reason is never printed), or null when the button shows. */
fun metaSetReason(meta: MetaSets?, set: Side?, name: String): String? = when {
    meta == null -> "No usage data for this format yet"
    set == null -> "No meta set for $name in ${meta.source}"
    else -> null
}

/**
 * One paste button beside a side's numbers (C1). It opens what works on the whole set: the most used set (only when there is one),
 * paste and copy as Showdown text, and this calc as text to share.
 */
@Composable
internal fun SideTools(state: CalcUiState, side: CalcSide, actions: CalcActions, modifier: Modifier = Modifier) {
    val view = if (side == CalcSide.ATTACKER) state.attacker else state.defender
    val set = if (side == CalcSide.ATTACKER) state.meta?.attacker else state.meta?.defender
    val reason = metaSetReason(state.meta, set, displayName(view.species))
    val who = if (side == CalcSide.ATTACKER) "attacker" else "defender"
    var menu by rememberSaveable(side) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    PixelIconButton(PixelIcons.copy, "Paste, copy or fill the $who's set", { menu = true }, modifier, boxed = false, iconSize = Dense.glyph)
    if (menu) ActionSheet(
        "${displayName(view.species)}'s set",
        listOfNotNull(
            if (reason == null) SheetAction("Meta set", PixelIcons.sparkle, "The most used set" + (state.meta?.let { ": ${it.sourceOf(side)}" } ?: "")) { actions.onMetaSet(side) } else null,
            SheetAction("Paste Showdown set", PixelIcons.download, "Copy one set in Showdown or Pokepaste, then tap here.") {
                scope.launch {
                    // Some systems refuse clipboard reads (SecurityException); say so instead of crashing.
                    val text = try {
                        clipboard.getClipEntry()?.clipData?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty()
                    } catch (e: Exception) {
                        null
                    }
                    if (text == null) actions.onMessage("Couldn't read the clipboard") else actions.onPasteSet(side, text)
                }
            },
            SheetAction("Copy as Showdown text", PixelIcons.copy, "Paste it into Showdown or a team.") {
                val text = actions.showdownText(side)
                if (text.isBlank()) actions.onMessage("This set can't be written as Showdown text")
                else scope.launch {
                    val ok = try { copyText(clipboard, "Showdown set", text); true } catch (e: Exception) { false }
                    actions.onMessage(if (ok) "Copied ${displayName(view.species)}'s set" else "Couldn't copy to the clipboard")
                }
            },
            if (state.noMove) null else SheetAction("Share this calc", ShareIcons.share, "The result as one line of text.") { shareCalc(context, actions) },
        ),
    ) { menu = false }
}

/** The side's live-set note (how a live set it holds was read), or null. Never why there is no meta set: the button just hides. */
internal fun metaSetNote(meta: MetaSets?, side: CalcSide): String? = if (side == CalcSide.ATTACKER) meta?.attackerNote else meta?.defenderNote

/** The muted line under a side's numbers: [metaSetNote], when there is one. */
@Composable
internal fun MetaSetNote(state: CalcUiState, side: CalcSide) {
    metaSetNote(state.meta, side)?.let {
        Text(it, style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The Android share sheet with the calc as one Smogon-style line. */
private fun shareCalc(context: android.content.Context, actions: CalcActions) {
    val text = actions.shareText() ?: return
    val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    try { context.startActivity(Intent.createChooser(send, "Share calc")) } catch (e: ActivityNotFoundException) { actions.onMessage("No app can share text") }
}

// ---- Ability picker (spec 4): own abilities, the rest behind a link ----

/**
 * Choose ability (C6): the chosen one, then the species' other abilities with their share of its sets. "Show all abilities" reveals every
 * other one, greyed and marked "Not legal on this Pokémon", still selectable so the player can test a what-if.
 */
@Composable
internal fun CalcAbilitySheet(all: List<Ability>, own: List<Ability>, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit, usage: SlotUsage? = null) {
    // A foreign ability already picked opens the full list, so the current choice is in view.
    var showAll by rememberSaveable { mutableStateOf(own.none { it.id == current }) }
    var query by rememberSaveable { mutableStateOf("") }
    val ownIds = remember(own) { own.mapTo(HashSet()) { it.id } }
    val share = remember(usage) { usage?.abilities.orEmpty().associate { it.first.id to it.second } }
    val mine = remember(own, share, current) { own.sortedWith(compareBy({ it.id != current }, { -(share[it.id] ?: 0.0) })) }
    val others = remember(all, ownIds, query, current) {
        val rest = all.filter { it.id !in ownIds }.sortedWith(compareBy({ it.id != current }, { it.name }))
        if (normalizeForSearch(query).isEmpty()) rest else rankByName(rest, query, rest.size) { it.name }
    }
    PickerDialog("Choose ability", onDismiss) {
        if (showAll) PixelSearchBar(query, { query = it }, "Search other abilities", Modifier.padding(horizontal = 16.dp), onClear = { query = "" })
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            itemsIndexed(mine, key = { _, a -> a.id }) { i, a ->
                AbilityRow(a, a.id == current, legal = true, share[a.id]) { onPick(a.id) }
                if (i < mine.lastIndex && a.id != current) PixelDivider()
            }
            if (!showAll) item(key = "all") {
                PixelDivider()
                TextLink("Show all abilities", { showAll = true }, Modifier.drawnHeight(36.dp), atEnd = false)
            } else {
                item(key = "header") { SectionLabel("Other abilities", Modifier.padding(top = 12.dp)) }
                itemsIndexed(others, key = { _, a -> a.id }) { i, a ->
                    AbilityRow(a, a.id == current, legal = false, null) { onPick(a.id) }
                    if (i < others.lastIndex && a.id != current) PixelDivider()
                }
            }
            if (usage != null && share.isNotEmpty()) item(key = "source") { UsageSourceLine(usage.live, usage.source, Modifier.drawnHeight(24.dp)) }
        }
    }
}

/** One ability: its name over what it does, and its [share] of the Pokémon's sets. The [selected] one is the selected row. */
@Composable
private fun AbilityRow(a: Ability, selected: Boolean, legal: Boolean, share: Double?, onClick: () -> Unit) {
    val t = MaterialTheme.pokiType
    val spoken = listOfNotNull(
        a.name, share?.let { "${sharePercent(it)}% of its sets" }, if (!legal) "not legal on this Pokémon" else if (!a.champions) "not in Champions yet" else null, a.desc.ifEmpty { null },
    ).joinToString(", ")
    val words: @Composable (Color) -> Unit = { muted ->
        Text(a.name, style = t.cardTitle, color = if (selected || legal && a.champions) Color.Unspecified else muted)
        if (!legal) NotInChampionsNote(muted, text = "Not legal on this Pokémon")
        else if (!a.champions) NotInChampionsNote(muted)
        if (a.desc.isNotEmpty()) Text(a.desc, style = t.caption, color = muted)
    }
    val number = share?.let { s -> @Composable { Text("${sharePercent(s)}%", style = t.numberDense, fontWeight = FontWeight.SemiBold, maxLines = 1, softWrap = false) } }
    if (selected) return SelectedRow(spoken, onClick = onClick, trailing = number) { words(it) }
    Row(
        Modifier.fillMaxWidth().heightIn(min = 47.dp).pixelClickable(role = Role.Button, onClick = onClick).semantics(mergeDescendants = true) { contentDescription = spoken }
            .padding(vertical = 7.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f).clearAndSetSemantics {}, verticalArrangement = Arrangement.spacedBy(2.dp)) { words(MaterialTheme.colorScheme.onSurfaceVariant) }
        number?.let { Box(Modifier.clearAndSetSemantics {}) { it() } }
    }
}

// ---- Doubles spread (spec 4) ----

/**
 * A spread move in Doubles, as a section on the page ([CalcSection]): its hit on the other foe and, when the move hits allies, on
 * the user's ally. Tap a row to change it.
 * "Hits one target" drops the 75% cut (the other target fainted, protects or is immune) and the partner rows with it.
 */
/** The spread section's switch (B17). */
internal const val ONE_TARGET_LABEL = "Only one target (full damage)"

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun SpreadCard(
    state: CalcUiState, onPick: (Partner) -> Unit, onRemove: (Partner) -> Unit, onOneTarget: (Boolean) -> Unit, modifier: Modifier = Modifier,
) {
    val lines = state.spread ?: return
    val oneTarget = state.oneTarget == true
    // Wave 3, item 6: the explanations sit behind the section's "?"; the switch's label says what it does on its own.
    var open by rememberSection("spread", false)
    Column(modifier) {
        ExpandRow(
            "Spread hit", open, { open = !open }, "spread hit", trailing = if (oneTarget) "One target" else lines.joinToString(" · ") { it.role }.ifEmpty { null },
            action = if (open) ({ HelpButton(SPREAD_HELP, boxed = false) }) else null,
        )
        if (!open) return@Column
        // B17: the label says what it does; the switch is the shared new style.
        SwitchRow(ONE_TARGET_LABEL, null, oneTarget, onChange = onOneTarget)
        val roles = if (oneTarget) emptyList() else listOfNotNull(Partner.FOE2, Partner.ALLY.takeIf { state.hitsAlly })
        fun label(role: Partner) = if (role == Partner.FOE2) "Foe 2" else "Ally"
        roles.forEach { role -> lines.firstOrNull { it.role == label(role) }?.let { SpreadRow(it, { onPick(role) }, { onRemove(role) }) } }
        // The Pokémon not picked yet share one row of equal-width buttons; a lone one keeps its own width.
        val missing = roles.filter { r -> lines.none { it.role == label(r) } }
        if (missing.isNotEmpty()) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            missing.forEach { role ->
                PixelButton(
                    if (role == Partner.FOE2) "Add foe 2" else "Add ally", { onPick(role) }, if (missing.size > 1) Modifier.weight(1f) else Modifier,
                    style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = if (role == Partner.FOE2) "Add foe 2" else "Add your ally",
                )
            }
        }
    }
}

/** The Spread hit section's "?": what spread damage is, and when to turn on "Only one target". */
internal val SPREAD_HELP = HelpTopic(
    "Spread hit",
    listOf("Spread moves do 75% to each target when they hit more than one.", "Turn on Only one target when the other target fainted, protects or is immune: the move then does full damage."),
    "Earthquake on two foes: 75% each.",
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SpreadRow(line: SpreadLine, onChange: () -> Unit, onRemove: () -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        FlowRow(
            Modifier.weight(1f).heightIn(min = Dense.rowMin).pixelClickable(role = Role.Button, onClickLabel = "Change ${line.role}", onClick = onChange),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalArrangement = Arrangement.spacedBy(2.dp),
            itemVerticalAlignment = Alignment.CenterVertically,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                SpriteDisc(line.species.spriteId, line.species.types.first(), Sprites.inline, contentDescription = null)
                Column {
                    Text(line.role, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(breakAfterHyphen(displayName(line.species)), Modifier.realName(displayName(line.species)), style = MaterialTheme.pokiType.bodyLarge)
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Text(line.range, style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium, softWrap = false)
                KoVerdictBadge(line.badge, line.kind, compact = true, hits = line.hits)
            }
        }
        PixelIconButton(PixelIcons.cross, "Remove ${line.role}", onRemove)
    }
}

// ---- Speed against the meta (spec 4, MetaSpeed) ----

/** "Outspeeds 71% of the top 50"; a tap lists who is slower, tied and faster. */
fun metaSpeedText(m: MetaSpeedShare, trickRoom: Boolean = false): String =
    // Under Trick Room the slower Pokémon moves first, so the share that matters is who is faster.
    if (trickRoom) "Trick Room: moves before ${Math.round(m.outspedBy.size * 100.0 / m.total)}% of the top ${m.total}"
    else "Outspeeds ${Math.round(m.share * 100)}% of the top ${m.total}"

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun MetaSpeedSheet(state: CalcUiState, m: MetaSpeedShare, onDismiss: () -> Unit) {
    PixelBottomSheet(onDismiss) {
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            item {
                Text("${displayName(state.attacker.species)}: ${state.attackerSpeed} Speed", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
                Text(metaSpeedText(m, state.inputs.trickRoom) + state.metaSpeedNote?.let { ". $it" }.orEmpty(), style = MaterialTheme.pokiType.body)
            }
            listOf("Slower" to m.outspeeds, "Speed tie" to m.ties, "Faster" to m.outspedBy).forEach { (title, list) ->
                if (list.isNotEmpty()) {
                    item(key = title) { SectionLabel("$title (${list.size})", Modifier.padding(top = 16.dp)) }
                    items(list, key = { "$title:${it.id}" }) { SpeedEntryRow(it) }
                }
            }
            // A4: the credit is the sheet's quiet footer, after the lists. This sheet has no game data, so it cannot compare
            // regulations: the line just names the source.
            state.usage?.let { u -> item(key = "source") { BestSourceLine(u, Modifier.padding(top = Spacing.md)) } }
        }
    }
}

@Composable
private fun SpeedEntryRow(e: MetaSpeedEntry) =
    Row(Modifier.fillMaxWidth().heightIn(min = 40.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        SpriteSlot(e.spriteId, e.type, Sprites.inline, contentDescription = null)
        Text(breakAfterHyphen(e.name), Modifier.weight(1f).realName(e.name), style = MaterialTheme.pokiType.body)
        // Right-aligned to a fixed least width, so Speed and usage stay in their columns whatever the digits.
        Text("${e.speed}", Modifier.widthIn(min = 32.dp), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.Medium, textAlign = TextAlign.End, softWrap = false)
        // Live data ranks without shares: its rank, never a made-up 0%.
        Text(if (e.rankOnly) "#${e.rank}" else String.format(Locale.ROOT, "%.1f%%", e.usage * 100), Modifier.widthIn(min = 48.dp), style = MaterialTheme.pokiType.numberDense, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.End, softWrap = false)
    }
