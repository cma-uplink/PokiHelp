package app.pokihelp.feature.teams

import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.feature.dex.Duelist
import app.pokihelp.feature.dex.moveLine
import app.pokihelp.feature.dex.koWord
import app.pokihelp.feature.dex.fieldText
import app.pokihelp.feature.dex.spWords
import app.pokihelp.feature.dex.verdictText
import app.pokihelp.feature.dex.possessive
import android.content.ClipData
import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.Feedback
import app.pokihelp.core.designsystem.Rhythm
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.ActionSheet
import app.pokihelp.core.designsystem.components.ColumnHead
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.GuessTag
import app.pokihelp.core.designsystem.components.HelpButton
import app.pokihelp.core.designsystem.components.ItemTile
import app.pokihelp.core.designsystem.components.PickLine
import app.pokihelp.core.designsystem.components.PickerDialog
import app.pokihelp.core.designsystem.components.PixelBottomSheet
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelButtonSize
import app.pokihelp.core.designsystem.components.PixelButtonStyle
import app.pokihelp.core.designsystem.components.PixelDivider
import app.pokihelp.core.designsystem.components.PixelIconButton
import app.pokihelp.core.designsystem.components.PixelSearchBar
import app.pokihelp.core.designsystem.components.RankedPokemonRow
import app.pokihelp.core.designsystem.components.SectionLabel
import app.pokihelp.core.designsystem.components.SegmentedControl
import app.pokihelp.core.designsystem.components.SelectRow
import app.pokihelp.core.designsystem.components.SheetAction
import app.pokihelp.core.designsystem.components.SkeletonBlock
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.StatusText
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.designsystem.components.TextLink
import app.pokihelp.core.designsystem.components.hideKeyboardOnDrag
import app.pokihelp.core.designsystem.components.listRowHeight
import app.pokihelp.core.designsystem.components.peekOnRow
import app.pokihelp.core.designsystem.components.realName
import app.pokihelp.core.designsystem.pixelClickable
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.rememberFeedback
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.SURE_KO
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.filterRoster
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.dex.Edge
import app.pokihelp.feature.dex.MatchupDetail
import app.pokihelp.feature.dex.MatchupDetailBody
import app.pokihelp.feature.dex.MatchupSet
import app.pokihelp.feature.dex.MetaView
import app.pokihelp.feature.dex.SpRows
import app.pokihelp.feature.dex.statRows
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.page.LIVE_GUESS_NOTE
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** "112–134%": a hit's range in whole percent, rounded down, so 99.9% never reads as a KO. */
internal fun wholeRange(h: Hit): String = "${kotlin.math.floor(h.damage.minPercent).toInt()}–${kotlin.math.floor(h.damage.maxPercent).toInt()}%"

/** How a hit ends in a word or two: "OHKO", "81% OHKO", "2HKO", "3 hits", "no KO". */
internal fun koShort(h: Hit): String {
    val ko = h.ko ?: return "no KO"
    val likely = h.uses
    return when {
        ko.hits >= LONG_KO || likely != null && likely >= LONG_KO && ko.chance < 0.1 -> "${likely ?: ko.hits} hits"
        ko.chance >= SURE_KO -> koWord(ko.hits)
        else -> "${(ko.chance * 100).toInt().coerceAtLeast(1)}% ${koWord(ko.hits)}"
    }
}

/** From this many hits on, a KO is told as "3 hits". */
private const val LONG_KO = 3

/** One side's best hit on one line: "Ice Beam 112–134% · OHKO", with why it may not land. */
internal fun hitLine(h: Hit?, none: String): String =
    if (h == null) none else listOfNotNull("${h.move.name} ${wholeRange(h)}", koShort(h), h.catch).joinToString(" · ")

/** Who moves first, that one's Speed first: "Garchomp first · 253 vs 85", "Both 253". Two of the same kind are told apart by "Your". */
internal fun firstLine(r: CounterRow, threat: String): String {
    val own = displayName(r.species).let { if (it == threat) "Your $it" else it }
    val foe = if (own == "Your $threat") "Their $threat" else threat
    return when (r.order) {
        Order.TIE -> "Both ${r.speed}"
        Order.FIRST -> "$own first" + (if (r.speed <= r.threatSpeed) " by priority" else "") + " · ${r.speed} vs ${r.threatSpeed}"
        Order.LAST -> "$foe first" + (if (r.speed >= r.threatSpeed) " by priority" else "") + " · ${r.threatSpeed} vs ${r.speed}"
    }
}

/** What TalkBack reads for a row: the name, the verdict, both hits in full and the Speed line. */
internal fun counterSpoken(r: CounterRow): String =
    listOf(displayName(r.species), verdictWord(r), dealtVerdict(r.dealt), takenVerdict(r.taken), speedLine(r)).joinToString(". ")

/** "Wins", "Speed tie", "Loses", or "Draw" when neither side gets a KO. */
internal fun verdictWord(r: CounterRow): String = if (isDraw(r)) "Draw" else r.matchup.label

internal fun verdictTone(r: CounterRow): StatusTone = when {
    isDraw(r) -> StatusTone.NEUTRAL
    r.matchup == Matchup.WINS -> StatusTone.GOOD
    r.matchup == Matchup.SPEED_TIE -> StatusTone.WARN
    else -> StatusTone.BAD
}

internal fun itemName(data: GameData, id: String?): String = id?.let { data.itemsById[it]?.name ?: it } ?: "No item"

/** "Choice Scarf · Jolly · 32 Atk 32 Spe": the threat's set in one line; the few points left over in HP are not worth a word. */
internal fun setCaption(data: GameData, build: TeamSlot): String {
    val big = Stat.entries.filter { build.sp[it] > 0 }.let { all -> all.filter { build.sp[it] > 2 }.ifEmpty { all } }
    return listOf(itemName(data, build.item), build.nature.displayName, big.joinToString(" ") { "${build.sp[it]} ${it.short}" }.ifEmpty { "No SP" }).joinToString(" · ")
}

internal fun quickNames(data: GameData, team: Team): String = team.slots.mapNotNull { battleSpecies(data, it) }.joinToString(", ") { displayName(it) }

/** The threat on its page: a tap on it edits its set, "Change" picks another. */
@Composable
internal fun ThreatCard(data: GameData, t: Species, build: TeamSlot, onSet: () -> Unit, onChange: () -> Unit) = PixelSurface(
    Modifier.fillMaxWidth(), shape = PixelShapes.c6, color = MaterialTheme.colorScheme.surfaceContainer, border = MaterialTheme.colorScheme.outline,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        val name = displayName(t)
        Row(
            Modifier.weight(1f).heightIn(min = 56.dp).pixelClickable(role = Role.Button, onClickLabel = "Edit its set", onClick = onSet).semantics(mergeDescendants = true) {}
                .padding(start = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            val stones = remember(data) { megaTypesByItem(data.species) }
            SpriteSlot(t.spriteId, t.types.first(), Dense.listSprite, contentDescription = null, itemId = build.item, itemMegaTypes = build.item?.let(stones::get))
            Column(Modifier.weight(1f)) {
                Text(name, Modifier.realName(name), style = MaterialTheme.pokiType.cardTitle, maxLines = 2, overflow = TextOverflow.Ellipsis)
                Text(setCaption(data, build), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
            }
        }
        PixelButton("Change", onChange, Modifier.padding(start = 8.dp, end = 10.dp), style = PixelButtonStyle.Secondary, size = PixelButtonSize.Compact, spokenText = "Change the threat")
    }
}

/** One Pokémon against the threat: name and verdict, your best hit, its best hit, and who moves first. */
@Composable
internal fun CounterRowView(r: CounterRow, threat: String, divider: Boolean = true, onOpen: () -> Unit) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth().pixelClickable(role = Role.Button, onClickLabel = "Open the matchup", onClick = onOpen).peekOnRow(r.species.spriteId)
            .clearAndSetSemantics { contentDescription = counterSpoken(r) }.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(displayName(r.species), Modifier.weight(1f), style = t.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
                StatusText(verdictWord(r), verdictTone(r))
            }
            HitLine("You", hitLine(r.dealt, "No damaging move that lands"))
            HitLine("Them", hitLine(r.taken, "No damaging move that lands"))
            Text(firstLine(r, threat), style = t.caption, color = soft)
        }
    }
    if (divider) PixelDivider()
}

@Composable
private fun HitLine(who: String, words: String) = Row {
    val t = MaterialTheme.pokiType
    Text(who, Modifier.widthIn(min = 36.dp), style = t.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
    Text(words, Modifier.weight(1f), style = t.caption, maxLines = 2, overflow = TextOverflow.Ellipsis)
}

/** The heads over [TwoItemRow]s: the team (a tap picks another), then the two items. */
@Composable
internal fun TwoItemHead(a: String, b: String, onTeam: () -> Unit) = ColumnHead(Modifier.padding(top = Rhythm.block), Spacing.sm) {
    Text("Your team", Modifier.weight(1f).pixelClickable(role = Role.Button, onClickLabel = "Choose the team", onClick = onTeam), maxLines = 1, softWrap = false)
    Text(a, Modifier.width(resultColumn()), maxLines = 1, overflow = TextOverflow.Ellipsis)
    Text(b, Modifier.width(resultColumn()), maxLines = 1, overflow = TextOverflow.Ellipsis)
}

/** 84dp for "▲ Loses" over "Takes 89–105%"; wider with larger text. */
@Composable
private fun resultColumn(): Dp = 84.dp * LocalDensity.current.fontScale.coerceIn(1f, 1.3f)

/** One Pokémon against the threat with each of two items: the verdict and the damage it takes. */
@Composable
internal fun TwoItemRow(r: CounterRow, b: CounterRow?, itemA: String, itemB: String, divider: Boolean = true, onOpen: () -> Unit) {
    val spoken = "${displayName(r.species)}. With $itemA: ${verdictWord(r)}, ${takes(r)}. With $itemB: " + (b?.let { "${verdictWord(it)}, ${takes(it)}" } ?: "No result")
    Row(
        Modifier.fillMaxWidth().heightIn(min = listRowHeight()).pixelClickable(role = Role.Button, onClickLabel = "Open the matchup", onClick = onOpen).peekOnRow(r.species.spriteId)
            .clearAndSetSemantics { contentDescription = spoken }.padding(top = 7.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically,
    ) {
        SpriteSlot(r.species.spriteId, r.species.types.first(), Dense.listSprite, contentDescription = null)
        Text(displayName(r.species), Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle, maxLines = 1, overflow = TextOverflow.Ellipsis)
        listOf(r, b).forEach { x ->
            Column(Modifier.width(resultColumn())) {
                if (x == null) Text("No result", style = MaterialTheme.pokiType.caption)
                else {
                    StatusText(verdictWord(x), verdictTone(x))
                    Text(takes(x), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, softWrap = false)
                }
            }
        }
    }
    if (divider) PixelDivider()
}

/** "Takes 41–49%"; "Takes nothing" when the threat can't hit it. */
internal fun takes(r: CounterRow): String = r.taken?.let { "Takes ${wholeRange(it)}" } ?: "Takes nothing"

/** Under the team: the three best counters of all Pokémon, the rest behind a link. Skeleton rows while they are worked out. */
@Composable
internal fun BestCountersPart(best: BestCounters?, threat: String, all: Boolean, onAll: () -> Unit, onOpen: (speciesId: String) -> Unit) {
    SectionLabel("Best counters", Modifier.padding(top = Spacing.lg))
    when {
        best == null -> repeat(BEST_SHOWN) { SkeletonBlock(Modifier.fillMaxWidth().padding(vertical = 8.dp).height(72.dp)) }
        best.rows.isEmpty() -> Text("No Pokémon wins against this set one against one.", style = MaterialTheme.pokiType.body)
        else -> {
            val rows = best.rows.take(if (all) best.rows.size else BEST_SHOWN)
            rows.forEachIndexed { i, r -> CounterRowView(r, threat, divider = i < rows.lastIndex) { onOpen(r.species.id) } }
            if (!all && best.rows.size > BEST_SHOWN) TextLink("Show all ${best.rows.size}", onAll, atEnd = false)
        }
    }
}

private const val BEST_SHOWN = 3

/** The matchup a row opens: with item A, with item B while two are compared, and the Pokémon's [slot]. */
internal data class CounterPair(val a: CounterRow, val b: CounterRow?, val slot: TeamSlot)

/** One side of the detail sheet, from the set the test used. */
private fun sideOf(data: GameData, slot: TeamSlot, side: Side): MatchupSet {
    val s = data.speciesById.getValue(side.speciesId)
    val ability = abilityOf(side, s)
    return MatchupSet(
        s, displayName(s), side, emptyList(), null, item = itemName(data, side.item ?: slot.item), ability = data.abilitiesById[ability]?.name ?: ability, abilityId = ability,
        nature = side.nature.displayName, spread = spWords(side.sp),
    )
}

/**
 * [r] as the detail sheet of the Pokémon page shows a matchup, from the same judge as the row: the verdict there never differs from the row's
 * word. [threat] holds [threatSlot]; [setLabel] says where that set comes from.
 */
internal fun counterDetail(data: GameData, r: CounterRow, slot: TeamSlot, threat: Side, threatSlot: TeamSlot, setLabel: String): MatchupDetail {
    val me = sideOf(data, slot, r.member)
    val foe = sideOf(data, threatSlot, threat).let { if (it.name == me.name) it.copy(name = "Their ${it.name}") else it }
    val byPriority = r.order == Order.FIRST && r.speed <= r.threatSpeed || r.order == Order.LAST && r.speed >= r.threatSpeed
    fun duelist(s: MatchupSet, h: Hit?, theirs: Hit?) = Duelist(s.name, h?.move?.name, h?.uses, h?.turnsAgainst(theirs), h?.ko?.let { it.hits == h.uses && it.chance >= SURE_KO } == true)
    val (words, winner) = verdictText(duelist(me, r.dealt, r.taken), duelist(foe, r.taken, r.dealt), r.order, byPriority)
    val judged = when { isDraw(r) || r.matchup == Matchup.SPEED_TIE -> null; r.matchup == Matchup.WINS -> 0; else -> 1 }
    // The judge also counts what the plain hits don't show, such as the HP left after the first hit: then its answer alone is said.
    val verdict = if (winner == judged) words else when (judged) { 0 -> "${me.name} wins one against one"; 1 -> "${foe.name} wins one against one"; else -> if (isDraw(r)) "Neither KOs the other" else "The Speed tie decides it" }
    val calc = calcInputsFor(r, threat)
    return MatchupDetail(
        MetaView.STRONG_AGAINST, me, foe, me, foe, listOfNotNull(r.dealt?.let { moveLine(data, it, threat, r.field) }), r.taken?.let { moveLine(data, it, r.member, r.field) },
        speedLine(r), trickRoom = if (byPriority || r.speed == r.threatSpeed) null else "Under Trick Room, ${if (r.speed < r.threatSpeed) me.name else foe.name} moves first",
        verdict, when (judged) { 0 -> Edge.PAGE; 1 -> Edge.OTHER; else -> Edge.EVEN }, source = "${foe.name}: $setLabel",
        field = fieldText(data, r.field, listOf(me, foe), intimidateCounts = true), calc,
        first = when (r.order) { Order.FIRST -> "${me.name} first"; Order.LAST -> "${foe.name} first"; Order.TIE -> "Speed tie" },
        speeds = "${r.speed} vs ${r.threatSpeed}", byPriority = byPriority, setsAre = "As tested",
    )
}

/** The detail of one row, with a switch between the two items while they are compared. */
@Composable
internal fun CounterDetailSheet(data: GameData, state: CounterUiState, pair: CounterPair, build: TeamSlot, onOpenCalc: (CalcInputs) -> Unit, onDismiss: () -> Unit) {
    var second by rememberSaveable { mutableStateOf(false) }
    val threat = state.threat ?: return
    PixelBottomSheet(onDismiss, title = "${displayName(pair.a.species)} vs ${displayName(threat)}", titleAction = { HelpButton(COUNTERS_HELP, boxed = false) }) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            if (state.compare) SegmentedControl(
                listOf(itemName(data, build.item), itemName(data, state.itemB)), if (second) 1 else 0, { second = it == 1 }, Modifier.fillMaxWidth().padding(bottom = Spacing.sm),
            )
            val b = second && state.compare
            val row = if (b) pair.b else pair.a
            val side = if (b) state.threatSideB else state.threatSide
            if (row == null || side == null) Text("No result", style = MaterialTheme.pokiType.body)
            else {
                val d = remember(row, side, build) { counterDetail(data, row, pair.slot, side, if (b) build.copy(item = state.itemB) else build, closedSetLabel(state.edited, state.fromUsage, state.setNote)) }
                MatchupDetailBody(d, d.calc?.let { c -> { onDismiss(); onOpenCalc(c) } })
            }
        }
    }
}

/** Choose the threat (or a quick team's Pokémon): the last ones tested, then the most used, then all; a search looks through all. */
@Composable
internal fun ThreatPicker(title: String, state: CounterUiState, recent: List<String>, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    var query by rememberSaveable { mutableStateOf("") }
    val roster = state.roster
    val found = remember(roster, query) { if (query.isBlank()) emptyList() else filterRoster(roster, query) }
    val last = remember(roster, recent) { recent.mapNotNull { id -> roster.firstOrNull { it.id == id } } }
    val others = remember(roster, state.ranked) { state.ranked.mapTo(HashSet()) { it.species.id }.let { r -> roster.filter { it.id !in r } } }
    PickerDialog(title, onDismiss) {
        PixelSearchBar(query, { query = it }, "Search ${roster.size} Pokémon", Modifier.padding(horizontal = 16.dp), onClear = { query = "" })
        LazyColumn(Modifier.fillMaxWidth().hideKeyboardOnDrag(), contentPadding = PaddingValues(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 16.dp)) {
            fun plain(rows: List<Species>, key: String) = items(rows, key = { key + it.id }) { s -> DexRow(displayName(s), s.types, s.spriteId, onClick = { onPick(s.id) }) }
            if (query.isNotBlank()) {
                plain(found, "f:")
                if (found.isEmpty()) item { Text("No Pokémon found. Check the spelling or try a shorter name.", style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                return@LazyColumn
            }
            if (last.isNotEmpty()) {
                item(key = "last") { SectionLabel("Last threats") }
                plain(last, "l:")
            }
            if (state.ranked.isNotEmpty()) {
                item(key = "used") { SectionLabel("Most used", Modifier.padding(top = if (last.isEmpty()) 0.dp else Rhythm.block)) }
                items(state.ranked, key = { "u:" + it.species.id }) { r ->
                    val name = displayName(r.species)
                    RankedPokemonRow(
                        r.rank, name, r.species.types, r.species.spriteId,
                        "$name, rank ${r.rank}" + r.share?.let { ", ${shareText(it)}" }.orEmpty(), { onPick(r.species.id) }, clickLabel = "Choose $name", arrow = false,
                        value = r.share?.let { p -> { Text(shareText(p), style = MaterialTheme.pokiType.numberDense, fontWeight = FontWeight.SemiBold, color = MaterialTheme.pokiColors.value, maxLines = 1, softWrap = false) } },
                    )
                    PixelDivider()
                }
            }
            if (others.isNotEmpty()) item(key = "all") { SectionLabel(if (state.ranked.isEmpty()) "All Pokémon" else "Other Pokémon", Modifier.padding(top = if (last.isEmpty() && state.ranked.isEmpty()) 0.dp else Rhythm.block)) }
            plain(others, "o:")
        }
    }
}

/** The team the threat is tested against: the saved ones, the quick team, and starting a quick team ([onQuick] null: there is one). */
@Composable
internal fun TeamPickDialog(state: CounterUiState, onTeam: (String) -> Unit, onQuick: (() -> Unit)?, onDismiss: () -> Unit) = PickerDialog("Your team", onDismiss) {
    Column(Modifier.verticalScroll(rememberScrollState()).selectableGroup().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
        state.teams.forEach { t -> PickLine(teamLabel(t.name), t.id == state.team?.id, { onTeam(t.id) }, Modifier.fillMaxWidth()) }
        if (onQuick != null) PixelButton("Quick team", onQuick, Modifier.fillMaxWidth().padding(top = Spacing.sm), style = PixelButtonStyle.Secondary, icon = PixelIcons.plus, spokenText = "Build a quick team")
    }
}

/** The threat's item (or, when [second], the other one to compare), its most used first. */
@Composable
internal fun ThreatItemSheet(data: GameData, state: CounterUiState, build: TeamSlot, second: Boolean, onPick: (String?) -> Unit, onDismiss: () -> Unit) {
    val megaTypes = remember(data) { megaTypesByItem(data.species) }
    val held = if (second) state.itemB else build.item
    val own = remember(data, build.speciesId) { build.speciesId?.let(data.speciesById::get)?.let { ownStones(data, it) }.orEmpty() }
    ItemSheet(
        remember(data, own, held) { itemsForSlot(data.items.sortedBy { it.name }, megaTypes.keys, own, held) }, held, megaTypes, onPick, onDismiss, data.notInChampionsItems,
        suggested = { UsageItems(state, megaTypes) { onPick(it) } },
    )
}

/** What the order of the threat's items and abilities rests on. Live data gives an order only; a share names its source ("Smogon"). */
internal fun sharesCaption(state: CounterUiState): String = if (state.rankOnly) "most used first" else "share of its sets" + state.sourceLabel?.let { " · $it" }.orEmpty()

/** The top of the item sheet: the threat's most used items, with their share where one is known, while the search is empty. */
@Composable
private fun ColumnScope.UsageItems(state: CounterUiState, megaTypes: Map<String, List<String>>, onPick: (String) -> Unit) {
    if (state.items.isEmpty()) return
    SectionLabel(if (state.sourceLabel == SAMPLE_LABEL) "Sample items" else "Top items", caption = sharesCaption(state))
    state.items.forEach { (item, p) ->
        Row(
            Modifier.fillMaxWidth().heightIn(min = 56.dp).pixelClickable(role = Role.Button) { onPick(item.id) }.padding(horizontal = 8.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            ItemTile(item.id, megaTypes[item.id])
            Text(item.name, Modifier.weight(1f), style = MaterialTheme.pokiType.cardTitle)
            if (!state.rankOnly) Text(shareText(p), style = MaterialTheme.pokiType.numberDense, textAlign = TextAlign.End)
        }
        PixelDivider()
    }
}

private enum class SetPick { ITEM, ABILITY, NATURE, SP, MOVE, SHOWDOWN }

/**
 * The threat's set: every part opens its picker, and the results behind the sheet follow at once. "Most used set" puts the usage set back; copying
 * and pasting a Showdown set stand behind the title's More.
 */
@Composable
internal fun ThreatSetSheet(data: GameData, state: CounterUiState, t: Species, build: TeamSlot, actions: CounterActions, onMessage: (String) -> Unit, onDismiss: () -> Unit) {
    var pick by rememberSaveable { mutableStateOf<SetPick?>(null) }
    var moveIndex by rememberSaveable { mutableIntStateOf(0) }
    var notes by rememberSaveable { mutableStateOf(emptyList<String>()) }
    fun edit(change: (TeamSlot) -> TeamSlot) { notes = emptyList(); actions.onEdit(change) }
    val close = { pick = null }
    val scope = rememberCoroutineScope() // outlives the Showdown menu, which closes before its action runs
    if (pick != SetPick.SP) PixelBottomSheet( // the SP sheet takes its place
        onDismiss, title = "${possessive(displayName(t))} set",
        titleAction = { PixelIconButton(PixelIcons.more, "Copy or paste a Showdown set", { pick = SetPick.SHOWDOWN }, boxed = false) },
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SetSourceLine(state)
            notes.forEach { NoteRow(it) }
            SelectRow("Item", itemName(data, build.item), { pick = SetPick.ITEM })
            AbilitySelect(data, build, t) { pick = SetPick.ABILITY }
            NatureField(build.nature, { pick = SetPick.NATURE })
            SelectRow("SP", spSummary(build.sp), { pick = SetPick.SP })
            Column {
                SectionLabel("Moves")
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    build.moves.forEachIndexed { i, id ->
                        val m = id?.let(data.movesById::get)
                        SelectRow(
                            "Move ${i + 1}", m?.name ?: "Add a move", { moveIndex = i; pick = SetPick.MOVE }, labelShown = false, empty = m == null,
                            leading = m?.let { { TypeIcon(it.type) } },
                        )
                    }
                }
            }
            if (state.threatMoves == 0) NoteRow("Give it a damaging move to see what it does to your team.")
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelButton(
                    if (state.fromUsage) "Most used set" else "Default build", { notes = emptyList(); actions.onTopSet() }, Modifier.weight(1f), style = PixelButtonStyle.Secondary, enabled = state.edited,
                    spokenText = if (state.fromUsage) "Put back the most used set" else "Put back the default build",
                )
                PixelButton("Done", onDismiss, Modifier.weight(1f))
            }
        }
    }
    when (pick) {
        SetPick.ITEM -> ThreatItemSheet(data, state, build, second = false, { id -> edit { it.copy(item = id) }; close() }, close)
        SetPick.ABILITY -> AbilityPickDialog(data, state, build, { id -> edit { it.copy(ability = id) }; close() }, close)
        SetPick.NATURE -> NatureSheet(build.nature, { n -> edit { it.copy(nature = n) }; close() }, close)
        SetPick.SP -> ThreatSpSheet(data, t, build, { sp -> edit { it.copy(sp = sp) } }, close)
        SetPick.MOVE -> build.speciesId?.let(data.speciesById::get)?.let { species ->
            MoveSheet(
                remember(species) { learnableMoves(data, species) }, build.moves.getOrNull(moveIndex) != null,
                { id -> val i = moveIndex; edit { b -> b.copy(moves = b.moves.toMutableList().also { it[i] = id }) }; close() }, close,
            )
        }
        SetPick.SHOWDOWN -> ShowdownSheet(data, build, state.roster, { slot, n -> if (slot != null) actions.onPaste(slot); notes = n }, onMessage, scope, close)
        null -> {}
    }
}

/** Where the set comes from: the user's edits, the usage set (its nature and SP may be typical ones), or the default build. */
@Composable
private fun SetSourceLine(state: CounterUiState) {
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    if (!state.edited && !state.fromUsage) Text(DEFAULT_BUILD_NOTE, style = MaterialTheme.pokiType.body, color = soft)
    else if (!state.edited && state.setNote == LIVE_GUESS_NOTE) Row(horizontalArrangement = Arrangement.spacedBy(Spacing.sm), verticalAlignment = Alignment.CenterVertically) {
        Text(LIVE_GUESS_NOTE, Modifier.weight(1f, fill = false), style = MaterialTheme.pokiType.caption, color = soft)
        GuessTag()
    }
}

/** The ability field; a Mega's is fixed by its stone, and the base form's pick is kept for when the stone comes off. */
@Composable
private fun AbilitySelect(data: GameData, build: TeamSlot, t: Species, onClick: () -> Unit) {
    fun name(id: String) = data.abilitiesById[id]?.name ?: id
    if (!t.isMega) { SelectRow("Ability", build.ability?.let(::name) ?: "No ability", onClick, empty = build.ability == null); return }
    SelectRow("Ability", "${name(t.abilities.slot0)} (Mega)", {}, enabled = false)
    build.ability?.let { Text("Without the stone: ${name(it)}", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) }
}

@Composable
private fun AbilityPickDialog(data: GameData, state: CounterUiState, build: TeamSlot, onPick: (String) -> Unit, onDismiss: () -> Unit) {
    val species = build.speciesId?.let(data.speciesById::get) ?: return
    PickerDialog("Ability", onDismiss) {
        Column(Modifier.selectableGroup().padding(start = 16.dp, end = 16.dp, bottom = 12.dp)) {
            if (state.abilityShares.isNotEmpty()) Text(sharesCaption(state).replaceFirstChar(Char::uppercase), style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant)
            abilitiesByUse(abilityIds(species), state.abilityShares).forEach { id ->
                val name = data.abilitiesById[id]?.name ?: id
                PickLine(state.abilityShares[id]?.takeIf { !state.rankOnly }?.let { "$name · ${shareText(it)}" } ?: name, build.ability == id, { onPick(id) }, Modifier.fillMaxWidth())
            }
        }
    }
}

/** How long the SP sliders rest before the verdicts are worked out again. */
const val SP_DEBOUNCE_MS = 150L

/**
 * The threat's Stat Points; the total budget is kept by [withSp]. The sliders follow the finger from a local draft; the build
 * gets it after [SP_DEBOUNCE_MS] of rest, and at once when the sheet closes.
 */
@Composable
internal fun ThreatSpSheet(data: GameData, t: Species, build: TeamSlot, onChange: (Stats) -> Unit, onDismiss: () -> Unit) {
    var draft by remember { mutableStateOf(build.sp) }
    val max = data.rules.maxSpPerStat
    LaunchedEffect(draft) {
        if (draft == build.sp) return@LaunchedEffect
        delay(SP_DEBOUNCE_MS)
        onChange(draft)
    }
    val done = { if (draft != build.sp) onChange(draft); onDismiss() }
    PixelBottomSheet(done, title = "${possessive(displayName(t))} SP") {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
            val rows = remember(t, draft, build.nature) { statRows(t, draft, build.nature.plus, build.nature.minus, max) }
            SpRows(rows, draft, max, data.rules.maxSpTotal, { stat, n -> draft = withSp(draft, stat, n, max, data.rules.maxSpTotal) })
            PixelButton("Done", done, Modifier.fillMaxWidth().padding(top = 12.dp))
        }
    }
}

/** Copies the threat's set as Showdown text, or reads one from the clipboard: [onPasted] gets the set (null when it can't be used) and what to say about it. The menu is gone while [scope] still works. */
@Composable
private fun ShowdownSheet(data: GameData, build: TeamSlot, roster: List<Species>, onPasted: (TeamSlot?, List<String>) -> Unit, onMessage: (String) -> Unit, scope: CoroutineScope, onDismiss: () -> Unit) {
    val clipboard = LocalClipboard.current
    val context = LocalContext.current
    val fire = rememberFeedback()
    ActionSheet(
        "Showdown set",
        listOf(
            SheetAction("Copy this set", PixelIcons.copy, "As Showdown text") {
                scope.launch {
                    clipboard.setClipEntry(ClipEntry(ClipData.newPlainText("Showdown set", formatShowdownSet(build, data))))
                    if (Build.VERSION.SDK_INT <= Build.VERSION_CODES.S_V2) onMessage("Copied") // Android 13+ confirms copies itself
                    else fire(Feedback.Success) // no bar there to carry the blip, so fire it here
                }
            },
            SheetAction("Paste a set", PixelIcons.download, "Copy one Showdown set first") {
                scope.launch {
                    val clip = clipboard.getClipEntry()?.clipData
                    // coerceToText can read a content URI: off the main thread.
                    val text = withContext(Dispatchers.IO) { clip?.takeIf { it.itemCount > 0 }?.getItemAt(0)?.coerceToText(context)?.toString().orEmpty() }
                    val import = parseShowdownSet(text, data)
                    val slot = import.slot
                    val battle = slot?.let { battleSpecies(data, it) }
                    when {
                        slot == null || battle == null -> onPasted(null, import.notes.ifEmpty { listOf("No Pokémon found in the text.") })
                        battle !in roster -> onPasted(null, listOf("Counters can't use ${displayName(battle)} yet."))
                        else -> onPasted(slot, import.notes)
                    }
                }
            },
        ),
        onDismiss,
    )
}
