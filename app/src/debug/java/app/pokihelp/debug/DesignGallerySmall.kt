package app.pokihelp.debug

import app.pokihelp.core.designsystem.components.TwoSidedBar
import app.pokihelp.core.designsystem.components.PickLine
import app.pokihelp.core.designsystem.components.FilterSwitchRow
import app.pokihelp.core.designsystem.components.TypeChoiceGrid
import app.pokihelp.core.designsystem.components.FilterValueRow
import app.pokihelp.core.designsystem.components.NameCaptionRow
import app.pokihelp.core.designsystem.components.MoveRow
import app.pokihelp.core.designsystem.components.MoveRowHeads
import app.pokihelp.core.designsystem.components.DexRow
import app.pokihelp.core.designsystem.components.DexRowHeads
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.*
import app.pokihelp.core.designsystem.art.*
import app.pokihelp.core.designsystem.components.*

/** The rows of the hand-off's component table that are not on the A9 sheet. */
internal val SMALL_PARTS = listOf(
    GalleryPart("small-1-tiles", "Tiles and boxed rows") { TilesPart() },
    GalleryPart("small-2-marks", "Marks, steps, grid squares") { MarksPart() },
    GalleryPart("small-3-tables", "Tables, lines, pinned bar") { TablesPart() },
    GalleryPart("small-4-bars", "Top bar, bottom bar, action bar", bleed = true) { BarsPart() },
    GalleryPart("small-5-dex", "Dex rows, filter rows, choice grid") { DexParts() },
)

@Composable
private fun TilesPart() = Stack {
    Line { listOf(IconMeaning.Calc to "Calc", IconMeaning.TypeChart to "Type chart", IconMeaning.Counters to "Counters", IconMeaning.Tracker to "Tracker").forEach { (i, t) -> ToolTileSmall(i, t, t, {}, Modifier.weight(1f)) } }
    Note("Tool tile, small")
    Line {
        ToolTileWide(IconMeaning.VsMeta, "Vs the meta", "One Pokémon, top threats", {}, Modifier.weight(1f))
        ToolTileWide(IconMeaning.KoOdds, "KO odds", "Over two turns", {}, Modifier.weight(1f))
    }
    Note("Tool tile, wide")
    BoxedRow("Bench and next moves", {}, icon = { AppIcon(IconMeaning.Collection, null, size = AppIconSize.section) })
    Note("One row in its own box")
    Line { SideTile("Attacker", "Garchomp", "Dragon", null, true, {}, Modifier.weight(1f)); SideTile("Defender", "Incineroar", "Fire", null, false, {}, Modifier.weight(1f)) }
    Note("Attack or defence side: chosen, not chosen")
    var type by remember { mutableStateOf("Fire") }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        SHEET_TYPES.chunked(typeTileColumns()).forEach { row -> Line(4.dp) { row.forEach { TypePickTile(it, it == type, { type = it }, Modifier.weight(1f), single = true) } } }
    }
    Note("Type picker tile")
    Line { listOf(IconMeaning.Calc to "Damage", IconMeaning.Tracker to "Item", IconMeaning.Counters to "Faint").forEach { (i, t) -> LogButton(t, i, {}, Modifier.weight(1f)) } }
    Note("Log button")
    Line {
        BattleTile("Garchomp", "Life Orb", "Dragon", null, 0.62f, "62%", {}, Modifier.weight(1f), listOf("+1 Atk", "−1 Spe"))
        BattleTile("Incineroar", "Sitrus Berry", "Fire", null, 0.15f, "15%", {}, Modifier.weight(1f))
    }
    Note("Battle tile")
}

@Composable
private fun MarksPart() = Stack {
    var card by remember { mutableIntStateOf(1) }
    var lead by remember { mutableStateOf(true) }
    PageDots(3, card, { card = (card + 1) % 3 })
    Note("Page dots")
    Line { MiniTag("Not owned"); MiniTag("Ally"); MiniTag("+1 Atk", dense = true) }
    Note("Mini tag, and in dense rows")
    Line(16.dp) { RadioMark(true); RadioMark(false) }
    Note("Radio")
    StepBar(4, 1, labels = listOf("Core", "Speed", "Cover", "Check"))
    Note("Step bar")
    Line(16.dp) { VerdictBlock("Win", StatusTone.GOOD); VerdictBlock("Even", StatusTone.WARN); VerdictBlock("Loss", StatusTone.BAD) }
    Note("Verdict block")
    Line(6.dp) {
        MatchupSquare(StatusTone.GOOD, "", {}, strong = true); MatchupSquare(StatusTone.GOOD, "", {}); MatchupSquare(StatusTone.WARN, "", {})
        MatchupSquare(StatusTone.BAD, "", {}); MatchupSquare(StatusTone.BAD, "", {}, strong = true); MatchupSquare(StatusTone.GOOD, "", {}, chosen = true)
    }
    Note("Matchup square: five tones, and chosen")
    Line { BringMark("Bring", lead, { lead = it }, "Bring Garchomp"); BringMark("Lead", !lead, { lead = !it }, "Lead Garchomp") }
    Note("Bring and lead marks")
    ToEdges { TurnOrderLine("Turn order", listOf(null to "Dragon", null to "Fire", null to "Grass", null to "Water"), "") }
    Note("Turn order line")
    Line(6.dp) { listOf(FieldIcons.trickRoom).forEach { FieldIcon(it) }; Text("Trick Room", style = MaterialTheme.pokiType.body) }
    Note("Field icon")
}

@Composable
private fun DexParts() = Stack {
    Column {
        DexRowHeads("Speed")
        DexRow("Sneasler", listOf("Fighting", "Poison"), null, number = 903, value = "120", owned = true, onClick = {})
        DexRow("Garchomp", listOf("Dragon", "Ground"), null, number = 445, value = "102", tag = "+1 form", chosen = true, onClick = {}, divider = false)
    }
    Note("Dex row, and the one open beside the list")
    Column {
        DexRowHeads("BST", stats = listOf("HP", "Atk", "Def", "SpA", "SpD", "Spe"))
        DexRow("Garchomp", listOf("Dragon", "Ground"), null, stats = listOf(108, 130, 95, 80, 85, 102), value = "600", onClick = {}, divider = false)
    }
    Note("Pro mode")
    Column {
        MoveRowHeads(28.dp)
        MoveRow("Flare Blitz", "Fire", "Physical", 120, 100, 16, onClick = {}, typeSize = 28.dp)
    }
    Note("Move row with its heads")
    NameCaptionRow("Intimidate", "Lowers the Attack of the opponents", {}, arrow = true, divider = false) { Text("24", style = MaterialTheme.pokiType.numberDense) }
    Note("Name and caption row")
    var open by remember { mutableStateOf(true) }
    var on by remember { mutableStateOf(true) }
    var types by remember { mutableStateOf(setOf("Fire")) }
    Column {
        FilterValueRow("Type", null, {}, types = listOf("Fire")); PixelDivider()
        FilterValueRow("Stat", "Speed at least 100", {}); PixelDivider()
        FilterValueRow("Move", null, {}); PixelDivider()
        FilterValueRow("Type", "${types.size} picked", { open = !open }, open = open)
        if (open) TypeChoiceGrid(types, { types = if (it in types) types - it else types + it })
        PixelDivider()
        FilterSwitchRow("Owned only", on, { on = it })
    }
    Note("Filter rows: another picker, in place, switch")
    Line { PickLine("Low to high", !on, { on = false }, Modifier.weight(1f)); PickLine("High to low", on, { on = true }, Modifier.weight(1f)) }
    Note("Lines of a short list")
    Line { TwoSidedBar(102, true, true, Modifier.weight(1f)); TwoSidedBar(80, false, false, Modifier.weight(1f)) }
    Note("Two-sided stat bar")
}

@Composable
private fun TablesPart() = Stack {
    val t = MaterialTheme.pokiType
    Column {
        ColumnHead { Text("Name", Modifier.weight(1f)); Text("Usage", Modifier.width(52.dp), textAlign = TextAlign.End); Text("Change", Modifier.width(56.dp), textAlign = TextAlign.End) }
        listOf(Triple("Sneasler", "Fighting", "41.4%"), Triple("Rillaboom", "Grass", "34.9%")).forEachIndexed { i, (n, type, u) ->
            DenseTableRow(n, type, null, "", {}) {
                Text(u, Modifier.width(52.dp), style = t.numberDense, textAlign = TextAlign.End)
                ChangeNumber(if (i == 0) "+5.8" else "−0.6", i == 0, Modifier.width(56.dp).wrapContentWidth(Alignment.End))
            }
            PixelDivider()
        }
    }
    Note("Column head, dense table row")
    RollTable(listOf(94, 96, 96, 97, 98, 99, 100, 102, 103, 104, 105, 106, 108, 109, 110, 112))
    Note("Roll table")
    EventLine("Regional Championships", "12 Dec 2026 · 512 players") { TextLink("Open", {}) }
    Note("Event line")
    GoalLine("Rating", "1612", "of 1700", 0.56f); PixelDivider(); GoalLine("Win rate", "60.0%", "of 55%", 1f)
    Note("Goal row")
    Column {
        var on by remember { mutableStateOf(true) }
        SectionLabel("Appearance", icon = IconMeaning.Appearance)
        SettingsLine("Mascot", caption = "Shows on empty pages") { PixelSwitch(on, { on = it }) }
        SettingsLine("Theme") { Text("System", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant); PixelGlyph(Glyphs.chevronRight, tint = MaterialTheme.colorScheme.onSurfaceVariant) }
    }
    Note("Settings section and rows")
    ToEdges { PinnedBar { Mon("Dragon", 32.dp); Text("Garchomp", Modifier.weight(1f), style = t.cardTitle); TextLink("Open", {}); TextLink("Clear", {}) } }
    Note("Pinned bar")
}

private val NAV = listOf("Home" to IconMeaning.Home, "Dex" to IconMeaning.Dex, "Calc" to IconMeaning.Calc, "Teams" to IconMeaning.Teams, "Meta" to IconMeaning.Meta).map { (t, i) -> PixelNavItem(t, i) }

@Composable
private fun BarsPart() = Column {
    PixelTopAppBar("Meta", titleEnd = { SelectPill("Doubles · M-D", {}, "Format", "Change") }) { PixelIconButton(PixelIcons.search, "Search", {}, boxed = false); PixelIconButton(PixelIcons.more, "More", {}, boxed = false) }
    PixelTopAppBar("Type chart", navigationIcon = { PixelIconButton(PixelIcons.back, "Back", {}, boxed = false) }) { HelpQuestion("Help", {}) }
    Spacer(Modifier.height(16.dp))
    var on by remember { mutableIntStateOf(0) }
    PixelNavigationBar(NAV, on, { on = it })
    Spacer(Modifier.height(16.dp))
    BottomActionBar { PixelButton("Compare", {}, Modifier.weight(1f), PixelButtonStyle.Secondary); PixelButton("Apply", {}, Modifier.weight(1f)) }
}

/** The shared states Z1 to Z14 of designs/screens/12-settings. */
internal val STATE_PARTS = listOf(
    GalleryPart("z01a-loading-list", "Z1a Loading list") { SkeletonRows(count = 5) },
    GalleryPart("z01b-loading-card", "Z1b Loading card") { SkeletonTeamCard() },
    GalleryPart("z01c-loading-pop-up", "Z1c Loading pop-up", bleed = true) { Box(Modifier.fillMaxWidth().height(440.dp)) { PickerDialogLayout("Garchomp", {}, insets = WindowInsets(0)) { SkeletonPopUpBody({}, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) } } },
    GalleryPart("z02-offline", "Z2 Offline") { Column { OfflineLine("26 Dec 2026"); UsageRows(2) } },
    GalleryPart("z03-could-not-read", "Z3 Could not read") { LoadProblemState(LoadProblem.Unreadable, {}) },
    GalleryPart("z04-not-found", "Z4 Not found") { LoadProblemState(LoadProblem.NotFound, {}) },
    GalleryPart("z05-message", "Z5 Message") { ToEdges { Stack { PixelSnackbar("Code copied"); PixelSnackbar("Deleted Sun Offense", actionLabel = "Undo") } } },
    GalleryPart("z06-help", "Z6 Help sheet", bleed = true) { HelpSheetBody(USAGE_HELP) },
    GalleryPart("z07-dialog", "Z7 Dialog", bleed = true) { StateDialogs() },
    GalleryPart("z08-long-press-menu", "Z8 Long-press menu") { LongPressMenuBody(monActions(), {}) },
    GalleryPart("z09-pull-to-refresh", "Z9 Pull to refresh", bleed = true) { Column(verticalArrangement = Arrangement.spacedBy(16.dp)) { RefreshSpot(); RefreshSpot(mascot = false) } },
    GalleryPart("z10a-field-error", "Z10a Field error") { FieldErrors() },
    GalleryPart("z10b-field-number", "Z10b Number field") { NumberField() },
    GalleryPart("z11-disabled-reason", "Z11 Disabled with its reason") { DisabledReasons() },
    GalleryPart("z12-landscape", "Z12 Landscape phone", bleed = true) { LandscapeRail() },
    GalleryPart("z13-nothing-selected", "Z13 Nothing selected") { NothingSelected("Pick a Pokémon. Its page opens here.", Modifier.height(240.dp)) },
    GalleryPart("z14-type-tip", "Z14 Type tip") { TypeTipPart() },
)

@Composable
private fun UsageRows(count: Int) {
    val t = MaterialTheme.pokiType
    listOf(Triple("Sneasler", listOf("Fighting", "Poison"), "White Herb 43%"), Triple("Rillaboom", listOf("Grass"), "Miracle Seed 64%")).take(count).forEachIndexed { i, (name, types, item) ->
        if (i > 0) PixelDivider()
        RankedPokemonRow(i + 1, name, types, null, "", {}, caption = item) { Text(if (i == 0) "41.4%" else "34.9%", style = t.numberDense); ChangeNumber(if (i == 0) "+5.8" else "−0.6", i == 0) }
    }
}

private val USAGE_HELP = HelpTopic(
    "How to read usage", emptyList(),
    marks = listOf(
        HelpMark("Share of teams that have it") { Text("41.4%", style = MaterialTheme.pokiType.label) }, HelpMark("Points more than last month") { ChangeNumber("+5.8", true, style = MaterialTheme.pokiType.label) },
        HelpMark("One place up in the list") { ChangeNumber("1", true, style = MaterialTheme.pokiType.label) }, HelpMark("Share of its sets with the item") { Text("43%", style = MaterialTheme.pokiType.label) },
    ),
    exampleRow = { UsageRows(1) },
)

@Composable
private fun StateDialogs() = Column(Modifier.fillMaxWidth().background(MaterialTheme.pokiColors.scrim), verticalArrangement = Arrangement.spacedBy((-16).dp)) {
    PixelDialogSurface(Modifier.fillMaxWidth()) { ConfirmDialogBody("Replace this team?", "Replace", {}, {}, text = "Rain Balance has a new version.") }
    PixelDialogSurface(Modifier.fillMaxWidth()) { ConfirmDialogBody("Delete Sun Offense?", "Delete", {}, {}, delete = true) }
}

private fun monActions() = listOf(
    SheetAction("Open", IconMeaning.Dex) {}, SheetAction("Add to team", IconMeaning.Add) {}, SheetAction("Compare", PixelIcons.compare) {},
    SheetAction("Open in Calc", IconMeaning.Calc) {}, SheetAction("Don’t suggest", Glyphs.ban.icon) {}.apart(),
)

@Composable
private fun FieldErrors() = Stack(22.dp) {
    PixelTextField("Rain Balance", {}, "Team name")
    PixelTextField("", {}, "Team name", error = "Enter a name")
    PixelTextField("0", {}, "Rank", error = "1 or more")
}

@Composable
private fun NumberField() = Line(12.dp) {
    var hp by remember { mutableIntStateOf(24) }
    Text("HP", Modifier.weight(1f), style = MaterialTheme.pokiType.body)
    NumberBox(hp, 32, { hp = it }, "HP", hint = "0 to 32")
}

@Composable
private fun DisabledReasons() = Stack {
    PixelButton("Improve team", {}, Modifier.fillMaxWidth(), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Needs six Pokémon")
    Line(align = Alignment.Top) {
        PixelButton("Try again", {}, Modifier.weight(1f), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Next check in 21 h.")
        PixelButton("Compare", {}, Modifier.weight(1f), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Choose two Pokémon")
    }
}

@Composable
private fun LandscapeRail() = Row(Modifier.height(360.dp)) {
    var on by remember { mutableIntStateOf(4) }
    var tab by remember { mutableIntStateOf(0) }
    PixelNavigationRail(NAV, on, { on = it })
    Column(Modifier.weight(1f)) {
        OneLineTopBar("Meta", listOf("Usage", "Movers", "Teams", "Watchlist"), tab, { tab = it }, titleEnd = { SelectPill("Doubles · M-D", {}, "", "") }) {
            PixelIconButton(PixelIcons.search, "Search", {}, boxed = false)
            PixelIconButton(HelpGlyph.question, "Help", {}, boxed = false)
        }
        Column(Modifier.padding(start = 16.dp, end = 24.dp, top = 4.dp)) { UsageRows(2) }
    }
}

@Composable
private fun TypeTipPart() = Column {
    UsageRows(1)
    TipFace("Ground", Modifier.align(Alignment.CenterHorizontally))
}
