package app.pokihelp.boards

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.art.Glyphs
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.*
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.ui.BarTab
import app.pokihelp.ui.SubTopBar
import org.junit.Test
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick

/** Batch 12: the states and overlays every screen shares, drawn with the shared parts. The keyboard is the phone's own, so its place stays empty. */
class StateBoardsTest(look: String) : BoardTest(look) {
    private class Mon(val rank: Int, val id: String, val name: String, val types: List<String>, val item: String, val use: String, val change: String?, val move: Int = 0)
    private val mons = listOf(
        Mon(1, "sneasler", "Sneasler", listOf("Fighting", "Poison"), "White Herb 43%", "41.4%", "+5.8"),
        Mon(2, "rillaboom", "Rillaboom", listOf("Grass"), "Miracle Seed 64%", "34.9%", "−0.6"),
        Mon(3, "kingambit", "Kingambit", listOf("Dark", "Steel"), "Chople Berry 43%", "33.5%", "+6.8", 1),
        Mon(4, "incineroar", "Incineroar", listOf("Fire", "Dark"), "Sitrus Berry 61%", "31.3%", "−0.5", -1),
        Mon(5, "basculegion", "Basculegion-M", listOf("Water", "Ghost"), "Life Orb 28%", "22.1%", "+2.7", 3),
        Mon(6, "charizard-megay", "Mega Charizard Y", listOf("Fire", "Flying"), "Charizardite Y 100%", "21.3%", null, -1),
        Mon(7, "garchomp", "Garchomp", listOf("Dragon", "Ground"), "Choice Scarf 49%", "17.3%", "−2.3"),
        Mon(8, "whimsicott", "Whimsicott", listOf("Grass", "Fairy"), "Focus Sash 73%", "16.7%", "+5.1", 9),
    )

    @Composable private fun Usage(m: Mon) = RankedPokemonRow(
        m.rank, m.name, m.types, m.id, m.name, {}, caption = m.item, rankMove = if (m.move == 0) null else ({ RankMove(m.move) }),
    ) { Text(m.use, style = MaterialTheme.pokiType.numberDense); if (m.change != null) ChangeNumber(m.change, m.change.startsWith("+")) }

    @Composable private fun UsageList(from: Int = 0, to: Int, modifier: Modifier = Modifier) = Column(modifier) {
        mons.subList(from, to).forEachIndexed { i, m -> if (i > 0) PixelDivider(); Usage(m) }
    }
    /** [search]: false where the top bar has it. */
    @Composable private fun ListRow(modifier: Modifier, search: Boolean = true) = Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        SegmentedControl(listOf("List", "Tiers"), 0, {}, Modifier.weight(1f))
        if (search) PixelIconButton(PixelIcons.search, "Search", {}, boxed = false)
        PixelIconButton(HelpGlyph.question, "Help", {}, boxed = false)
    }
    @Composable private fun Source(modifier: Modifier) = DataSourceLine("Battle data · updated 26 Dec 2026", null, null, modifier, url = app.pokihelp.core.data.meta.BATTLE_DATA_SITE)
    private val tabs = listOf("Usage", "Movers", "Teams", "Watchlist")
    @Composable private fun Meta(refresh: Boolean = false, menu: Boolean = false, list: Boolean = true) = TabPage(BarTab.Meta, bars = false) {
        Column {
            PixelTabRow(tabs, 0, {})
            if (refresh) RefreshSpot()
            Column(Modifier.padding(horizontal = 16.dp)) {
                if (list) ListRow(Modifier.padding(top = 4.dp))
                mons.take(6).forEachIndexed { i, m ->
                    if (i > 0) PixelDivider()
                    Box(Modifier.padding(top = if (menu && i == 0) 4.dp else 0.dp)) { Usage(m); if (menu && i == 0) LongPressMenu(actions, {}) }
                }
            }
        }
    }
    private val actions = listOf(
        SheetAction("Open", IconMeaning.Dex) {}, SheetAction("Add to team", IconMeaning.Add) {}, SheetAction("Compare", PixelIcons.compare) {},
        SheetAction("Open in Calc", IconMeaning.Calc) {}, SheetAction("Don't suggest", Glyphs.ban.icon) {}.apart(),
    )
    /** Without the loops of the skeletons, the dots and the mascot. */
    private fun still(content: @Composable () -> Unit) = board { CompositionLocalProvider(LocalInspectionMode provides true, content = content) }
    private val side = Modifier.padding(horizontal = 16.dp)

    @Test @Board("Z1a-loading-list") fun list() = still { SkeletonRows(side.padding(top = 4.dp), count = 5) }
    @Test @Board("Z1b-loading-card") fun card() = still { Box(side.padding(top = 4.dp)) { SkeletonTeamCard() } }
    @Test @Board("Z1c-loading-pop-up") fun popUp() = still { SubTopBar("Speed", null) {}; PickerDialog("Garchomp", {}) { SkeletonPopUpBody({}, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp)) } }
    @Test @Board("Z2-offline") fun offline() = board { Column(side.padding(top = 4.dp)) { OfflineLine("26 Dec 2026"); UsageList(to = 3) } }
    @Composable private fun Problem(title: String, p: LoadProblem) = Column(Modifier.fillMaxSize()) {
        SubTopBar(title, null) {}
        Box(Modifier.weight(1f), contentAlignment = Alignment.Center) { LoadProblemState(p, {}) }
        BottomBar(BarTab.Home)
    }
    @Test @Board("Z3-could-not-read") fun unreadable() = still { Problem("Usage", LoadProblem.Unreadable) }
    @Test @Board("Z4-not-found") fun notFound() = still { Problem("Wardeko", LoadProblem.NotFound) }
    @Composable private fun Message(text: String, action: String?) = Column(Modifier.fillMaxSize()) {
        Box(Modifier.weight(1f)) { UsageList(to = 2, modifier = side.padding(top = 4.dp)); PixelSnackbar(text, Modifier.align(Alignment.BottomCenter), actionLabel = action) }
        BottomBar(BarTab.Home)
    }
    @Test @Board("Z5a-message") fun message() = board { Message("Copied", null) }
    @Test @Board("Z5b-message-action") fun messageUndo() = board { Message("Deleted Sun Offense", "Undo") }
    @Test @Board("Z5c-message-keyboard") fun messageKeyboard() = board {
        Column {
            SubTopBar("Notes", null) {}
            // The page title names the field, so the board has no label line: its 18dp go.
            Column(Modifier.offset(y = (-18).dp)) { PixelTextField("Lead Pelipper into sun", {}, "", modifier = side.padding(top = 4.dp, bottom = 16.dp), singleLine = false)
                PixelSnackbar("Pasted", actionLabel = "Undo") }
        }
    }
    @Test @Board("Z6-help-sheet") fun help() = board {
        Meta()
        HelpSheet(
            HelpTopic(
                "How to read usage", emptyList(),
                marks = listOf(
                    HelpMark("Share of teams that have it") { Text("41.4%") }, HelpMark("Points more than last month") { ChangeNumber("+5.8", true, style = MaterialTheme.pokiType.cardTitle) },
                    HelpMark("One place up in the list") { RankMove(1) }, HelpMark("Share of its sets with the item") { Text("43%") },
                ),
                exampleRow = { Usage(mons[2]) },
            ),
        ) {}
    }
    @Composable private fun Teams() = TabPage(BarTab.Teams, bars = false) { Column(side) { repeat(3) { SkeletonTeamCard() } } }
    @Test @Board("Z7a-dialog-confirm") fun confirm() = still { Teams(); ConfirmDialog("Replace this team?", "Replace", {}, {}, "Rain Balance has a new version.") }
    @Test @Board("Z7b-dialog-delete") fun delete() = still { Teams(); ConfirmDialog("Delete all teams?", "Delete", {}, {}, "This cannot be undone.", delete = true) }
    @Test @Board("Z8-long-press-menu") fun menu() = board { Meta(menu = true, list = false) }
    @Test @Board("Z9-pull-to-refresh") fun refresh() = still { Meta(refresh = true) }
    @Test @Board("Z10a-field-error") fun fieldError() = board {
        Column(side.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PixelTextField("Rain Balance", {}, "Team name"); PixelTextField("", {}, "Team name", error = "Enter a name"); PixelTextField("0", {}, "Rank", error = "1 or more")
        }
    }
    @Test @Board("Z10b-field-number") fun fieldNumber() {
        show { Column(side.padding(top = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) { Text("HP", Modifier.weight(1f), style = MaterialTheme.pokiType.body); NumberBox(24, 32, {}, "HP", hint = "0 to 32") }
            Text("12 of 66 SP left", Modifier.padding(top = 8.dp), style = MaterialTheme.pokiType.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        } }
        compose.onNodeWithText("24").performClick(); save()
    }
    @Test @Board("Z11-disabled-reason") fun disabled() = board {
        Column(side.padding(top = 4.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
            PixelButton("Improve team", {}, Modifier.fillMaxWidth(), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Needs six Pokémon")
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                PixelButton("Try again", {}, Modifier.weight(1f), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Next check in 21 h.")
                PixelButton("Compare", {}, Modifier.weight(1f), PixelButtonStyle.Secondary, enabled = false, disabledReason = "Choose two Pokémon")
            }
        }
    }
    @Test @Board("Z12-landscape-phone") fun landscape() = board {
        WithRail(BarTab.Meta) {
            Column {
                OneLineTopBar("Meta", tabs, 0, {}, titleEnd = { SelectPill("Doubles · M-D", {}, "", "") }) {
                    PixelIconButton(PixelIcons.search, "Search", {}, boxed = false); PixelIconButton(HelpGlyph.question, "Help", {}, boxed = false)
                }
                Column(Modifier.padding(start = 16.dp, end = 24.dp, top = 4.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Source(Modifier.weight(1f)); SegmentedControl(listOf("List", "Tiers"), 0, {}, Modifier.width(200.dp)) }
                    UsageList(to = 5)
                }
            }
        }
    }
    @Test @Board("Z13-nothing-selected-tablet") fun nothing() = still {
        WithRail(BarTab.Meta) {
            Row {
                Column(Modifier.width(480.dp)) { TabPage(BarTab.Meta, bars = false) { Column { PixelTabRow(tabs, 0, {}); ListRow(side.padding(top = 4.dp), search = false); Source(side); UsageList(to = 8, modifier = side) } } }
                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                NothingSelected("Pick a Pokémon. Its page opens here.")
            }
        }
    }
    @Test @Board("Z14-type-tip") fun typeTip() = board { Box { UsageList(5, 8, side.padding(top = 4.dp)); TipFace("Ground", Modifier.offset(x = 168.dp, y = 30.dp)) } }
}
