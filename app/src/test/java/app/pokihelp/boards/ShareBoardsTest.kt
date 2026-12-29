package app.pokihelp.boards

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.unit.dp
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.designsystem.components.HelpInTopBar
import app.pokihelp.core.designsystem.components.MoreAction
import app.pokihelp.core.domain.brain.BestSixOptions
import app.pokihelp.feature.export.SheetBar
import app.pokihelp.feature.export.SheetFonts
import app.pokihelp.feature.export.SheetPage
import app.pokihelp.feature.export.SheetView
import app.pokihelp.feature.export.TEAM_SHEET_HELP
import app.pokihelp.feature.export.TeamSheetContent
import app.pokihelp.feature.export.renderSheetBitmap
import app.pokihelp.feature.export.sheetContent
import app.pokihelp.feature.export.sheetMembers
import app.pokihelp.feature.export.sheetPages
import app.pokihelp.feature.meta.buildMetaState
import app.pokihelp.feature.meta.metaWeekOf
import app.pokihelp.feature.meta.renderMetaWeekCard
import app.pokihelp.feature.meta.renderTierCard
import app.pokihelp.feature.meta.tierCardInput
import app.pokihelp.feature.meta.tierCardSource
import app.pokihelp.feature.meta.tierCardSubLine
import app.pokihelp.feature.meta.tiersByRank
import app.pokihelp.feature.teams.ImportResult
import app.pokihelp.feature.teams.IncomingSheet
import app.pokihelp.feature.teams.IncomingState
import app.pokihelp.feature.teams.NOT_A_TEAM
import app.pokihelp.feature.teams.NOT_A_TEAM_TITLE
import app.pokihelp.feature.teams.NO_CONNECTION
import app.pokihelp.feature.teams.NO_CONNECTION_TITLE
import app.pokihelp.feature.teams.TeamsContent
import app.pokihelp.feature.teams.brainui.aroundCardContent
import app.pokihelp.feature.teams.brainui.aroundThreats
import app.pokihelp.feature.teams.brainui.renderAroundCard
import app.pokihelp.feature.teams.parseShowdownTeam
import app.pokihelp.feature.teams.page.TeamPageMenu
import app.pokihelp.feature.teams.share.CardShareSheet
import app.pokihelp.feature.teams.share.QR_TOO_BIG
import app.pokihelp.feature.teams.share.QrSheet
import app.pokihelp.feature.teams.share.cardGrade
import app.pokihelp.feature.teams.share.cardSubLine
import app.pokihelp.feature.teams.share.renderTeamCard
import app.pokihelp.feature.teams.shareActions
import app.pokihelp.ui.BarTab
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.robolectric.RuntimeEnvironment

/** V6 to V10a: the share menu, the pictures, the QR code, the import sheet and the team sheet. */
class ShareBoardsTest(look: String) : BoardTest(look) {
    private val f = TeamFixtures
    private val app get() = RuntimeEnvironment.getApplication()
    private val sub = cardSubLine(BattleFormat.DOUBLES, f.data.regulation, null)

    /** A shared picture fills its board. */
    private fun picture(bitmap: Bitmap) = board { Image(bitmap.asImageBitmap(), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds) }
    private suspend fun teamCard(dark: Boolean) = renderTeamCard(app, f.team, f.data, dark, sub, cardGrade(f.brain.score(f.rain)))

    @Test @Board("V6-share-sheet") fun shareMenu() {
        show { TeamPageBoard(menu = TeamPageMenu(shareActions = shareActions({}, {}, {}, {}, {}))) }
        compose.onNode(hasContentDescription("Team menu") and hasClickAction()).performClick()
        compose.waitForIdle()
        compose.onNode(hasText("Share") and hasClickAction()).performClick()
        compose.onNode(hasText("Show QR code")).assertIsDisplayed()
        save()
    }

    @Test @Board("V7-share-picture-team") fun teamPicture() = picture(runBlocking { teamCard(dark) })

    @Test @Board("V7a-share-picture-preview") fun preview() {
        val bitmap = runBlocking { teamCard(dark) }
        show { TeamPageBoard(bars = false); CardShareSheet("Team picture", 1, { bitmap }, "", "", "x.png", null) {} }
        compose.waitUntil(10_000) { compose.onAllNodes(hasContentDescription("Team picture", substring = true)).fetchSemanticsNodes().isNotEmpty() }
        save()
    }

    private val meta by lazy { buildMetaState(f.data, f.usage, null, true) }
    @Test @Board("V7b-share-picture-tiers") fun tiers() = picture(runBlocking { renderTierCard(app, tierCardInput(tiersByRank(meta.rows), tierCardSubLine(meta), tierCardSource(meta), dark)) })
    @Test @Board("V7c-share-picture-meta") fun week() = picture(runBlocking { renderMetaWeekCard(app, metaWeekOf(meta)!!, dark) })

    @Test @Board("V7d-share-picture-build-around") fun around() {
        val card = aroundCardContent(archaludon, f.data, "Archaludon", aroundThreats(f.brain, archaludon.slots[0]), sub)!!
        picture(runBlocking { renderAroundCard(app, card, dark) })
    }

    @Test @Board("V8-qr-sheet") fun qr() = board { TeamPageBoard(bars = false); QrSheet(f.team, f.data, {}) {} }

    /** A code only outgrows a QR code with far more text in it than a real team has. */
    private fun long() = java.util.Random(1).let { r -> buildString { repeat(6_000) { append((33 + r.nextInt(90)).toChar()) } } }
    private fun hugeQr() = board {
        TeamPageBoard(bars = false)
        QrSheet(f.team.copy(name = "Rain Balance ${long()}"), f.data, {}) {}
    }
    @Test @Board("V8a-qr-too-big") fun tooBig() { hugeQr(); assertTooBig() }
    @Test @Board("V8a-qr-too-big", extra = "320", width = 320, font = 1.3f) fun narrowTooBig() { hugeQr(); assertTooBig() }
    private fun assertTooBig() = listOf(QR_TOO_BIG, "Copy team code").forEach { compose.onNode(hasText(it)).assertIsDisplayed() }

    @Composable private fun Import(state: IncomingState) = TabPage(BarTab.Teams, bars = false, more = MoreAction("More") {}) {
        Box(Modifier.fillMaxSize()) {
            TeamsContent(f.list, 0, {}, {}, {}, {}, {}, {}, onBackup = {}, onRestore = {}, onOpenCollection = {}, onOpenBestSix = {}, battleActions = { emptyList() })
            IncomingSheet(state, "Import this team?", "Import", {}, {}, {}, {}, {})
        }
    }

    private fun imported(): ImportResult = parseShowdownTeam(
        """
        === [gen9] Rain Balance ===

        Pelipper @ Damp Rock
        Ability: Drizzle
        - Hurricane

        Archaludon @ Leftovers
        Ability: Stamina
        - Electro Shot

        Rillaboom @ Miracle Seed
        Ability: Grassy Surge
        EVs: 252 HP / 252 Atk / 4 SpD
        Adamant Nature
        - Grassy Glide

        Garchomp @ Life Orb
        Ability: Rough Skin
        Level: 100
        Tera Type: Ghost
        - Earthquake

        Basculegion @ Choice Scarf
        Ability: Swift Swim
        - Wave Crash

        Incineroar @ Sitrus Berry
        Ability: Intimidate
        - Fake Out
        """.trimIndent(), f.data,
    )

    @Test @Board("V9-import-sheet") fun import() {
        val r = imported()
        board { Import(IncomingState.Preview(r, r.slots.mapNotNull { f.data.speciesById[it.speciesId] })) }
    }
    @Test @Board("V9a-import-loading") fun reading() {
        show { Import(IncomingState.Loading) }
        compose.mainClock.advanceTimeBy(1_500)
        save()
    }
    @Test @Board("V9b-import-not-a-team") fun notATeam() = board { Import(IncomingState.Problem(NOT_A_TEAM_TITLE, NOT_A_TEAM)) }
    @Test @Board("V9c-import-no-connection") fun offline() = board { Import(IncomingState.Problem(NO_CONNECTION_TITLE, NO_CONNECTION, "https://pokepast.es/0123456789abcdef")) }

    private companion object {
        /** The app's own search, once for light and dark. */
        val archaludon by lazy { TeamFixtures.brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "archaludon", budgetMs = 20_000)) }
    }

    private val fonts = SheetFonts()
    private val pages: List<SheetPage> by lazy {
        sheetPages(sheetContent(f.team, f.data, true, BestUsage(f.usage.doubles, "Smogon"), f.brain, full = true, cheat = true, player = "", date = "24 Dec 2026"), fonts.measure)
    }

    @Composable private fun Sheet(pictures: List<Bitmap>, rail: Boolean = false) = DexSubPage("Team sheet", rail, tab = BarTab.Teams) {
        HelpInTopBar(TEAM_SHEET_HELP)
        Column {
            Box(Modifier.weight(1f)) {
                TeamSheetContent(SheetView("Rain Balance", sheetMembers(f.team, f.data, false).joinToString { it.name }, true, true, "", pictures), {}, {}, {}, 0.dp)
            }
            SheetBar(true, {}, {})
        }
    }

    @Test @Board("V10-team-sheet") fun sheet() { val p = pages.map { renderSheetBitmap(it, fonts) }; board { Sheet(p) } }
    @Test @Board("V10-team-sheet", extra = "320", width = 320, font = 1.3f) fun narrowSheet() { val p = pages.map { renderSheetBitmap(it, fonts) }; board { Sheet(p) } }
    @Test @Board("V10a-team-sheet-pages") fun page1() = picture(renderSheetBitmap(pages[0], fonts))
    @Test @Board("V10a-team-sheet-pages", extra = "page2") fun page2() = picture(renderSheetBitmap(pages[1], fonts))
    @Test @Board("V10a-team-sheet-pages", extra = "page3") fun page3() = picture(renderSheetBitmap(pages[2], fonts))
}
