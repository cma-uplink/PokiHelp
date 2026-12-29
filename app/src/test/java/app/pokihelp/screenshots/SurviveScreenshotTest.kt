package app.pokihelp.screenshots

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.PickerDialogPreview
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.screenPadding
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.GoalState
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.SpreadGoal
import app.pokihelp.core.domain.brain.makeSpread
import app.pokihelp.core.domain.brain.spreadGoals
import app.pokihelp.core.domain.brain.tradeGoals
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import app.pokihelp.core.domain.pro.prep.RoleChoice
import app.pokihelp.core.domain.pro.prep.optimizeTeam
import app.pokihelp.feature.calc.BothHitsAnswer
import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.HitBackCard
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.TradeOrder
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.liveThenKo
import app.pokihelp.feature.calc.secondFoe
import app.pokihelp.feature.calc.twoHitSurvive
import app.pokihelp.feature.teams.page.MAKE_SPREAD
import app.pokihelp.feature.teams.page.MakeSpreadBody
import app.pokihelp.feature.teams.page.OptimizePreviewBody
import app.pokihelp.feature.teams.page.SpreadAsk
import app.pokihelp.feature.teams.page.SpreadChoices
import app.pokihelp.feature.teams.page.SpreadStart
import app.pokihelp.feature.teams.page.spreadFoes
import app.pokihelp.feature.teams.page.teamScoreLine
import org.junit.Test

/**
 * S1–S5 (owner 2026-12-27, "survive one more hit" and "Optimize vs meta picks the moves"): the Reverse calc's Hit back and 2 foes
 * answers, Make spread's two new goal rows and the team Optimize preview with chosen moves and the team score, on the real engine.
 */
class SurviveScreenshotTest(look: Look) : ScreenshotTest(look) {
    @Composable
    private fun Body(content: @Composable () -> Unit) =
        Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = screenPadding(), vertical = Spacing.md), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) { content() }

    @Test fun reverseHitBack() = snap("survive_hit_back") {
        val f = SurviveFixtures.trade
        Body {
            HitBackCard(f.second, object : CalcActions {})
        }
    }

    @Test fun reverseTwoFoes() = snap("survive_two_foes") {
        val f = SurviveFixtures.two
        Body {
            BothHitsAnswer(f.result, null, buildState(f.inputs, OptimizeFixtures.data), object : CalcActions {})
        }
    }

    @Test fun teamMoves() = snap("survive_team_moves") {
        val f = SurviveFixtures.team
        Body {
            OptimizePreviewBody(f.first, OptimizeFixtures.data, emptySet(), { _, _ -> }, 0, {}, tableRows = 3)
            Text(f.second, style = MaterialTheme.pokiType.body)
        }
    }

    @Test fun makeSpreadTrade() = snap("survive_makespread") {
        PickerDialogPreview(MAKE_SPREAD, look.dark) {
            val s = SurviveFixtures.spread
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                MakeSpreadBody(MetaBrainFixture.brain, OptimizeFixtures.ownerTeam, 5, SpreadChoices(s.options, emptyList()), s.chosen, {}, s.made, {})
            }
        }
    }

    /** The question of the "Hit back" row, open in place. */
    @Test fun makeSpreadTradeList() = snap("survive_makespread_list") {
        PickerDialogPreview("Hit back", look.dark) {
            val s = SurviveFixtures.spread
            val b = MetaBrainFixture.brain
            Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState()).padding(16.dp)) {
                MakeSpreadBody(b, OptimizeFixtures.ownerTeam, 5, SpreadChoices(s.options, spreadFoes(b, s.options, 20)), emptyList(), {}, null, {}, SpreadStart(ask = SpreadAsk.HIT_BACK))
            }
        }
    }
}

/** The worked examples, computed once for every look. */
internal object SurviveFixtures {
    private val data = OptimizeFixtures.data
    private val doubles = Field(doubles = true)

    private fun best(foe: Side, me: Side, field: Field = doubles): Side {
        val usage = OptimizeFixtures.usage.pokemon.firstOrNull { it.id == foe.speciesId } ?: return foe
        val ids = usage.moves.map { it.id }.filter { id -> data.movesById[id]?.let { app.pokihelp.core.domain.damage.calcSupports(it) } == true }.take(6)
        return ids.map { foe.copy(moveId = it) }.maxBy { runCatching { damageOf(data, CalcInputs(it, me, field)).max }.getOrDefault(0) }
    }

    /** The first top-20 foe that a common bulky attacker must live and can then OHKO with a cheaper spread (a plan to show). */
    val trade by lazy {
        val mine = listOf("incineroar", "garchomp", "gholdengo", "kingambit", "rillaboom", "sneasler")
        val foes = OptimizeFixtures.top(20).map { OptimizeFixtures.usual(it.mon.id) }
        mine.asSequence().flatMap { id -> foes.asSequence().map { id to it } }.mapNotNull { (id, foe0) ->
            if (foe0.speciesId.startsWith(id)) return@mapNotNull null
            val me0 = OptimizeFixtures.usual(id)
            val foe = best(foe0, me0)
            val me = best(me0, foe)
            val inputs = CalcInputs(foe, me, doubles)
            liveThenKo(data, inputs)?.takeIf { it.plan != null && !it.alreadyMet && it.order.order == TradeOrder.FOE_FIRST }?.let { inputs to it }
        }.first()
    }

    class Two(val inputs: CalcInputs, val second: app.pokihelp.feature.calc.SecondFoe, val result: app.pokihelp.feature.calc.TwoHitResult)

    /** Incineroar living Garchomp's Earthquake and Mega Charizard Y's Heat Wave in sun (the S2 worked check). */
    val two by lazy {
        val sun = Field(doubles = true, weather = Weather.SUN, spreadHitsMultiple = true)
        val me = OptimizeFixtures.usual("incineroar")
        val chomp = OptimizeFixtures.usual("garchomp").copy(moveId = "earthquake")
        val zard = OptimizeFixtures.zard.copy(moveId = "heatwave")
        Two(CalcInputs(chomp, me, sun), secondFoe(data, zard), twoHitSurvive(data, me, chomp, zard, sun))
    }

    /** The owner's Trick Room team: Mega Meganium Balanced and Clawitzer Hyper offense, moves chosen, with the team score line. */
    val team by lazy {
        val brain = BrainFixtures.usageBrain()
        val t = OptimizeFixtures.ownerTeam
        val r = optimizeTeam(
            data, t, mapOf(0 to RoleChoice.BALANCED, 1 to RoleChoice.OFFENSE), OptimizeFixtures.top(20),
            chooseMoves = setOf(0, 1), usageOf = { brain.builds.usageOf(it) }, teamScore = { brain.score(it).total },
        )
        val chosen = r.members.filter { it.changed }.map { it.slot }.toSet()
        r to teamScoreLine(brain.score(t).total, brain.score(r.team(chosen)).total)
    }

    class Spread(val options: List<app.pokihelp.core.domain.brain.GoalOption>, val chosen: List<SpreadGoal>, val made: app.pokihelp.core.domain.brain.MadeSpread?)

    /** Make spread for the owner's Swampert: the survive and trade goals together, one Live it, then OHKO back goal chosen. */
    val spread by lazy {
        val b = MetaBrainFixture.brain
        val team = OptimizeFixtures.ownerTeam
        val i = 5
        val options = spreadGoals(b, team, i, 20) + tradeGoals(b, team, i, 20)
        val chosen = listOfNotNull(
            options.firstOrNull { it.goal is SpreadGoal.LiveThenKo && it.state == GoalState.REACH }?.goal
                ?: options.firstOrNull { it.goal is SpreadGoal.LiveThenKo }?.goal,
        )
        Spread(options, chosen, makeSpread(b, team, i, chosen))
    }
}
