package app.pokihelp.boards

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.hasAnyAncestor
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasContentDescription
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isDialog
import androidx.compose.ui.test.onLast
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.unit.dp
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.asBestPair
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.setsWithFallback
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.SlotUsageLookup
import app.pokihelp.core.domain.brain.UsageInputs
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.calc.CALC_FOOTNOTE_HELP
import app.pokihelp.feature.calc.CalcActions
import app.pokihelp.feature.calc.CalcContent
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.CalcPart
import app.pokihelp.feature.calc.CalcSide
import app.pokihelp.feature.calc.CalcTool
import app.pokihelp.feature.calc.ReverseGoal
import app.pokihelp.feature.calc.SavedCalc
import app.pokihelp.feature.calc.SavedCalcList
import app.pokihelp.feature.calc.SavedCalcRow
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.VsMetaView
import app.pokihelp.feature.calc.buildState
import app.pokihelp.feature.calc.calcTeamPicks
import app.pokihelp.feature.calc.chosenFoe
import app.pokihelp.feature.calc.compareView
import app.pokihelp.feature.calc.damageWays
import app.pokihelp.feature.calc.defaultInputs
import app.pokihelp.feature.calc.liveThenKo
import app.pokihelp.feature.calc.reverseCalc
import app.pokihelp.feature.calc.savedRows
import app.pokihelp.feature.calc.secondFoe
import app.pokihelp.feature.calc.swapSides
import app.pokihelp.feature.calc.toggleCompare
import app.pokihelp.feature.calc.twoHitSurvive
import app.pokihelp.feature.calc.vsMetaView
import app.pokihelp.ui.BarTab
import java.io.File
import kotlinx.coroutines.awaitCancellation
import org.junit.Test

/** C1 to C16 (design 0.51), drawn with the real calc and the bundled data. */
class CalcBoardsTest(look: String) : BoardTest(look) {
    private val data = RealData.data
    private val rain = defaultInputs(data).let { it.copy(field = it.field.copy(weather = Weather.RAIN)) }
    private val real = object : CalcActions {
        override suspend fun damageWays(inputs: CalcInputs) = damageWays(data, inputs)
    }

    private fun calc(
        inputs: CalcInputs = rain, tool: CalcTool = CalcTool.DAMAGE, side: CalcSide? = null, bars: Boolean = false, rail: Boolean = false, open: Set<CalcPart> = emptySet(),
        fieldOpen: Boolean = false, scrollTo: String? = null, actions: CalcActions = real, saved: List<SavedCalcRow> = emptyList(), history: List<SavedCalcRow> = emptyList(), hits: Int = 1,
    ) {
        show {
            val content = @Composable { CalcContent(buildState(inputs, data), actions, saved = saved, history = history, startHits = hits, initialTool = tool, initialSide = side, openAtStart = open, fieldOpen = fieldOpen) }
            // Most boards show the tab without its bars, with 8dp above what is not scrolled.
            if (bars) TabPage(BarTab.Calc, CALC_FOOTNOTE_HELP, rail = rail) { content() }
            else Box(Modifier.padding(top = if (scrollTo == null) 8.dp else 0.dp)) { content() }
        }
        // The board's own place: its first row right under the tabs (or under the pinned line).
        if (scrollTo != null) {
            val page = compose.onAllNodes(hasScrollAction() and !hasAnyAncestor(isDialog()))[0]
            val at = compose.onNodeWithText(scrollTo).fetchSemanticsNode().positionInRoot.y - page.fetchSemanticsNode().positionInRoot.y
            page.performSemanticsAction(SemanticsActions.ScrollBy) { it(0f, at - 80f) }
        }
    }

    @Test @Board("C1-damage") fun damage() { calc(bars = true); save() }
    @Test @Board("C1-damage-font-1.3") fun damageLargeText() { calc(bars = true); save() }
    @Test @Board("C1-damage-tablet") fun damageTablet() { calc(bars = true, rail = true); save() }
    /** Wider than one column and too narrow for two panes. */
    @Test @Board("C1-damage-tablet", extra = "one-pane", width = 980) fun damageOnePane() { calc(bars = true, rail = true); save() }
    @Test @Board("C1a-damage-defender", extra = "attacker") fun damageAttackerOpen() { calc(side = CalcSide.ATTACKER); save() }
    @Test @Board("C1a-damage-defender") fun damageDefender() { calc(side = CalcSide.DEFENDER); save() }
    @Test @Board("C1b-damage-pinned") fun damagePinned() { calc(open = setOf(CalcPart.OtherWays), scrollTo = "Ways to do more damage"); save() }
    @Test @Board("C1c-damage-immune") fun damageImmune() {
        calc(rain.copy(
            attacker = rain.attacker.copy(speciesId = "raichumegay", moveId = "thunderbolt", item = "raichunitey", ability = null, sp = Stats(2, 0, 0, 32, 0, 32), nature = Nature.TIMID),
            defender = rain.defender.copy(speciesId = "garchomp", ability = null, item = "lifeorb", sp = Stats(2, 32, 0, 0, 0, 32), nature = Nature.ADAMANT),
        )); save()
    }
    @Test @Board("C1d-damage-no-move") fun damageNoMove() { calc(rain.copy(attacker = rain.attacker.copy(moveId = null))); save() }
    @Test @Board("C1e-damage-rolls") fun damageRolls() { calc(open = setOf(CalcPart.Rolls)); save() }
    @Test @Board("C1f-damage-multi-hit") fun damageMultiHit() { calc(scaleShot.copy(defender = scaleShot.defender.copy(item = null))); save() }
    @Test @Board("C1f-damage-multi-hit", extra = "beat-up") fun damageBeatUp() {
        calc(rain.copy(attacker = rain.attacker.copy(speciesId = "whimsicott", ability = null, item = "focussash", moveId = "beatup", helpers = listOf("tyranitar", "kingambit"), sp = Stats(2, 32, 0, 0, 0, 32), nature = Nature.JOLLY))); save()
    }
    @Test @Board("C1f-damage-multi-hit", extra = "counter") fun damageCounter() {
        calc(rain.copy(attacker = rain.attacker.copy(speciesId = "machamp", ability = null, item = "leftovers", moveId = "counter", sp = Stats(32, 0, 32, 0, 2, 0), nature = Nature.IMPISH), defender = rain.defender.copy(moveId = "darkestlariat"))); save()
    }
    @Test @Board("C1f-damage-multi-hit", extra = "doubled") fun damageDoubled() { calc(rain.copy(attacker = rain.attacker.copy(moveId = "stompingtantrum", moveOn = true))); save() }
    @Test @Board("C1g-damage-other-ways") fun damageOtherWays() { calc(open = setOf(CalcPart.OtherWays), scrollTo = "Other ways"); save() }
    @Test @Board("C2-field") fun field() { calc(fieldOpen = true, scrollTo = "Weather and field"); save() }
    @Test @Board("T18c-options-screens") fun screens() {
        calc(fieldOpen = true, bars = true)
        compose.onNodeWithContentDescription("Screens", substring = true).performSemanticsAction(SemanticsActions.OnClick); save()
    }
    @Test @Board("C3-more-conditions") fun moreConditions() { calc(scaleShot.copy(defender = scaleShot.defender.copy(item = null)), side = CalcSide.ATTACKER, open = setOf(CalcPart.Conditions), scrollTo = "All SP"); save() }
    @Test @Board("C3a-more-conditions-special", height = 520) fun moreConditionsSpecial() {
        // Last Respects counts fainted allies and Stakeout has its switch: both of the board's rows at once.
        calc(rain.copy(attacker = rain.attacker.copy(speciesId = "kingambit", ability = "stakeout", moveId = "lastrespects", fainted = 2, abilityOn = true)), side = CalcSide.ATTACKER, open = setOf(CalcPart.Conditions), scrollTo = "All SP"); save()
    }

    // ---- The pop-ups: opened with a tap on their field, over the tab ----

    private val usageFile = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText())
    private val lookup = SlotUsageLookup(UsageInputs(usageFile, null, null), true, data)

    private fun picker(vararg fields: String) {
        fun member(id: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, null, item, nature, sp, moves.toList())
        val rainTeam = listOf(
            member("garchomp", "choicescarf", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "stompingtantrum", "dragonclaw", "rockslide"),
            member("pelipper", "damprock", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0), "hurricane", "tailwind"),
            member("archaludon", "leftovers", Nature.MODEST, Stats(32, 0, 0, 32, 2, 0), "electroshot"),
        )
        val sun = listOf(member("kingambit", "blackglasses", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave"))
        val teams = listOf(Team("1", "Rain Balance", rainTeam), Team("2", "Sun Offense", sun))
        val inputs = rain.copy(attacker = rain.attacker.copy(setMoves = listOf("earthquake", "stompingtantrum", "dragonclaw", "rockslide")))
        val state = buildState(inputs, data, usage = usageFile.asBestPair())
        val actions = object : CalcActions {
            override suspend fun moveDamages(inputs: CalcInputs): Map<String, Pair<Double, Double>> = app.pokihelp.feature.calc.moveDamages(data, inputs)
        }
        show {
            TabPage(BarTab.Calc, CALC_FOOTNOTE_HELP) {
                CalcContent(
                    state, actions, teamPicks = mapOf(CalcSide.ATTACKER to calcTeamPicks(data, teams, true, state.attackerRoster)),
                    slotUsage = { lookup(it.id) }, initialSide = CalcSide.ATTACKER,
                )
            }
        }
        // The field may be below the window's edge (C6's is short), so it is pressed through its own action.
        fields.forEach { compose.onAllNodes((hasContentDescription(it, substring = true) or hasText(it, substring = true)) and hasClickAction()).onLast().performSemanticsAction(SemanticsActions.OnClick) }
    }

    @Test @Board("C4-choose-pokemon") fun choosePokemon() { picker("Who attacks?"); save() }
    @Test @Board("C5-choose-move") fun chooseMove() { picker("100 BP"); save() }
    @Test @Board("C6-choose-ability") fun chooseAbility() { picker("Sand Veil"); save() }
    @Test @Board("C7-choose-item") fun chooseItem() { picker("Life Orb"); save() }
    @Test @Board("C8-choose-nature") fun chooseNature() { picker("Adamant"); save() }

    // ---- Max damage, open ----

    private fun maxDamage(answer: suspend ((Float) -> Unit) -> VsMetaView?) = calc(open = setOf(CalcPart.MaxDamage), scrollTo = "Max damage", actions = object : CalcActions {
        override suspend fun vsMeta(inputs: CalcInputs, n: Int, progress: (Float) -> Unit, keepMoves: Boolean) = answer(progress)
    })
    private val best by lazy { vsMetaView(data, rain, usageFile.asBestPair().run { doubles }, 20, keepMoves = true) }

    @Test @Board("C9-max-damage") fun maxDamage() { maxDamage { best }; save() }
    @Test @Board("C9a-max-damage-checking") fun maxDamageChecking() { maxDamage { it(0.4f); awaitCancellation() }; save() }
    @Test @Board("C9b-max-damage-best") fun maxDamageBest() { maxDamage { best!!.let { v -> v.copy(plans = v.plans.mapValues { (_, p) -> p.copy(same = true) }) } }; save() }
    @Test @Board("C9c-max-damage-failed") fun maxDamageFailed() { maxDamage { error("no answer") }; save() }

    // ---- Reverse and Saved ----

    /** Incineroar attacks Garchomp, which has Earthquake to hit back with. */
    private val turned = swapSides(rain.copy(defender = rain.defender.copy(moveId = "darkestlariat")), data).let { it.copy(defender = it.defender.copy(moveId = "earthquake", sp = Stats(0, 32, 0, 0, 0, 0))) }
    private val reverse = object : CalcActions {
        private val usage = usageFile.asBestPair().doubles.let(::setsWithFallback)
        override suspend fun reverse(inputs: CalcInputs, goal: ReverseGoal, hits: Int) = reverseCalc(data, inputs, goal, hits)
        override suspend fun liveThenKo(inputs: CalcInputs, myTailwind: Boolean) = liveThenKo(data, inputs, myTailwind)
        override suspend fun secondFoes(inputs: CalcInputs) = listOfNotNull(chosenFoe(data, inputs, usage, data.speciesById.getValue("basculegion"), "wavecrash")).map { secondFoe(data, it) }
        override suspend fun twoHits(inputs: CalcInputs, second: Side, intimidate: Boolean) = twoHitSurvive(data, inputs.defender, inputs.attacker, second, inputs.field, intimidate)
    }

    @Test @Board("C10-reverse") fun reverse() { calc(turned, CalcTool.REVERSE, bars = true, hits = 3, actions = reverse); save() }
    @Test @Board("C10-reverse", extra = "more") fun reverseMore() { calc(turned, CalcTool.REVERSE, actions = reverse, open = setOf(CalcPart.HitBack, CalcPart.BothHits), scrollTo = "Other ways to get there"); save() }
    @Test @Board("C10a-reverse-not-possible") fun reverseNotPossible() {
        calc(turned.copy(
            attacker = turned.attacker.copy(speciesId = "froslassmega", ability = "snowwarning", item = "froslassite", moveId = "icebeam", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32)),
        ), CalcTool.REVERSE, actions = reverse); save()
    }

    private fun saved(vararg inputs: CalcInputs, recent: Boolean = false) = savedRows(SavedCalcList(inputs.mapIndexed { i, c -> SavedCalc("$i", 1L, c) }), data, recent)
    private val byKingambit = turned.copy(attacker = turned.attacker.copy(speciesId = "kingambit", item = "blackglasses", moveId = "kowtowcleave", nature = Nature.ADAMANT))
    private val claw = rain.copy(attacker = rain.attacker.copy(moveId = "dragonclaw"), defender = rain.defender.copy(speciesId = "garchomp", item = "choicescarf", nature = Nature.JOLLY))

    @Test @Board("C11-saved") fun savedCalcs() {
        calc(tool = CalcTool.SAVED, bars = true, saved = saved(rain, turned, byKingambit), history = saved(claw, byKingambit, recent = true)); save()
    }
    @Test @Board("C11a-saved-empty") fun savedEmpty() { calc(tool = CalcTool.SAVED); save() }

    // ---- Compare and the pro tools ----

    private val boosted = toggleCompare(rain).let { it.copy(attacker = it.attacker.copy(boost = 1)) }
    private val comparing = object : CalcActions { override suspend fun compare(inputs: CalcInputs) = compareView(data, inputs) }

    @Test @Board("C12-compare") fun compare() { calc(boosted, actions = comparing); save() }
    @Test @Board("C12a-compare-different") fun compareDifferent() { calc(boosted, actions = comparing, open = setOf(CalcPart.Different)); save() }
    @Test @Board("C13-pro-tools") fun proTools() { calc(bars = true); compose.onNode(hasContentDescription("Pro tools", substring = true) and hasClickAction()).performSemanticsAction(SemanticsActions.OnClick); save() }

    private val scaleShot get() = rain.copy(attacker = rain.attacker.copy(moveId = "scaleshot", hits = 3))
}
