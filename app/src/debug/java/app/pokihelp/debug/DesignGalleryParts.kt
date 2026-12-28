package app.pokihelp.debug

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.*
import app.pokihelp.core.designsystem.art.*
import app.pokihelp.core.designsystem.components.*
import app.pokihelp.feature.teams.valueInk
import app.pokihelp.core.domain.Nature
import app.pokihelp.feature.teams.NatureValue
import app.pokihelp.feature.teams.PickRow
import app.pokihelp.feature.teams.page.ItemRow

/** One part of the design system in all its states. [bleed]: the part draws its own page edge to edge. */
class GalleryPart(val id: String, val title: String, val bleed: Boolean = false, val content: @Composable () -> Unit)

/** The 21 parts of A9, in the order and with the words of designs/A9-components.html, so a picture of one lies over the drawing. */
internal val A9_PARTS = listOf(
    GalleryPart("a9-01-button", "1. Button") { Buttons() },
    GalleryPart("a9-02-icon-button", "2. Icon button") { IconButtons() },
    GalleryPart("a9-03-chip", "3. Chip") { Chips() },
    GalleryPart("a9-04-segmented-control", "4. Segmented control") { Segments() },
    GalleryPart("a9-05-tab-row", "5. Tab row") { Tabs() },
    GalleryPart("a9-06-search-field", "6. Search field") { SearchFields() },
    GalleryPart("a9-07-select-row", "7. Select row") { SelectRows() },
    GalleryPart("a9-08-controls", "8. Switch, checkbox, stepper, slider, field") { Controls() },
    GalleryPart("a9-09-type-tag", "9. Type tag and category badge") { TypeTags() },
    GalleryPart("a9-10-sprite-frame", "10. Sprite frame") { SpriteFrames() },
    GalleryPart("a9-11-status-badge", "11. Status badge and grade tile") { Badges() },
    GalleryPart("a9-12-rows", "12. Pokémon, move, item and result row") { Rows() },
    GalleryPart("a9-13-bars", "13. Bars and trend line") { Bars() },
    GalleryPart("a9-14-section", "14. Section label, divider, footer, help") { Sections() },
    GalleryPart("a9-15-pop-up", "15. Pop-up", bleed = true) { PopUp() },
    GalleryPart("a9-16-bottom-sheet", "16. Bottom sheet") { SheetButton() },
    GalleryPart("a9-17-dialog", "17. Dialog", bleed = true) { Dialogs() },
    GalleryPart("a9-18-action-row", "18. Action row") { ActionRows(teamActions(), {}) },
    GalleryPart("a9-19-message-bar", "19. Message bar") { Messages() },
    GalleryPart("a9-20-page-states", "20. Empty, skeleton, offline, error") { PageStates() },
    GalleryPart("a9-21-before-after", "21. Before and after row") { ChangeRows() },
)

/** The small slanted words under a state. */
@Composable
internal fun Note(text: String) = Text(text, style = MaterialTheme.pokiType.caption, fontStyle = FontStyle.Italic, color = MaterialTheme.colorScheme.onSurfaceVariant)

@Composable
internal fun Stack(gap: Dp = 12.dp, content: @Composable ColumnScope.() -> Unit) = Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(gap), content = content)

@Composable
internal fun Line(gap: Dp = 8.dp, modifier: Modifier = Modifier, align: Alignment.Vertical = Alignment.CenterVertically, content: @Composable RowScope.() -> Unit) =
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(gap), verticalAlignment = align, content = content)

@Composable
private fun Buttons() = Stack {
    PixelButton("Apply", {}, Modifier.fillMaxWidth())
    ButtonStates("Apply", PixelButtonStyle.Primary)
    PixelButton("Open page", {}, Modifier.fillMaxWidth(), PixelButtonStyle.Secondary)
    ButtonStates("Compare", PixelButtonStyle.Secondary)
    Line {
        PixelButton("New team", {}, Modifier.weight(1f), icon = appIconVector(IconMeaning.Add))
        PixelButton("Paste", {}, Modifier.weight(1f), PixelButtonStyle.Secondary, icon = PixelIcons.copy)
    }
    Note("With icon")
    Line {
        PixelButton("Shiny", {}, style = PixelButtonStyle.Secondary, icon = appIconVector(IconMeaning.Shiny), size = PixelButtonSize.Compact)
        PixelButton("Change", {}, style = PixelButtonStyle.Secondary, icon = PixelIcons.swap, size = PixelButtonSize.Compact)
        PixelButton("Calc", {}, style = PixelButtonStyle.Secondary, icon = PixelIcons.calc, size = PixelButtonSize.Compact)
    }
    Line {
        val style = PixelButtonStyle.Secondary
        PixelButton("Try again", {}, style = style, size = PixelButtonSize.Compact)
        PixelButton("Try again", {}, style = style, size = PixelButtonSize.Compact, pressed = true)
        PixelButton("Try again", {}, style = style, size = PixelButtonSize.Compact, enabled = false)
        PixelButton("Try again", {}, style = style, size = PixelButtonSize.Compact, loading = true, shorter = listOf("Try"))
    }
    Note("Small: normal, pressed, disabled, loading")
}

@Composable
private fun ButtonStates(label: String, style: PixelButtonStyle) = Line {
    listOf("Pressed", "Disabled", "Loading").forEach {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            PixelButton(label, {}, Modifier.fillMaxWidth(), style, pressed = it == "Pressed", enabled = it != "Disabled", loading = it == "Loading")
            Note(it)
        }
    }
}

@Composable
private fun IconButtons() = Stack {
    val icons = listOf("Back" to PixelIcons.back, "Search" to PixelIcons.search, "Help" to HelpGlyph.question, "More" to PixelIcons.more, "Close" to PixelIcons.close)
    @Composable fun Item(name: String, on: Boolean, enabled: Boolean) {
        PixelIconButton(icons.first { it.first == name }.second, name, {}, selected = on, enabled = enabled, boxed = false)
    }
    Row(Modifier.offset(x = (-12).dp)) { icons.forEach { Item(it.first, false, true) } }
    Note("Plain")
    Row(Modifier.offset(x = (-4).dp)) { listOf("Search", "Help", "More").forEach { Item(it, true, true) } }
    Note("On")
    Row(Modifier.offset(x = (-12).dp)) { listOf("Back", "Search", "Help", "More").forEach { Item(it, false, false) } }
    Note("Disabled")
}

@Composable
private fun Chips() = Stack {
    var berries by remember { mutableStateOf(true) }
    var ground by remember { mutableStateOf(true) }
    Line { PixelFilterChip("Choice", false, {}); PixelFilterChip("Berries", berries, { berries = !berries }) }
    Note("Off, on")
    Line {
        PixelFilterChip("Fire", false, {}, leading = { TypeIcon("Fire", nameOnLongPress = false) })
        PixelFilterChip("Ground", ground, { ground = !ground }, leading = { TypeIcon("Ground", nameOnLongPress = false) })
    }
    Note("With icon")
    Line { PixelFilterChip("Ground", true, {}, leading = { TypeIcon("Ground", nameOnLongPress = false) }, onRemove = {}) }
    Note("Removable")
    PixelDivider()
    var pick by remember { mutableStateOf("Choice") }
    CompactFilterRow(null, ITEM_FILTERS.map { FilterOption(it, it == pick, { pick = it }, role = androidx.compose.ui.semantics.Role.RadioButton) }, single = true, title = "Items")
    Note("Filter line at 360 dp")
}

private val ITEM_FILTERS = listOf("Popular", "Choice", "Berries", "Damage boost", "Mega Stones", "Resist Berries")

@Composable
private fun Segments() = Stack {
    listOf(listOf("Doubles", "Singles") to 0, listOf("Damage", "Reverse", "Saved") to 1, listOf("Stats", "Usage", "Matchups", "Moves") to 2).forEach { (names, start) ->
        var on by remember { mutableIntStateOf(start) }
        SegmentedControl(names, on, { on = it }, Modifier.fillMaxWidth())
        Note("${names.size} options")
    }
}

/** Draws its content [by] wider on both sides than the space it has: a row that runs to the page's edges. */
@Composable
internal fun ToEdges(by: Dp = 16.dp, content: @Composable () -> Unit) = androidx.compose.ui.layout.Layout(content) { m, k ->
    val pad = by.roundToPx()
    val p = m.map { it.measure(k.copy(minWidth = k.maxWidth + 2 * pad, maxWidth = k.maxWidth + 2 * pad)) }
    layout(k.maxWidth, p.maxOf { it.height }) { p.forEach { it.place(-pad, 0) } }
}

private val TEAM_TABS = listOf("Summary", "Defense", "Offense", "Threats", "Speed", "Damage")

@Composable
private fun Tabs() = Stack {
    var a by remember { mutableIntStateOf(0) }
    var b by remember { mutableIntStateOf(0) }
    var c by remember { mutableIntStateOf(1) }
    ToEdges { PixelTabRow(listOf("Stats", "Usage", "Matchups", "Moves"), a, { a = it }) }
    Note("4 tabs, equal widths")
    ToEdges { PixelTabRow(TEAM_TABS, b, { b = it }) }
    Note("6 tabs at 360 dp, label widths")
    val density = LocalDensity.current
    CompositionLocalProvider(LocalDensity provides Density(density.density, 1.3f)) { ToEdges { PixelTabRow(TEAM_TABS, c, { c = it }) } }
    Note("6 tabs at font size 1.3 (proposal)")
}

@Composable
private fun SearchFields() = Stack {
    var empty by remember { mutableStateOf("") }
    var typed by remember { mutableStateOf("Garch") }
    PixelSearchBar(empty, { empty = it }, "Search 383 Pokémon", Modifier.fillMaxWidth())
    Note("Empty")
    PixelSearchBar(typed, { typed = it }, "Search 383 Pokémon", Modifier.fillMaxWidth())
    Note("Typing, with clear button")
}

@Composable
private fun SelectRows() = Stack {
    SelectRow("Item", "Life Orb", {}, leading = { ItemTile("lifeorb", null, size = 20.dp) })
    SelectRow("Nature", {}) { NatureValue(Nature.JOLLY, it) }
    SelectRow("Move 3", "Add a move", {}, empty = true)
    Note("Filled, with change arrows, empty")
    Line { SelectRow("Item", "Life Orb", {}, Modifier.weight(1f)); SelectRow("Ability", "Rough Skin", {}, Modifier.weight(1f)) }
    Note("Two in one row")
}

@Composable
private fun Controls() = Stack(8.dp) {
    var on by remember { mutableStateOf(true) }
    var boost by remember { mutableIntStateOf(1) }
    var hp by remember { mutableIntStateOf(2) }
    var atk by remember { mutableIntStateOf(32) }
    var name by remember { mutableStateOf("Rain Balance") }
    var empty by remember { mutableStateOf("") }
    Line(16.dp, Modifier.height(48.dp)) {
        PixelSwitch(false, {}); PixelSwitch(on, { on = it }); PixelSwitch(false, {}, enabled = false)
        Spacer(Modifier.width(16.dp))
        PixelCheckbox(false, {}); PixelCheckbox(on, { on = it })
    }
    Note("Switch off, on, disabled. Checkbox off, on")
    PixelDivider()
    PixelStepper("Attack boost", boost, { boost = (boost + it).coerceIn(-6, 6) })
    Note("Stepper")
    PixelDivider()
    SpSlider("HP", hp, { hp = it })
    SpSlider("Atk", atk, { atk = it })
    Note("SP slider with number box")
    PixelDivider()
    PixelTextField(name, { name = it }, "Team name")
    PixelTextField(empty, { empty = it }, "Team name", error = "Enter a name")
    Note("Text field, with error")
}

/** The order of the sheet. */
internal val SHEET_TYPES = listOf(
    "Normal", "Fire", "Water", "Electric", "Grass", "Ice", "Fighting", "Poison", "Ground", "Flying", "Psychic", "Bug", "Rock", "Ghost", "Dragon", "Dark", "Steel", "Fairy",
)

@Composable
private fun TypeTags() = Stack {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        repeat(3) { col -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { SHEET_TYPES.filterIndexed { i, _ -> i % 3 == col }.forEach { TypeChip(it) } } }
    }
    Note("Full")
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SHEET_TYPES.chunked(9).forEach { line -> Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { line.forEach { TypeIcon(it) } } }
    }
    Note("Icon only, same order")
    PixelDivider()
    Line(24.dp) { listOf("Physical", "Special", "Status").forEach { Line { MoveCategorySymbol(it); Text(it, style = MaterialTheme.pokiType.body) } } }
    Note("Category badge")
}

@Composable
internal fun Mon(type: String, size: Dp, item: String? = null, mega: List<String>? = null, watch: Boolean = false) =
    SpriteSlot(null, type, size, contentDescription = null, itemId = item, itemMegaTypes = mega, watch = watch)

@Composable
private fun SpriteFrames() = Stack {
    Line(16.dp, align = Alignment.Bottom) { Mon("Dragon", 32.dp); Mon("Dragon", 40.dp); Mon("Dragon", 56.dp) }
    Note("32, 40, 56")
    Line(16.dp, Modifier.padding(4.dp), Alignment.Bottom) {
        Mon("Dragon", 32.dp, "lifeorb"); Mon("Dragon", 40.dp, "lifeorb"); Mon("Dragon", 56.dp, "lifeorb")
        Mon("Fire", 40.dp, watch = true); Mon("Fire", 56.dp, "charizarditey", listOf("Fire", "Flying"), watch = true)
    }
    Note("With item picture, with ! mark, with both")
    Line(16.dp, align = Alignment.Bottom) {
        SkeletonBlock(Modifier.size(40.dp), PixelShapes.c2)
        SpriteSlot("garchomp", "Dragon", 40.dp, contentDescription = null)
        EmptySlot(40.dp); EmptySlot(56.dp)
    }
    Note("Loading, picture missing with retry, empty slot")
    PixelDivider()
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Mon("Water", 40.dp, "mysticwater"); Mon("Steel", 40.dp, "leftovers"); Mon("Grass", 40.dp, "miracleseed")
        Mon("Dragon", 40.dp, "lifeorb"); Mon("Ghost", 40.dp, "focussash"); Mon("Fire", 40.dp, "charizarditey", listOf("Fire", "Flying"), watch = true)
    }
    Note("Team strip")
}

@Composable
private fun Badges() = Stack {
    val words = listOf("Covered" to StatusTone.GOOD, "1 answer" to StatusTone.WARN, "Missing" to StatusTone.BAD)
    val grades = listOf("S" to StatusTone.GOOD, "A" to StatusTone.GOOD, "B" to StatusTone.WARN, "C" to StatusTone.WARN, "D" to StatusTone.BAD)
    Line { words.forEach { (t, k) -> StatusBadge(t, k) } }
    Note("Status badge")
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { words.forEach { (t, k) -> StatusText(t, k) } }
    Note("Without a fill, inside dense tables")
    PixelDivider()
    GradeSize.entries.forEach { size -> Line(12.dp) { grades.forEach { (t, k) -> GradeTile(t, k, size) } } }
    Note("Grade tile 40 and 56")
}

@Composable
private fun Rows() = Stack {
    val t = MaterialTheme.pokiType
    Column {
        SectionLabel("Pokémon row")
        RankedPokemonRow(1, "Sneasler", listOf("Fighting", "Poison"), null, "", {}, caption = "White Herb 43%") { Text("41.4%", style = t.numberDense); ChangeNumber("+5.8", true) }
        PixelDivider()
        RankedPokemonRow(4, "Incineroar", listOf("Fire", "Dark"), null, "", {}, caption = "Sitrus Berry 61%", rankMove = { RankMove(-1) }) { Text("31.3%", style = t.numberDense); ChangeNumber("−0.5", false) }
        PixelDivider()
        RankedPokemonRow(6, "Mega Charizard Y", listOf("Fire", "Flying"), null, "", {}, caption = "Charizardite Y 100%", rankMove = { RankMove(-1) }) { Text("21.3%", style = t.numberDense) }
    }
    Column {
        Row { SectionLabel("Move row", Modifier.weight(1f)); MoveListHeader(Modifier.width(IntrinsicSize.Max), columns = 2, used = true) }
        MoveRow("Fake Out", "Normal", "Physical", 40, 100, 10, columns = 2, caption = "First turn out only", used = "98%")
        PixelDivider()
        MoveRow("Parting Shot", "Dark", "Status", 0, 100, 20, columns = 2, caption = "Lowers foe’s Atk and Sp. Atk", used = "84%")
    }
    Column {
        SectionLabel("Item row")
        PickRow(true, {}, leading = { ItemTile("lifeorb", null) }, trailing = { Text("63%", style = t.numberDense, color = valueInk(onSelection = true)) }) { muted ->
            Text("Life Orb", style = t.cardTitle); Text("Holder’s attacks do 1.3× damage", style = t.caption, color = muted)
        }
        ItemRow(Item("sitrusberry", "Sitrus Berry", "Restores HP at half HP"), null, 0.41, true, "Incineroar", false, {}, {})
        PixelDivider()
        ItemRow(Item("choicescarf", "Choice Scarf", "Holder’s Speed is 1.5×"), null, 0.12, true, null, false, {}, {})
    }
    Column {
        SectionLabel("Result row")
        Result(open = false)
        PixelDivider()
        Result(open = true)
        Note("Closed, open")
    }
}

@Composable
private fun Result(open: Boolean) = DamageRow(
    "Incineroar", "Fire", null, "46.5–55.4%", 0.465f, 0.554f, KoBand.TWO_HKO, "7.8% 2HKO", "94–112 of 202 HP", itemId = "sitrusberry", open = open, onToggle = {},
    details = { Text("Always survives one hit. Two hits KO 7.8% of the time, counting Sitrus Berry.", style = MaterialTheme.pokiType.caption, color = MaterialTheme.colorScheme.onSurfaceVariant) },
)

@Composable
private fun Bars() = Stack(16.dp) {
    val t = MaterialTheme.pokiType
    val soft = MaterialTheme.colorScheme.onSurfaceVariant
    Column {
        SectionLabel("Stat bar") { Text("Base, Lv 50", style = t.caption, color = soft) }
        listOf("HP" to (108 to 183), "Atk" to (130 to 150), "Def" to (95 to 115), "SpA" to (80 to 100), "SpD" to (85 to 105), "Spe" to (102 to 122)).forEach { (n, v) ->
            Line(modifier = Modifier.padding(top = 4.dp).height(24.dp)) {
                Text(n, Modifier.widthIn(min = 32.dp), style = t.body, color = soft)
                Text("${v.first}", Modifier.widthIn(min = 32.dp), style = t.numberDense, textAlign = TextAlign.End)
                StatBar(v.first, Modifier.weight(1f), max = 200)
                Text("${v.second}", Modifier.widthIn(min = 32.dp), style = t.numberDense, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.End)
            }
        }
    }
    Column {
        SectionLabel("Usage bar")
        listOf("Life Orb" to 63, "Sitrus Berry" to 41, "Choice Scarf" to 12).forEach { (n, p) -> UsageBar(n, p / 100f, "$p%", "", Modifier.padding(top = 4.dp)) }
    }
    Column {
        SectionLabel("HP bar")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            HpBar(0.446f, 0.535f, true, "")
            Row { Text("HP left after hit", Modifier.weight(1f), style = t.caption, color = soft); Text("Sitrus at 50%", style = t.caption, color = soft) }
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionLabel("Damage bar with roll range")
        DamageLine("OHKO", KoBand.OHKO, "102–121%", 1.02f, 1.21f)
        DamageLine("7.8% 2HKO", KoBand.TWO_HKO, "46.5–55.4%", 0.465f, 0.554f)
        DamageLine("3 hits", KoBand.THREE_PLUS, "34–41%", 0.34f, 0.41f)
        DamageLine("Survives", KoBand.SURVIVES, "13–16%", 0.13f, 0.16f)
    }
    Column {
        SectionLabel("Progress bar")
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Row { Text("Wins", Modifier.weight(1f), style = t.body); Text("12 of 30", style = t.numberDense) }
            PixelProgressBar(0.4f)
        }
    }
    Column {
        SectionLabel("Trend line") { Text("Sample", style = t.caption, color = soft) }
        TrendChart(listOf(33f, 34f, 35.5f, 35f, 37f, 38.5f, 38f, 40f, 41.4f).map { (it - 33f) / 8.4f }, "")
        Row { Text("1 Dec", Modifier.weight(1f), style = t.caption, color = soft); Text("26 Dec", style = t.caption, color = soft) }
    }
}

@Composable
private fun DamageLine(word: String, band: KoBand, range: String, low: Float, high: Float) = Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
    Line { KoWord(word, band); Spacer(Modifier.weight(1f)); Text(range, style = MaterialTheme.pokiType.numberDense) }
    RollBar(low, high, MaterialTheme.scales.ko.getValue(band).band)
}

@Composable
private fun Sections() = Stack {
    var open by remember { mutableStateOf(false) }
    Stack(8.dp) {
        SectionLabel("What your team brings")
        SectionLabel("Item") { TextLink("Change", {}) }
        SectionLabel("Other ways", open = open, onToggle = { open = !open })
    }
    Note("Plain, with a link, with an arrow")
    PixelDivider()
    Note("Divider")
    Row(Modifier.height(48.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Type chart", Modifier.weight(1f), style = MaterialTheme.pokiType.title)
        HelpQuestion("Help", {}, Modifier.offset(x = 12.dp))
    }
    Note("“?” at the end of the title row")
    PixelDivider()
    LiveSourceBlock(app.pokihelp.core.data.meta.LiveSourceLines("Battle data", "updated 26 Dec 2026"))
    Note("Footer source line")
}

@Composable
private fun PopUp() = Box(Modifier.fillMaxWidth().height(500.dp)) {
    var pick by remember { mutableStateOf("Popular") }
    PickerDialogLayout("Choose item", {}, insets = WindowInsets(0)) {
        Column(Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) {
            PixelSearchBar("", {}, "Search 8 items", Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            CompactFilterRow(null, ITEM_FILTERS.map { FilterOption(it, it == pick, { pick = it }) }, single = true, title = "Items")
            listOf(
                Triple(Item("lifeorb", "Life Orb", "Holder’s attacks do 1.3× damage"), 0.63, 0), Triple(Item("sitrusberry", "Sitrus Berry", "Restores HP at half HP"), 0.41, 0),
                Triple(Item("choicescarf", "Choice Scarf", "Holder’s Speed is 1.5×"), 0.12, 0), Triple(Item("focussash", "Focus Sash", "Survives one hit from full HP"), 0.04, 0),
            ).forEachIndexed { i, (item, share, _) -> if (i > 0) PixelDivider(); ItemRow(item, null, share, true, null, false, {}, {}) }
        }
    }
}

internal fun teamActions() = listOf(
    SheetAction("Share picture", Glyphs.picture.icon, "Share as image") {}, SheetAction("Rename", Glyphs.pencil.icon, "Change the team name") {},
    SheetAction("Duplicate", Glyphs.copy.icon, "Make a copy") {}, SheetAction("Move to folder", Glyphs.folder.icon, "Keep teams in groups") {},
    SheetAction("Delete", Glyphs.trash.icon, "You can undo this", null, destructive = true) {},
)

@Composable
private fun SheetButton() {
    var open by remember { mutableStateOf(false) }
    PixelButton("Open the sheet", { open = true }, style = PixelButtonStyle.Secondary)
    if (open) ActionSheet("Rain Balance", teamActions()) { open = false }
}

@Composable
private fun Dialogs() = Column(Modifier.fillMaxWidth().background(MaterialTheme.pokiColors.scrim).padding(vertical = 4.dp), verticalArrangement = Arrangement.spacedBy((-16).dp)) {
    PixelDialogSurface(Modifier.fillMaxWidth()) { ConfirmDialogBody("Import this team?", "Import", {}, {}) }
    PixelDialogSurface(Modifier.fillMaxWidth()) { ConfirmDialogBody("Delete Sun Offense?", "Delete", {}, {}, delete = true) }
}

@Composable
private fun Messages() = Stack {
    ToEdges { PixelSnackbar("Deleted Sun Offense", actionLabel = "Undo") }
    Note("With action")
    ToEdges { PixelSnackbar("Won’t suggest Incineroar for this team", actionLabel = "Undo") }
    Note("Longest line at 360 dp")
    ToEdges { PixelSnackbar("Code copied") }
    Note("Without action")
}

@Composable
private fun PageStates() = Column(horizontalAlignment = Alignment.Start) {
    EmptyState(BittoPose.NoTeams, "No teams yet", "Build a team of six, or paste one from Showdown, and see its weak spots.") { PixelButton("New team", {}, icon = appIconVector(IconMeaning.Add)) }
    Note("Empty state"); PixelDivider()
    SkeletonRows(count = 3)
    Note("Skeleton rows"); PixelDivider()
    LoadProblemState(LoadProblem.Offline, {})
    Note("Offline"); PixelDivider()
    LoadProblemState(LoadProblem.Unreadable, {})
    Note("Error")
}

@Composable
private fun ChangeRows() = Column {
    var a by remember { mutableStateOf(true) }
    var b by remember { mutableStateOf(false) }
    ChangeRow("Slot 6", "Primarina", "Swampert", "+2.7", true, reason = "Beats their Kingambit: 2HKO with High Horsepower, its Sucker Punch needs 3 hits", checked = a, onChecked = { a = it }, onReason = {})
    PixelDivider()
    ChangeRow("Slot 4", "Basculegion-M", "Raichu", "−0.4", false, reason = "Beats their Pelipper: OHKO with Volt Tackle. Loses to their Sneasler", checked = b, onChecked = { b = it }, onReason = {})
    PixelDivider()
    ChangeRow("Incineroar · Item", "Life Orb", "Sitrus Berry", "+1.1", true)
    PixelDivider()
    ChangeRow("Garchomp · HP, Atk, Spe", "SP 2 · 32 · 32", "SP 32 · 32 · 2", "+0.8", true)
}
