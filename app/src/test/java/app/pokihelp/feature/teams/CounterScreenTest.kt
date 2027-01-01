package app.pokihelp.feature.teams

import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageFile
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.feature.calc.attackerRoster
import app.pokihelp.feature.calc.calcRoster
import app.pokihelp.feature.dex.Edge
import app.pokihelp.feature.speed.Order
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class CounterScreenTest {
    private val data = RealData.data
    private val roster = attackerRoster(data, calcRoster(data))
    private val teams = listOf(teamOf(weavileSlot).copy(id = "a", name = "A"), teamOf(snorlaxSlot).copy(id = "b", name = "B"))

    /** Garchomp's usage: Choice Scarf first, an unknown item dropped, a Jolly spread, Earthquake and friends. */
    private val chompMon = UsageMon(
        id = "garchomp", rank = 1, usage = 0.4,
        abilities = listOf(Share("roughskin", 0.7), Share("sandveil", 0.3)),
        items = listOf(Share("lifeorb", 0.3), Share("choicescarf", 0.5), Share("notanitem", 0.1)),
        moves = listOf(Share("earthquake", 1.0), Share("dragonclaw", 0.9), Share("rockslide", 0.8), Share("protect", 0.6)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.4)), teammates = emptyList(),
    )
    private val format = UsageFormat("f", "Reg M-C", "2026-11", 1630, 1000, listOf("2026-11"), pokemon = listOf(chompMon))
    private val usage = UsageFile(1, 1, "now", "Smogon", "Smogon usage", "https://www.smogon.com/stats/", doubles = format, singles = format)

    private fun state(choice: CounterChoice, saved: List<app.pokihelp.core.data.Team> = teams) = buildCounterState(data, choice, saved, true, roster, usage.asBest(true))

    @Test fun anEmptyTeamIsNotTheFirstChoice() {
        val empty = app.pokihelp.core.data.Team("none", "Empty", List(6) { TeamSlot() })
        assertEquals(teams.first().id, state(CounterChoice("garchomp", null), listOf(empty) + teams).team?.id)
        assertEquals("none", state(CounterChoice("garchomp", "none"), listOf(empty) + teams).team?.id)
        assertEquals("none", state(CounterChoice("garchomp", null), listOf(empty)).team?.id)
    }

    @Test fun theThreatStartsAsItsTopRealSetAndTheTeamDefaultsToTheFirst() {
        val s = state(CounterChoice("garchomp", null))
        assertEquals("a", s.team!!.id)
        assertEquals(listOf("weavile"), s.rows.map { it.species.id })
        assertTrue(s.fromUsage)
        assertFalse(s.edited)
        assertEquals("choicescarf", s.build!!.item)
        assertEquals(Nature.JOLLY, s.build!!.nature)
        assertEquals(listOf("choicescarf", "lifeorb"), s.items.map { it.first.id }) // most used first, unknown dropped
        assertEquals(0.7, s.abilityShares.getValue("roughskin"), 1e-9)
        assertEquals("b", state(CounterChoice("garchomp", "b")).team!!.id)
        val none = state(CounterChoice("notamon", null))
        assertNull(none.threat)
        assertTrue(none.rows.isEmpty())
    }

    @Test fun anEditedBuildDrivesTheVerdicts() {
        val top = state(CounterChoice("garchomp", null))
        val slow = top.build!!.copy(item = null, nature = Nature.BRAVE, sp = Stats(32, 32, 0, 0, 0, 0))
        val s = state(CounterChoice("garchomp", null, builds = mapOf("garchomp" to slow)))
        assertTrue(s.edited)
        assertEquals(slow, s.build)
        assertTrue(s.rows.single().threatSpeed < top.rows.single().threatSpeed)
    }

    @Test fun compareRunsEveryRowAgainWithItemB() {
        assertEquals("lifeorb", state(CounterChoice("garchomp", "a", compare = true)).itemB) // unset: the next most used item
        val noItem = state(CounterChoice("garchomp", "a", compare = true, itemB = null, itemBSet = true))
        assertNull(noItem.itemB) // a chosen "No item" is remembered
        assertNull(noItem.threatSideB!!.item)
        val s = state(CounterChoice("garchomp", "a", compare = true, itemB = "lifeorb", itemBSet = true))
        assertEquals(s.rows.size, s.rowsB.size)
        val a = s.rows.single()
        val b = s.rowsB.single()!!
        assertEquals(a.index, b.index)
        assertTrue(a.threatSpeed > b.threatSpeed) // the Scarf counts; Life Orb does not
        assertTrue(b.taken!!.damage.max > a.taken!!.damage.max) // Life Orb hits harder
        assertTrue(state(CounterChoice("garchomp", "a")).rowsB.isEmpty())
    }

    @Test fun aQuickTeamUsesTopSetsAndShowsWithNoSavedTeams() {
        val s = state(CounterChoice("weavile", QUICK_TEAM_ID, quick = listOf("garchomp", "snorlax")), saved = emptyList())
        assertEquals(QUICK_TEAM_ID, s.team!!.id)
        assertEquals(2, s.quickCount)
        assertEquals("choicescarf", s.team!!.slots.first { it.speciesId == "garchomp" }.item)
        assertEquals(setOf("garchomp", "snorlax"), s.rows.map { it.species.id }.toSet())
        assertTrue(state(CounterChoice("weavile", null), saved = emptyList()).teams.isEmpty())
    }

    @Test fun verdictsReadLikeACalc() {
        val eq = data.movesById.getValue("earthquake")
        fun hit(pct: Int, ko: KoResult?, uses: Int?) = Hit(eq, MoveDamage(listOf(DamageResult(List(16) { pct * 2 }, 200, 1.0))), ko, uses)
        assertEquals("Survives Earthquake 62.0–62.0% · 2HKO", takenVerdict(hit(62, KoResult(2, 1.0), 2)))
        assertEquals("May fall to Earthquake 95.0–95.0% · 37.5% OHKO · likely KO in 2 uses", takenVerdict(hit(95, KoResult(1, 0.375), 2)))
        assertEquals("Falls to Earthquake 120.0–120.0% · OHKO", takenVerdict(hit(120, KoResult(1, 1.0), 1)))
        assertEquals("Takes no damage", takenVerdict(null))
        assertEquals("OHKOs back with Earthquake 120.0–120.0%", dealtVerdict(hit(120, KoResult(1, 1.0), 1)))
        assertEquals("2HKOs back with Earthquake 60.0–60.0%", dealtVerdict(hit(60, KoResult(2, 1.0), 2)))
        assertEquals("Hits back with Earthquake 95.0–95.0% · 87.5% OHKO", dealtVerdict(hit(95, KoResult(1, 0.875), 1)))
        assertEquals("No damaging move it can use", dealtVerdict(null))
        assertEquals("Falls to Earthquake 120.0–120.0% · OHKO · fails if hit first", takenVerdict(hit(120, KoResult(1, 1.0), 1).copy(catch = "fails if hit first")))
        assertEquals("2HKOs back with Earthquake 60.0–60.0% · charges first", dealtVerdict(hit(60, KoResult(2, 1.0), 2).copy(catch = "charges first")))
        val row = state(CounterChoice("garchomp", "a")).rows.single()
        assertEquals("Outspeeds · ${row.threatSpeed + 1} vs ${row.threatSpeed} Speed", speedLine(row.copy(order = app.pokihelp.feature.speed.Order.FIRST, speed = row.threatSpeed + 1)))
        assertEquals("Moves first with priority · 50 vs ${row.threatSpeed} Speed", speedLine(row.copy(order = app.pokihelp.feature.speed.Order.FIRST, speed = 50)))
        assertEquals("2 HP · 32 Atk · 32 Spe", spSummary(Stats(2, 32, 0, 0, 0, 32)))
        assertEquals("No SP", spSummary(Stats.ZERO))
    }

    @Test fun aRowSaysBothHitsInALineEach() {
        val eq = data.movesById.getValue("earthquake")
        fun hit(dmg: Int, ko: KoResult?, uses: Int?, catch: String? = null) = Hit(eq, MoveDamage(listOf(DamageResult(List(16) { dmg }, 200, 1.0))), ko, uses, catch = catch)
        assertEquals("Earthquake 120–120% · OHKO", hitLine(hit(240, KoResult(1, 1.0), 1), "None"))
        assertEquals("Earthquake 99–99% · 2HKO · charges first", hitLine(hit(199, KoResult(2, 1.0), 2, "charges first"), "None")) // rounded down: 99.5% is no KO
        assertEquals("None", hitLine(null, "None"))
        assertEquals("81% OHKO", koShort(hit(200, KoResult(1, 0.8125), 1)))
        assertEquals("1% OHKO", koShort(hit(190, KoResult(1, 0.004), 2)))
        assertEquals("3 hits", koShort(hit(80, KoResult(3, 1.0), 3))); assertEquals("no KO", koShort(hit(4, null, null)))
    }

    @Test fun theSpeedLineNamesWhoMovesFirst() {
        val row = state(CounterChoice("garchomp", "a")).rows.single().copy(speed = 100, threatSpeed = 253)
        assertEquals("Garchomp first · 253 vs 100", firstLine(row.copy(order = app.pokihelp.feature.speed.Order.LAST), "Garchomp"))
        assertEquals("Weavile first by priority · 100 vs 253", firstLine(row.copy(order = app.pokihelp.feature.speed.Order.FIRST), "Garchomp"))
        assertEquals("Both 253", firstLine(row.copy(order = app.pokihelp.feature.speed.Order.TIE, speed = 253), "Garchomp"))
        assertEquals("Their Weavile first · 253 vs 100", firstLine(row.copy(order = app.pokihelp.feature.speed.Order.LAST), "Weavile"))
    }

    @Test fun theThreatsSetReadsOnOneLine() {
        val b = state(CounterChoice("garchomp", null)).build!!
        assertEquals("Choice Scarf · Jolly · 32 Atk 32 Spe", setCaption(data, b))
        assertEquals("No item · Jolly · No SP", setCaption(data, b.copy(item = null, sp = Stats.ZERO)))
    }

    /** The best counters: only wins, by the row's own judge, one row a Pokémon, none the user marked Don't suggest. */
    @Test fun bestCountersWinAndRespectDontSuggest() {
        val few = listOf("weavile", "snorlax", "garchomp", "incineroar").map(data.speciesById::getValue)
        val build = state(CounterChoice("garchomp", null)).build!!
        val best = bestCounters(data, build, true, few, format)!!
        assertTrue(best.rows.isNotEmpty())
        assertTrue(best.rows.all { verdictWord(it) == "Wins" })
        assertEquals(best.rows.size, best.rows.map { it.species.id }.distinct().size)
        val first = best.rows.first().species.id
        assertTrue(bestCounters(data, build, true, few, format, skip = setOf(first))!!.rows.none { it.species.id == first })
    }

    /** Beside a one-hit KO move its other moves are tested, on the set the row then opens. */
    @Test fun aLuckyMoveDoesNotCostAPokemonItsPlace() {
        val build = state(CounterChoice("garchomp", null)).build!!
        val best = bestCounters(data, build, true, roster, format)!!.rows.first { "sheercold" in it.species.learnset || "fissure" in it.species.learnset || "guillotine" in it.species.learnset || "horndrill" in it.species.learnset }
        val lucky = listOf("sheercold", "fissure", "guillotine", "horndrill").first { it in best.species.learnset }
        val slot = prefillBuild(data, best.species.id, format)!!.first
        val moves = listOf(best.dealt!!.move.id, lucky)
        val mon = chompMon.copy(id = best.species.id, abilities = listOf(Share(slot.ability!!, 1.0)), items = slot.item?.let { listOf(Share(it, 1.0)) }.orEmpty(), moves = moves.map { Share(it, 1.0) })
        val out = bestCounters(data, build, true, listOf(best.species), format.copy(pokemon = listOf(chompMon, mon)))!!
        val row = out.rows.single()
        assertEquals(moves[0], row.dealt!!.move.id)
        assertTrue(moves[0] in out.slots[row.index].moves)
    }

    /** Live data has an order, no share; Smogon's shares name it. */
    @Test fun sharesNameTheirSource() {
        assertEquals("share of its sets · Smogon", sharesCaption(state(CounterChoice("garchomp", null))))
        val live = buildCounterState(data, CounterChoice("garchomp", null), teams, true, roster, BestUsage(format.copy(rankOnly = true), label = null, updated = "2026-12-26"))
        assertTrue(live.rankOnly); assertEquals("most used first", sharesCaption(live))
    }

    /** An open matchup is found again by its key, with the numbers of now. */
    @Test fun anOpenMatchupIsFoundAgain() {
        val s = state(CounterChoice("garchomp", "a", compare = true))
        val p = teamPair(s, rowKey(s.rows.single()))!!
        assertEquals("weavile", p.slot.speciesId); assertEquals(s.rowsB.single(), p.b)
        assertNull(teamPair(state(CounterChoice("garchomp", "b")), rowKey(s.rows.single())))
        assertNull(bestPair(null, "weavile"))
    }

    /** A one-hit KO move lands three times in ten: a win by it is no counter. */
    @Test fun bestCountersNeverRestOnLuck() {
        val build = state(CounterChoice("garchomp", null)).build!!
        // Every Pokémon that learns one plays Fissure or Sheer Cold and nothing else.
        val luckOnly = roster.mapNotNull { s ->
            listOf("fissure", "sheercold").firstOrNull { it in s.learnset }?.let { chompMon.copy(id = s.id, moves = listOf(Share(it, 1.0))) }
        }
        val format = format.copy(pokemon = listOf(chompMon) + luckOnly)
        val slots = roster.mapNotNull { prefillBuild(data, it.id, format)?.first }
        val threat = threatOf(data, build)!!
        val wins = judged(data, slots, threat, true, countersAgainst(data, slots, threat, true)).filter { verdictWord(it) == "Wins" }
        fun lucky(r: CounterRow) = (r.dealt?.move?.accuracy ?: 100) <= 30
        assertTrue("some Pokémon wins by a one-hit KO move only", wins.any(::lucky))
        assertTrue(bestCounters(data, build, true, roster, format)!!.rows.none(::lucky))
    }

    /** The sheet a row opens says the same verdict and numbers as the row. */
    @Test fun theDetailAgreesWithTheRow() {
        val s = state(CounterChoice("garchomp", "a"))
        val row = s.rows.single()
        val d = counterDetail(data, row, s.team!!.slots[row.index], s.threatSide!!, s.build!!, "Most used set")
        val word = mapOf(app.pokihelp.feature.dex.Edge.PAGE to "Wins", app.pokihelp.feature.dex.Edge.OTHER to "Loses").getOrDefault(d.edge, null)
        assertEquals(verdictWord(row), word ?: verdictWord(row).takeIf { it == "Speed tie" || it == "Draw" })
        assertEquals("${row.speed} vs ${row.threatSpeed}", d.speeds)
        assertEquals(row.dealt!!.damage.maxPercent, d.best.single().maxPercent, 0.0)
        assertEquals(row.taken!!.damage.maxPercent, d.reply!!.maxPercent, 0.0)
        assertFalse('%' in d.verdict)
    }

    @Test fun rankedThreatsShowSharesOnlyFromSmogon() {
        val r = rankedThreats(usage.asBest(true), roster)
        assertEquals(listOf(Triple("garchomp", 1, 0.4)), r.map { Triple(it.species.id, it.rank, it.share) })
        assertNull(rankedThreats(usage.asBest(true).copy(format = format.copy(rankOnly = true), updated = "2026-12-22"), roster).single().share)
        assertTrue(rankedThreats(null, roster).isEmpty())
    }

    @Test fun aRowOpensTheCalcWithBothSides() {
        val s = state(CounterChoice("garchomp", "b")) // Snorlax: Protect only, so the threat attacks
        val row = s.rows.single()
        val inputs = calcInputsFor(row, s.threatSide!!)!!
        assertEquals("garchomp", inputs.attacker.speciesId)
        assertEquals("choicescarf", inputs.attacker.item)
        assertEquals(row.taken!!.move.id, inputs.attacker.moveId)
        assertEquals("snorlax", inputs.defender.speciesId)
        assertTrue(inputs.field.doubles)
    }

    /** [Hit.ko] is the first use with any KO chance; [Hit.uses] the first with at least 50%. The line names both when they differ. */
    @Test fun koAndLikelyKoReadApart() {
        assertEquals("OHKO", koWords(KoResult(1, 1.0), 1))
        assertEquals("60.0% OHKO", koWords(KoResult(1, 0.6), 1))
        assertEquals("7.8% 2HKO · likely KO in 3 uses", koWords(KoResult(2, 0.078), 3))
        assertEquals("1.0% OHKO · likely KO in 2 uses", koWords(KoResult(1, 0.01), 2))
        assertEquals("7.8% 4HKO · no likely KO in 5 uses", koWords(KoResult(4, 0.078), null))
        assertEquals("No KO in 5 uses", koWords(null, null))
    }

    /** Review I1: a newer choice must stop a stale run, so the finder's cancel check reaches every member. */
    @Test fun aStaleRunStopsAtTheCancelCheck() {
        var checks = 0
        buildCounterState(data, CounterChoice("garchomp", "a", compare = true), teams, true, roster, usage.asBest(true)) { checks++ }
        assertEquals(2, checks) // one member, item A and item B
        org.junit.Assert.assertThrows(kotlinx.coroutines.CancellationException::class.java) {
            buildCounterState(data, CounterChoice("garchomp", "a"), teams, true, roster, usage.asBest(true)) { throw kotlinx.coroutines.CancellationException("newer") }
        }
    }

    /** Review I2: edits are transforms of the latest build, so two quick edits both stick; each threat keeps its own edits. */
    @Test fun quickEditsBothStickAndEachThreatKeepsItsEdits() {
        val c0 = CounterChoice("garchomp", "a")
        val c1 = editBuild(data, c0, format) { it.copy(ability = "sandveil") } // starts from the top set
        val c2 = editBuild(data, c1, format) { it.copy(item = "lifeorb") }
        val b = c2.builds.getValue("garchomp")
        assertEquals("sandveil", b.ability)
        assertEquals("lifeorb", b.item)
        assertEquals(Nature.JOLLY, b.nature) // the rest of the top set
        val back = c2.copy(threat = "weavile").copy(threat = "garchomp")
        assertEquals(b, state(back).build)
        assertTrue(state(back).edited)
        assertEquals(c0, editBuild(data, c0.copy(threat = null), format) { it }.copy(threat = "garchomp"))
    }

    @Test fun aHarmlessThreatIsADrawNotALoss() {
        val harmless = mapOf("garchomp" to TeamSlot(speciesId = "garchomp", moves = listOf("protect", null, null, null)))
        val row = state(CounterChoice("garchomp", "b", builds = harmless)).rows.single() // Snorlax: Protect only too
        assertNull(row.taken)
        assertNull(row.dealt)
        assertTrue(isDraw(row))
        assertFalse(isDraw(state(CounterChoice("garchomp", "a")).rows.single()))
        assertEquals("Draw", verdictWord(row)); assertEquals(StatusTone.NEUTRAL, verdictTone(row))
    }

    @Test fun theItemListStaysTheThreatsOwnWhenItsStoneChanges() {
        val mega = mapOf("garchomp" to state(CounterChoice("garchomp", null)).build!!.copy(item = "garchompite"))
        val s = state(CounterChoice("garchomp", null, builds = mega))
        assertEquals("garchompmega", s.threat!!.id)
        assertEquals(listOf("choicescarf", "lifeorb"), s.items.map { it.first.id })
    }

    /** Review: "Survives Weather Ball 170.1–200.6%" read as a bug; a Focus Sash is why, so the line says so. */
    @Test fun aHitOverFullHpSaysWhatHoldsOn() {
        val zard = TeamSlot("charizard", "blaze", "charizarditey", Nature.MODEST, Stats(32, 0, 13, 21, 0, 0), listOf("solarbeam", "dragonpulse", "weatherball", "roost"))
        val leki = TeamSlot("regieleki", "transistor", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), listOf("voltswitch", "electroweb", "thunderbolt", "protect"))
        val row = countersAgainst(data, listOf(leki), threatOf(data, zard)!!, doubles = true).single()
        val taken = row.taken!!
        assertTrue(taken.damage.maxPercent > 100.0)
        assertEquals(2, taken.ko!!.hits) // the Sash takes the first hit
        assertTrue(takenVerdict(taken), takenVerdict(taken).startsWith("Survives ${taken.move.name} "))
        assertTrue(takenVerdict(taken), takenVerdict(taken).contains("with Focus Sash · 2HKO"))
        val eq = data.movesById.getValue("earthquake")
        val sturdy = Hit(eq, MoveDamage(listOf(DamageResult(List(16) { 240 }, 200, 1.0)), sturdy = true), KoResult(2, 1.0), 2)
        assertEquals("Survives Earthquake 120.0–120.0% with Sturdy · 2HKO", takenVerdict(sturdy))
        // Not from full HP: nothing holds on, so nothing is named.
        val hurt = Hit(eq, MoveDamage(listOf(DamageResult(List(16) { 120 }, 200, 1.0)), startHp = 150, sash = true), KoResult(2, 1.0), 2)
        assertEquals("Survives Earthquake 60.0–60.0% · 2HKO", takenVerdict(hurt))
    }

    /** Review: the ability chips came in slot order, so a 0.1% ability led; most used first, unused ones after in slot order. */
    @Test fun abilityChipsGoMostUsedFirst() {
        assertEquals(listOf("b", "c", "a", "d"), abilitiesByUse(listOf("a", "b", "c", "d"), mapOf("a" to 0.001, "b" to 0.7, "c" to 0.3)))
        assertEquals(listOf("a", "b"), abilitiesByUse(listOf("a", "b"), emptyMap()))
    }

    @Test fun aNearlyCertainKoReadsAsCertain() {
        val eq = data.movesById.getValue("earthquake")
        val h = Hit(eq, MoveDamage(listOf(DamageResult(List(16) { 240 }, 200, 1.0))), KoResult(1, 1.0 - 1e-12), 1)
        assertTrue(takenVerdict(h).startsWith("Falls to"))
        assertTrue(dealtVerdict(h).startsWith("OHKOs back"))
    }
}
