package app.pokihelp.feature.tracker

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.feature.calc.previewCalcData

/** What a preview shows: the session, the state read from it, and the live numbers worked out for [live]'s own session. */
private class BattleFixture(val st: TrackerState, val live: LiveState)

private fun battleFixture(data: GameData, singles: Boolean, stale: Boolean, ko: Boolean): BattleFixture {
    val mine = listOf(TeamSlot(speciesId = "garchomp", item = "lifeorb", moves = listOf("earthquake")), TeamSlot(speciesId = "incineroar", item = "sitrusberry", moves = listOf("earthquake", "lowkick")))
    val s = if (singles) TrackerSession(
        "preview", 0, BattleFormat.SINGLES, slots = mine, oppPreview = listOf("garchomp"), stage = TrackerStage.BATTLE,
        games = listOf(GameLog(myBrought = listOf(0), myLeads = listOf(0), oppLeads = listOf(0))),
    ).log(LoggedEvent.Hp(Ref(false, 0), 45))
    else TrackerSession(
        "preview", 0, BattleFormat.DOUBLES, slots = mine, oppPreview = listOf("garchomp", "incineroar"), stage = TrackerStage.BATTLE,
        games = listOf(GameLog(myBrought = listOf(0, 1), myLeads = listOf(0, 1), oppLeads = listOf(0, 1))),
    ).log(LoggedEvent.Hp(Ref(false, 0), 45)).log(LoggedEvent.SetStatus(Ref(false, 0), Status.SLEEP)).log(LoggedEvent.Stage(Ref(true, 1), SPE, -1))
    val engine = BattleEngines.create(data, null)
    val read = readSession(s, data)
    val opp = s.oppPreview.withIndex().associate { (j, id) ->
        val b = engine.inference.prior(id!!)
        val speed = engine.inference.speed(b, TheirSpeedState(), read.fieldState(true))
        j to OppRead(b, false, speed, speed)
    }
    var live = liveView(s, read, opp).let { it.copy(matchups = engine.matchups(it.view)) }
    if (ko) live = live.copy(matchups = live.matchups?.map { m ->
        m.copy(myBest = m.myBest?.copy(koChance = 0.92, fewestHits = 1, mostHits = 1), theirBest = m.theirBest?.copy(koChance = 0.6, fewestHits = 2, mostHits = 2))
    })
    // Stale: the screen has moved on one log past what the numbers were worked out for.
    val shown = if (stale) s.log(LoggedEvent.Hp(Ref(false, 0), 30)) else s
    return BattleFixture(TrackerState(shown, if (stale) readSession(shown, data) else read, opp, engine), live)
}

@Composable
private fun Frame(dark: Boolean, narrow: Boolean, content: @Composable (width: androidx.compose.ui.unit.Dp) -> Unit) = PokiHelpTheme(darkTheme = dark) {
    CompositionLocalProvider(LocalNarrowWindow provides narrow) {
        Surface { BoxWithConstraints(Modifier.padding(screenPadding())) { content(maxWidth) } }
    }
}

/** The battle's tiles (or list) and live calcs with a status, a stage and a hurt Pokémon, from the real replay and engine. */
@Composable
private fun BattlePreview(dark: Boolean, narrow: Boolean, singles: Boolean = false, stale: Boolean = false, ko: Boolean = false) {
    val data = previewCalcData
    val f = battleFixture(data, singles, stale, ko)
    Frame(dark, narrow) { width ->
        val asList = battleAsList(width, LocalDensity.current.fontScale)
        Column(verticalArrangement = Arrangement.spacedBy(BLOCK_GAP)) {
            MonGrid(data, f.st, width, asList) {}
            LiveCard(data, f.st, f.live, null, width, asList)
        }
    }
}

@Composable
private fun ResumePreview(dark: Boolean, narrow: Boolean, battle: Boolean) {
    val data = previewCalcData
    val s = TrackerSession(
        "preview", 0, BattleFormat.DOUBLES, teamName = "Rain Balance", oppPreview = listOf("garchomp", "incineroar", null, null, null, null), bestOf3 = true,
        stage = if (battle) TrackerStage.BATTLE else TrackerStage.PREVIEW, games = listOf(GameLog(), GameLog(turns = List(3) { emptyList() })),
    )
    Frame(dark, narrow) { ResumeCard(data, s, {}, {}) }
}

@Composable
private fun IdeasPreview(dark: Boolean, narrow: Boolean) {
    val data = previewCalcData
    val f = battleFixture(data, singles = false, stale = false, ko = false)
    Frame(dark, narrow) { IdeasCard(data, f.st, open = true, ideas = IdeasState.Failed, onOpen = {}, infoOpen = true) }
}

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun Battle320() = BattlePreview(dark = false, narrow = true)
@Preview(widthDp = 360) @Composable private fun Battle360() = BattlePreview(dark = true, narrow = false)
@Preview(widthDp = 411) @Composable private fun Battle411() = BattlePreview(dark = false, narrow = false)

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun ResumeBattle320() = ResumePreview(false, true, battle = true)
@Preview(widthDp = 360) @Composable private fun ResumeBattle360Dark() = ResumePreview(true, false, battle = true)
@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun ResumePreview320() = ResumePreview(false, true, battle = false)
@Preview(widthDp = 360) @Composable private fun ResumePreview360Dark() = ResumePreview(true, false, battle = false)

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun IdeasInfo320() = IdeasPreview(false, true)
@Preview(widthDp = 360) @Composable private fun IdeasInfo360Dark() = IdeasPreview(true, false)

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun Stale320() = BattlePreview(false, true, stale = true)
@Preview(widthDp = 360) @Composable private fun Stale360Dark() = BattlePreview(true, false, stale = true)

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun FoeKo320() = BattlePreview(false, true, ko = true)
@Preview(widthDp = 360) @Composable private fun FoeKo360Dark() = BattlePreview(true, false, ko = true)

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun Singles320() = BattlePreview(false, true, singles = true)
@Preview(widthDp = 360) @Composable private fun Singles360Dark() = BattlePreview(true, false, singles = true)
