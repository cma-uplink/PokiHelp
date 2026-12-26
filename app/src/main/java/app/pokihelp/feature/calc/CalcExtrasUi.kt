package app.pokihelp.feature.calc

import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.domain.displayName
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.widthIn
import androidx.compose.ui.text.style.TextAlign
import app.pokihelp.core.designsystem.components.SpriteSlot
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import android.content.ActivityNotFoundException
import android.content.Intent
import app.pokihelp.core.data.Ability
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.HelpTopic
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.KoVerdictBadge
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.SectionHeader
import app.pokihelp.core.designsystem.components.SpriteDisc
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.MetaSpeedEntry
import app.pokihelp.core.domain.MetaSpeedShare
import app.pokihelp.core.domain.normalizeForSearch
import app.pokihelp.core.domain.rankByName
import app.pokihelp.feature.meta.BestSourceLine
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.feature.teams.NotInChampionsNote
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.feature.teams.copyText
import app.pokihelp.feature.teams.share.ShareIcons
import kotlinx.coroutines.launch
import java.util.Locale

// ---- Help (J0 HelpButton topics, one per calc tool) ----

val DAMAGE_HELP = HelpTopic(
    "Damage calc",
    listOf(
        "Pick an attacker, its move and a defender. The card on top shows the damage as a share of the defender's HP. Scroll and a short version stays pinned; tap it to see it in full.",
        "Attacker and Defender switch the panel under them; tap the chosen one again to change the Pokémon. \"Meta set\", when the data has one, fills the most common real build. The Showdown button pastes a set in or copies one out.",
        "Open Field for weather, screens and ally effects. Every boost the calc used is listed on the Applied line. Stat tiers, Counters and the prep tools are under Pro tools.",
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
    CALC_FOOTNOTE_LINES,
    "Incineroar at +1 Defense from a stat boost: the calc still uses its plain Defense, so the real hit is smaller.",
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
 * "Meta set" (top real-usage build) and one Showdown button (paste in, copy out) beside a side's numbers. "Meta set" shows only
 * when it can act (no greyed button and no note saying why); the Showdown button always works, so it always shows.
 */
@Composable
internal fun SideTools(state: CalcUiState, side: CalcSide, actions: CalcActions) {
    val view = if (side == CalcSide.ATTACKER) state.attacker else state.defender
    val set = if (side == CalcSide.ATTACKER) state.meta?.attacker else state.meta?.defender
    val reason = metaSetReason(state.meta, set, displayName(view.species))
    val who = if (side == CalcSide.ATTACKER) "attacker" else "defender"
    var menu by rememberSaveable(side) { mutableStateOf(false) }
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs), verticalAlignment = Alignment.CenterVertically) {
        if (reason == null) PixelButton(
            "Meta set", { actions.onMetaSet(side) },
            style = PixelButtonStyle.Secondary, icon = PixelIcons.sparkle,
            spokenText = "Fill the $who's top meta set" + (state.meta?.let { ", ${it.source}" } ?: ""),
        )
        PixelIconButton(PixelIcons.copy, "Showdown text for the $who", { menu = true }, boxed = false)
    }
    if (menu) ActionSheet(
        "Showdown set",
        listOf(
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
        ),
    ) { menu = false }
}

/** The side's live-set note (how a live set it holds was read), or null. Never why there is no meta set: the button just hides. */
internal fun metaSetNote(meta: MetaSets?, side: CalcSide): String? = if (side == CalcSide.ATTACKER) meta?.attackerNote else meta?.defenderNote

/** The muted line under a side's numbers: [metaSetNote], when there is one. */
@Composable
internal fun MetaSetNote(state: CalcUiState, side: CalcSide) {
    metaSetNote(state.meta, side)?.let {
        Text(it, style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** The Android share sheet with the calc as one Smogon-style line. */
@Composable
internal fun ShareCalcButton(actions: CalcActions) {
    val context = LocalContext.current
    PixelIconButton(ShareIcons.share, "Share this calc as text", {
        val text = actions.shareText() ?: return@PixelIconButton
        val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
        try { context.startActivity(Intent.createChooser(send, "Share calc")) } catch (e: ActivityNotFoundException) { actions.onMessage("No app can share text") }
    })
}

// ---- Ability picker (spec 4): own abilities, the rest behind a link ----

/**
 * The species' own abilities; "Show all abilities" reveals every other one, greyed and marked "Not legal on this Pokémon",
 * still selectable so the player can test a what-if.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CalcAbilitySheet(all: List<Ability>, own: List<Ability>, current: String, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    // A foreign ability already picked opens the full list, so the current choice is in view.
    var showAll by rememberSaveable { mutableStateOf(own.none { it.id == current }) }
    var query by rememberSaveable { mutableStateOf("") }
    val ownIds = remember(own) { own.mapTo(HashSet()) { it.id } }
    val others = remember(all, ownIds, query) {
        val rest = all.filter { it.id !in ownIds }.sortedBy { it.name }
        if (normalizeForSearch(query).isEmpty()) rest else rankByName(rest, query, rest.size) { it.name }
    }
        // Full height from the start: a state that changed with "Show all" would rebuild the sheet and animate it again.
    PixelBottomSheet(onDismiss) {
        Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text("Choose ability", Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
            if (showAll) PixelSearchBar(query, { query = it }, "Search other abilities", onClear = { query = "" })
        }
        LazyColumn(Modifier.fillMaxWidth(), contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 24.dp)) {
            items(own, key = { it.id }) { AbilityRow(it, it.id == current, legal = true) { onPick(it.id) }; PixelDivider() }
            if (!showAll) item(key = "all") {
                Row(
                    Modifier.fillMaxWidth().heightIn(min = 48.dp).pixelClickable(role = Role.Button) { showAll = true }.padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PixelIcon(PixelIcons.chevronDown, null)
                    Text("Show all abilities", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.primary)
                }
            } else {
                item(key = "header") { SectionHeader("Other abilities", Modifier.padding(top = 16.dp)) }
                items(others, key = { it.id }) { AbilityRow(it, it.id == current, legal = false) { onPick(it.id) }; PixelDivider() }
            }
        }
    }
}

@Composable
private fun AbilityRow(a: Ability, selected: Boolean, legal: Boolean, onClick: () -> Unit) {
    val c = MaterialTheme.colorScheme
    val muted = c.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().semantics { this.selected = selected }.pixelClickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 56.dp).padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(a.name, style = MaterialTheme.pokiType.cardTitle, color = if (legal && a.champions) Color.Unspecified else muted)
            if (!legal) NotInChampionsNote(muted, text = "Not legal on this Pokémon")
            else if (!a.champions) NotInChampionsNote(muted)
            if (a.desc.isNotEmpty()) Text(a.desc, style = MaterialTheme.pokiType.body, color = muted)
        }
        if (selected) PixelIcon(PixelIcons.check, "Selected")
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
    CalcSection({ SectionLabel("Spread hit") { HelpButton(SPREAD_HELP, boxed = false) } }, modifier) {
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
                    item(key = title) { SectionHeader("$title (${list.size})", Modifier.padding(top = 16.dp)) }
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
