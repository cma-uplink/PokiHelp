package app.pokihelp.feature.speed

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.slotStats
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.weavileSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeedLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)
    private fun row(id: String, k: StatKind, tw: Boolean = false) = statRow(sp(id), k, tw)

    @Test fun garchompSpeed() { // base 102
        val r = row("garchomp", StatKind.SPE)
        assertEquals(Bench(122, 154, 169), r.raw)
        assertEquals(138, statValue(sp("garchomp").baseStats, StatKind.SPE, 32, SpeedNature.MINUS))
    }

    @Test fun everyStatForGarchomp() { // 108/130/95/80/85/102
        assertEquals(listOf(183, 215), row("garchomp", StatKind.HP).rawValues) // no nature
        assertEquals(listOf(150, 182, 200), row("garchomp", StatKind.ATK).rawValues)
        assertEquals(listOf(115, 147, 161), row("garchomp", StatKind.DEF).rawValues)
        assertEquals(listOf(100, 132, 145), row("garchomp", StatKind.SPA).rawValues)
        assertEquals(listOf(105, 137, 150), row("garchomp", StatKind.SPD).rawValues)
        assertEquals(listOf(600), row("garchomp", StatKind.BST).rawValues)
    }

    @Test fun tailwindDoublesListAndKeepsRaw() {
        val r = row("garchomp", StatKind.SPE, tw = true)
        assertEquals(Bench(244, 308, 338), r.shown)
        assertEquals(Bench(122, 154, 169), r.raw)
        assertEquals(row("garchomp", StatKind.ATK).raw, row("garchomp", StatKind.ATK, tw = true).raw) // Spe only
    }

    @Test fun stackedModifiers() {
        fun e(s: Int, m: SpeedMods) = effectiveSpeed(s, m)
        assertEquals(169, e(169, SpeedMods()))
        assertEquals(338, e(169, SpeedMods(tailwind = true)))
        assertEquals(253, e(169, SpeedMods(scarf = true)))
        assertEquals(84, e(169, SpeedMods(paralyzed = true)))
        assertEquals(303, e(101, SpeedMods(scarf = true, tailwind = true)))
        assertEquals(75, e(101, SpeedMods(scarf = true, paralyzed = true))) // 151, then halved and floored, as the calc
        assertEquals(101, e(101, SpeedMods(tailwind = true, paralyzed = true)))
        assertEquals(253, e(169, SpeedMods(stage = 1)))
        assertEquals(338, e(169, SpeedMods(stage = 2)))
        assertEquals(112, e(169, SpeedMods(stage = -1)))
    }

    @Test fun summaryNamesTheConfig() {
        val pin = PinConfig("garchomp", 32, SpeedNature.PLUS, SpeedMods(scarf = true))
        assertEquals("Garchomp · 32 SP · +10% · Scarf → 253", pinSummary("Garchomp", StatKind.SPE, pin, 253))
    }

    @Test fun orderAndTies() {
        assertEquals(Order.FIRST, orderOf(170, 169, false))
        assertEquals(Order.LAST, orderOf(170, 169, true))
        assertEquals(Order.TIE, orderOf(169, 169, true))
    }

    @Test fun sortFlipsAndBst() {
        val rows = listOf("garchomp", "incineroar", "gardevoir").map { row(it, StatKind.BST) }
        val hi = sortTiers(rows, false).map { it.key }
        assertEquals(hi.sortedDescending(), hi)
        assertEquals(hi.reversed(), sortTiers(rows, true).map { it.key })
    }

    @Test fun pinPlacementAndTieLabel() {
        val rows = listOf("garchomp", "incineroar").map { row(it, StatKind.SPE) }
        val g = sp("garchomp")
        val tied = buildEntries(rows, false, false, 169)
        val t = tied.first { it.row.species.id == g.id }
        assertEquals(Order.TIE, t.vsPinned)
        assertEquals("Max 169", t.tie)
        assertTrue(buildEntries(rows, false, false, 999).all { it.vsPinned == Order.FIRST && it.tie == null })
        assertTrue(buildEntries(rows, false, false, null).all { it.vsPinned == null && it.diff == null })
    }

    @Test fun equalValuesShareARankAndTheNextOneCountsThem() {
        // Garchomp twice (a tie), then the slower Incineroar.
        val rows = listOf("incineroar", "garchomp", "garchomp").map { row(it, StatKind.SPE) }
        assertEquals(listOf("garchomp" to 1, "garchomp" to 1, "incineroar" to 3), buildEntries(rows, false, false, null).map { it.row.species.id to it.rank })
        assertEquals(listOf(1, 2, 2), buildEntries(rows, true, false, null).map { it.rank })
    }

    @Test fun theSearchKeepsTheRanksOfTheWholeTable() {
        val all = buildSpeedState(data, SpeedInputs()).entries.first { it.row.species.id == "garchomp" }.rank
        val st = buildSpeedState(data, SpeedInputs(query = "garchomp", pin = PinConfig("garchomp")))
        assertTrue(all > 1)
        assertEquals(all, st.entries.first { it.row.species.id == "garchomp" }.rank)
        assertEquals(all, st.pinnedRank)
        assertNull(buildSpeedState(data, SpeedInputs()).pinnedRank)
    }

    @Test fun youCanCompareWithThe32SpColumn() {
        val rows = listOf(row("garchomp", StatKind.SPE)) // 122, 154, 169
        assertEquals(-19, buildEntries(rows, false, false, 150).single().diff)
        assertEquals(-4, buildEntries(rows, false, false, 150, versus32 = true).single().diff)
    }

    @Test fun modifiersForEveryoneCountOnEveryRowOnThePinAndOnTheTeam() {
        val scarf = SpeedMods(scarf = true)
        assertEquals(253, statRow(sp("garchomp"), StatKind.SPE, everyone = scarf).key)
        assertEquals(row("garchomp", StatKind.ATK).shown, statRow(sp("garchomp"), StatKind.ATK, everyone = scarf).shown) // Speed only
        val st = buildSpeedState(data, SpeedInputs(pin = PinConfig("garchomp"), everyone = scarf))
        assertEquals(253, st.pinnedValue)
        assertEquals(Order.TIE, st.entries.first { it.row.species.id == "garchomp" }.vsPinned)
        // A Scarf of its own counts once, stages add up.
        assertEquals(scarf, scarf + scarf)
        assertEquals(6, (SpeedMods(stage = 5) + SpeedMods(stage = 4)).stage)
        val slots = teamOf(snorlaxSlot, weavileSlot).slots
        assertEquals(listOf(97, 37), teamSpeedRows(data, slots, null, myTailwind = false, trickRoom = false, everyone = SpeedMods(paralyzed = true)).map { it.speed })
    }

    @Test fun electricTerrainDoublesSurgeSurfer() {
        val raichu = data.species.first { fieldRush(it, Weather.NONE, electric = true) }
        assertFalse(fieldRush(raichu, Weather.NONE, electric = false))
        assertEquals(statRow(raichu, StatKind.SPE).key * 2, statRow(raichu, StatKind.SPE, electric = true).key)
        assertFalse(fieldRush(sp("garchomp"), Weather.NONE, electric = true))
    }

    @Test fun theLineUnderATeamCountsWhoMovesFirst() {
        val slots = teamOf(snorlaxSlot, weavileSlot).slots
        assertEquals("1 of 2 moves first", movesFirstLine(teamSpeedRows(data, slots, opponent = 169, myTailwind = false, trickRoom = false)))
        assertEquals("2 of 2 move first", movesFirstLine(teamSpeedRows(data, slots, opponent = 20, myTailwind = false, trickRoom = false)))
        assertNull(movesFirstLine(teamSpeedRows(data, slots, opponent = null, myTailwind = false, trickRoom = false)))
        assertNull(movesFirstLine(emptyList()))
    }

    @Test fun aRealNatureDecidesTheStatAndTheNameShown() {
        val jolly = PinConfig("garchomp", natureOf = Nature.JOLLY, spread = Stats(2, 32, 0, 0, 0, 32))
        assertEquals(listOf(SpeedNature.PLUS, SpeedNature.MINUS, SpeedNature.NEUTRAL, SpeedNature.NEUTRAL), listOf(StatKind.SPE, StatKind.SPA, StatKind.ATK, StatKind.HP).map(jolly::natureFor))
        assertEquals(listOf(32, 32, 2, 0), listOf(StatKind.SPE, StatKind.ATK, StatKind.HP, StatKind.DEF).map(jolly::spFor))
        assertEquals(Nature.JOLLY, shownNature(jolly, sp("garchomp"), StatKind.SPE))
        assertEquals(Stat.SPE, shownNature(PinConfig("garchomp"), sp("garchomp"), StatKind.SPE).plus) // "+10%" named as a nature
        assertEquals(Stat.SPE, shownNature(PinConfig("garchomp", nature = SpeedNature.MINUS), sp("garchomp"), StatKind.SPE).minus)
        assertNull(shownNature(PinConfig("garchomp", nature = SpeedNature.NEUTRAL), sp("garchomp"), StatKind.SPE).plus)
    }

    @Test fun aTeamMemberBringsItsBuildToTheComparison() {
        val picks = teamPicks(data, listOf(teamOf(snorlaxSlot, weavileSlot), teamOf(weavileSlot)), StatKind.SPE)
        assertEquals(listOf("snorlax" to 75, "weavile" to 194), picks.map { it.species.id to it.value }) // the same Weavile counts once
        assertTrue(picks[0].pin.mods.scarf)
        assertEquals(75, buildSpeedState(data, SpeedInputs(pin = picks[0].pin)).pinnedValue)
    }

    @Test fun theMostUsedStandFirstWhenChoosing() {
        val usage = format(mon("incineroar", 1, 0.5), mon("garchomp", 2, 0.4))
        val roster = listOf("weavile", "garchomp", "incineroar").map(::sp)
        assertEquals(listOf("incineroar", "garchomp", "weavile"), byUsage(roster, usage).map { it.first.id })
        assertEquals(listOf(null, null, null), byUsage(roster, null).map { it.second })
    }

    @Test fun trickRoomPinPlacement() {
        val rows = listOf("garchomp", "incineroar").map { row(it, StatKind.SPE) } // 169 and 112
        // Trick Room: list ascending; a 140 pinned moves after the 112 one, before the 169 one.
        val e = buildEntries(rows, true, true, 140)
        assertEquals(listOf("incineroar", "garchomp"), e.map { it.row.species.id })
        assertEquals(Order.LAST, e[0].vsPinned)
        assertEquals(Order.FIRST, e[1].vsPinned)
        assertTrue(e.all { it.reversed })
        assertNull(e[0].tie)
    }

    @Test fun stateEndToEnd() {
        val inputs = SpeedInputs(kind = StatKind.SPE, tailwind = true, pin = PinConfig("garchomp", 32, SpeedNature.PLUS))
        val st = buildSpeedState(data, inputs)
        assertEquals(169, st.pinnedBase)
        assertEquals(338, st.pinnedValue)
        val tr = buildSpeedState(data, inputs.copy(tailwind = false, trickRoom = true, lowestFirst = false))
        val keys = tr.entries.map { it.row.key }
        assertEquals(keys.sorted(), keys) // Trick Room forces slowest first
        val hp = buildSpeedState(data, inputs.copy(kind = StatKind.HP))
        assertEquals(215, hp.pinnedValue) // Tailwind ignored off Spe
    }

    @Test fun rosterAndFilters() {
        val ids = speedRoster(data).map { it.id }.toSet()
        assertTrue(data.species.filter { it.status != "legal" || it.isBattleOnly }.none { it.id in ids })
        val rows = speedRoster(data).map { statRow(it, StatKind.SPE) }
        assertTrue(filterRows(rows, "garch", setOf("Dragon")).isNotEmpty())
        assertFalse(filterRows(rows, "garch", setOf("Water")).isNotEmpty())
    }

    @Test fun teamRowsUseEachBuildAndScarf() {
        val slots = teamOf(snorlaxSlot, weavileSlot).slots
        val rows = teamSpeedRows(data, slots, opponent = 169, myTailwind = false, trickRoom = false)
        assertEquals(listOf("weavile" to 194, "snorlax" to 75), rows.map { it.species.id to it.speed }) // fastest first
        assertEquals(listOf(Order.FIRST, Order.LAST), rows.map { it.order })
        assertTrue(rows[1].scarf)
        val tw = teamSpeedRows(data, slots, opponent = 169, myTailwind = true, trickRoom = false)
        assertEquals(listOf(388, 150), tw.map { it.speed })
        val tr = teamSpeedRows(data, slots, opponent = 169, myTailwind = false, trickRoom = true)
        assertEquals(listOf("snorlax", "weavile"), tr.map { it.species.id }) // slowest first
        assertEquals(listOf(Order.FIRST, Order.LAST), tr.map { it.order })
        assertNull(teamSpeedRows(data, slots, opponent = null, myTailwind = false, trickRoom = false).first().order)
        assertEquals(Order.TIE, teamSpeedRows(data, slots, opponent = 194, myTailwind = false, trickRoom = false).first().order)
    }

    @Test fun weatherSpeedAbilitiesDouble() {
        assertEquals(338, effectiveSpeed(169, SpeedMods(weatherAbility = true)))
        assertEquals(676, effectiveSpeed(169, SpeedMods(weatherAbility = true, tailwind = true)))
        val slots = teamOf(TeamSlot(speciesId = "basculegion", ability = "swiftswim"), TeamSlot(speciesId = "basculegion", ability = "adaptability")).slots
        fun speeds(w: Weather) = teamSpeedRows(data, slots, null, myTailwind = false, trickRoom = false, weather = w).map { it.speed }
        val base = speeds(Weather.NONE)
        assertEquals(listOf(base[0] * 2, base[1]), speeds(Weather.RAIN)) // only Swift Swim doubles
        assertEquals(base, speeds(Weather.SUN))
        // The screen state passes the weather through for Spe.
        val state = buildSpeedState(data, SpeedInputs(teamMode = true, weather = Weather.RAIN), teams = listOf(teamOf(*slots.take(1).toTypedArray())))
        assertEquals(base[0] * 2, state.teamRows.single().speed)
    }

    @Test fun aMemberHoldingItsMegaStoneUsesTheMegasSpeed() {
        val slot = TeamSlot(speciesId = "garchomp", item = "garchompite")
        val row = teamSpeedRows(data, teamOf(slot).slots, opponent = null, myTailwind = false, trickRoom = false).single()
        assertEquals("garchompmega", row.species.id)
        assertEquals(slotStats(data, slot.copy(speciesId = "garchompmega"))!!.spe, row.speed)
        assertNotEquals(slotStats(data, slot)!!.spe, row.speed)
    }

    @Test fun verdictWords() {
        assertEquals("Moves first", speedVerdict(Order.FIRST))
        assertEquals("Moves after", speedVerdict(Order.LAST))
        assertEquals("Speed tie", speedVerdict(Order.TIE))
    }

    @Test fun teamModeStateUsesThePinAsTheOpponent() {
        val team = teamOf(weavileSlot)
        val i = SpeedInputs(teamMode = true, pin = PinConfig("garchomp"))
        val s = buildSpeedState(data, i, teams = listOf(team))
        assertEquals(team, s.team) // the first team by default
        assertEquals(169, s.pinnedValue)
        assertEquals(listOf(194), s.teamRows.map { it.speed })
        // Their Tailwind doubles the opponent only.
        val theirs = buildSpeedState(data, i.copy(tailwind = true), teams = listOf(team))
        assertEquals(338, theirs.pinnedValue)
        assertEquals(listOf(Order.LAST), theirs.teamRows.map { it.order })
        assertTrue(buildSpeedState(data, i.copy(teamId = "gone"), teams = listOf(team)).teamRows.isNotEmpty()) // a gone id falls back
        assertTrue(buildSpeedState(data, i.copy(teamMode = false), teams = listOf(team)).teamRows.isEmpty())
    }

    @Test fun teamRowReadsAsOneSentence() {
        val rows = teamSpeedRows(data, teamOf(snorlaxSlot).slots, opponent = 169, myTailwind = false, trickRoom = false)
        assertEquals("Snorlax. Speed 75, Choice Scarf. Moves after.", teamRowSpoken(rows.single()))
        val none = teamSpeedRows(data, teamOf(weavileSlot).slots, opponent = null, myTailwind = false, trickRoom = false)
        assertEquals("Weavile. Speed 194.", teamRowSpoken(none.single()))
    }
}
