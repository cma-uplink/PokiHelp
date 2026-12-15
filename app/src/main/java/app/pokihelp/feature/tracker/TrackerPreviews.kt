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
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.BattleEngines
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.feature.calc.previewCalcData

/** The battle's tiles (or list) and live calcs with a status, a stage and a hurt Pokémon, from the real replay and engine. */
@Composable
private fun BattlePreview(dark: Boolean, narrow: Boolean) {
    val data = previewCalcData
    val mine = listOf(TeamSlot(speciesId = "garchomp", item = "lifeorb", moves = listOf("earthquake")), TeamSlot(speciesId = "incineroar", item = "sitrusberry", moves = listOf("earthquake", "lowkick")))
    val s = TrackerSession(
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
    val st = TrackerState(s, read, opp, engine)
    val live = liveView(s, read, opp).let { it.copy(matchups = engine.matchups(it.view)) }
    PokiHelpTheme(darkTheme = dark) {
        CompositionLocalProvider(LocalNarrowWindow provides narrow) {
            Surface {
                BoxWithConstraints(Modifier.padding(screenPadding())) {
                    val width = maxWidth
                    val asList = battleAsList(width, LocalDensity.current.fontScale)
                    Column(verticalArrangement = Arrangement.spacedBy(BLOCK_GAP)) {
                        MonGrid(data, st, width, asList) {}
                        LiveCard(data, st, live, null, width, asList)
                    }
                }
            }
        }
    }
}

@Preview(widthDp = 320, fontScale = 1.3f) @Composable private fun Battle320() = BattlePreview(dark = false, narrow = true)
@Preview(widthDp = 360) @Composable private fun Battle360() = BattlePreview(dark = true, narrow = false)
@Preview(widthDp = 411) @Composable private fun Battle411() = BattlePreview(dark = false, narrow = false)
