package app.pokihelp.feature.tracker

import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.LiveMatchup
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.infer.DefaultSetInference
import app.pokihelp.feature.battle.sixSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The words and small sums of the tracker's pages. */
class TrackerWordsTest {
    private val data = ProFixtures.data
    private val me0 = Ref(true, 0)
    private val me1 = Ref(true, 1)
    private val them0 = Ref(false, 0)
    private val them1 = Ref(false, 1)
    private val mine = sixSlots(listOf(ProFixtures.incineroar, ProFixtures.garchomp, ProFixtures.kingambit, ProFixtures.talonflame))

    private fun battle(vararg log: LoggedEvent, bestOf3: Boolean = false) = log.fold(
        TrackerSession(
            "s", 0, BattleFormat.DOUBLES, slots = mine, oppPreview = listOf("garchomp", "kingambit", "incineroar", "charizard", null, null), bestOf3 = bestOf3,
            games = listOf(GameLog(myBrought = listOf(0, 1, 2, 3), myLeads = listOf(0, 1), oppLeads = listOf(0, 1))), stage = TrackerStage.BATTLE,
        ),
    ) { s, e -> s.log(e) }
    private fun state(s: TrackerSession) = TrackerState(s, readSession(s, data), null, null)
    private fun hit(few: Int, many: Int, max: Double = 51.0, move: String = "moonblast", charges: Boolean = false) = LiveHit(move, max - 8, max, max - 8, max, 0.0, 1.0, 1.0, few, many, charges)

    @Test fun percents() {
        assertEquals(listOf("<1%", "0%", "100%", ">99%", "46%"), listOf(0.001, 0.0, 1.0, 0.996, 0.46).map(::pct))
        assertEquals("63-112", speedRangeText(SpeedRange(63, 112, 70, 0.22)))
        assertEquals("70", speedRangeText(SpeedRange(70, 70, 70, 1.0)))
    }

    @Test fun aHitSaysWhatItComesTo() {
        assertEquals("KO" to KoBand.OHKO, hitWord(hit(1, 1)))
        assertEquals("1–2 hits" to KoBand.OHKO, hitWord(hit(1, 2)))
        assertEquals("2HKO" to KoBand.TWO_HKO, hitWord(hit(2, 2)))
        assertEquals("2–3 hits" to KoBand.TWO_HKO, hitWord(hit(2, 3)))
        assertEquals("4 hits" to KoBand.THREE_PLUS, hitWord(hit(4, 4)))
        assertEquals("3+ hits" to KoBand.THREE_PLUS, hitWord(hit(3, 5)))
        assertEquals("5+ hits" to KoBand.SURVIVES, hitWord(hit(5, 5)))
        assertEquals("43–51%", rangeText(hit(2, 2)))
    }

    @Test fun theStrongestFourKeepBothSides() {
        fun pair(a: Int, b: Int, my: LiveHit?, their: LiveHit?) = LiveMatchup(a, b, my, their, 0.5)
        val ms = listOf(
            pair(0, 0, hit(1, 1), hit(4, 4, 27.0)), pair(0, 1, hit(1, 1, 120.0), hit(5, 5, 10.0)),
            pair(1, 0, hit(2, 2), null), pair(1, 1, hit(2, 3), hit(5, 5, 9.0)),
        )
        val lines = calcLines(ms)
        assertEquals(7, lines.size)
        assertEquals("the surest KO first, then more damage", listOf(120.0, 51.0), lines.take(2).map { it.hit.likelyMax })
        val top = strongest(lines)
        assertEquals(4, top.size)
        assertEquals("their best is always among them", listOf(27.0), top.filter { !it.mine }.map { it.hit.likelyMax })
        assertEquals(top, lines.filter { it in top })
        assertTrue(strongest(emptyList()).isEmpty())
        // A move that charges first never leads.
        assertFalse(calcLines(listOf(pair(0, 0, hit(1, 1, charges = true), hit(3, 3))))[0].hit.charges)
    }

    @Test fun whoMovesFirst() {
        val names = "Garchomp" to "Sneasler"
        assertEquals("Garchomp moves first" to true, firstText(names, 0.0))
        assertEquals("Garchomp probably moves first" to true, firstText(names, 0.3))
        assertEquals("Sneasler moves first" to false, firstText(names, 0.97))
        assertEquals("Sneasler probably moves first" to false, firstText(names, 0.64))
        assertEquals("Either can move first" to null, firstText(names, 0.5))
    }

    @Test fun tilesSayStagesStatusAndHp() {
        val st = state(battle(LoggedEvent.Stage(me0, ATK, 1), LoggedEvent.Stage(me0, SPE, -2), LoggedEvent.SetStatus(me0, Status.POISON), LoggedEvent.Hp(them0, 1)))
        assertEquals(listOf("+1 Atk", "\u22122 Spe"), stageTags(monNow(st, me0)))
        assertEquals("Poison", statusTag(monNow(st, me0).status))
        assertNull(statusTag(Status.NONE))
        assertEquals(1, hpPercent(monNow(st, them0)))
        val max = monNow(st, me0).maxHp
        assertEquals("any HP left is at least 1%", 1, hpPercent(monNow(state(battle(LoggedEvent.Hp(me0, 1))), me0)))
        assertEquals(100, hpPercent(monNow(st, me0)).also { assertTrue(max > 100) })
        assertEquals(0, hpPercent(monNow(state(battle(LoggedEvent.Hp(me0, 0))), me0)))
    }

    @Test fun theItemLineTellsSeenGoneAndGuess() {
        val b = DefaultSetInference(data, ProFixtures.usage).prior("garchomp")
        val speed = SpeedRange(100, 120, 110, 0.5)
        val top = b.let { OppRead(it, false, speed, speed) }.itemShares.first()
        fun line(vararg e: LoggedEvent) = battle(*e).let { s -> itemLine(data, TrackerState(s, readSession(s, data), mapOf(0 to OppRead(b, false, speed, speed)), null), them0) }
        assertEquals("${guessItemName(data, top.value)} ${pct(top.p)}", line())
        assertEquals("Choice Scarf", line(LoggedEvent.Item(them0, "choicescarf")))
        assertEquals("Choice Scarf, used", line(LoggedEvent.Item(them0, "choicescarf", gone = true)))
        assertEquals("No item", line(LoggedEvent.Item(them0, null)))
        assertNull("still loading", itemLine(data, state(battle()), them0))
        assertEquals("Sitrus Berry", itemLine(data, state(battle()), me0))
        // Team preview: the chance beside the name, "seen" once it is known, and nothing for a stone that is all but sure.
        val opp = OppRead(b, false, speed, speed)
        assertEquals(guessItemName(data, top.value) to "${pct(top.p)} maybe", previewItem(data, opp, SeenFacts()))
        assertEquals("Choice Scarf" to "seen", previewItem(data, opp, SeenFacts("choicescarf", itemKnown = true)))
        assertEquals("No item" to "seen", previewItem(data, opp, SeenFacts(null, itemKnown = true)))
        assertEquals("garchompmega", previewSpecies(data, "garchomp", null, SeenFacts("garchompite", itemKnown = true))!!.id)
        assertEquals("garchomp", previewSpecies(data, "garchomp", null, SeenFacts())!!.id)
    }

    @Test fun setsWithTheSameSpreadCountOnce() {
        val b = DefaultSetInference(data, ProFixtures.usage).prior("garchomp")
        val shares = spreadShares(b)
        assertEquals(b.sets.sumOf { it.p }, shares.sumOf { it.p }, 1e-9)
        assertEquals(shares.map { it.value }.distinct(), shares.map { it.value })
        assertEquals(shares.map { it.p }.sortedDescending(), shares.map { it.p })
        assertEquals("Timid · 32 SpA 32 Spe", spreadText(Nature.TIMID, Stats(0, 0, 0, 32, 0, 32)))
        assertEquals("Timid", spreadText(Nature.TIMID, Stats.ZERO))
    }

    @Test fun logEntriesInWords() {
        val s = battle()
        fun t(e: LoggedEvent) = entryText(data, s, e)
        assertEquals("Dragon Claw on Garchomp", t(LoggedEvent.Move(me1, "dragonclaw", listOf(them0), listOf(40))))
        assertEquals("Earthquake on Garchomp and Kingambit, crit", t(LoggedEvent.Move(me1, "earthquake", listOf(them0, them1), crit = true)))
        assertEquals("Dragon Claw on Garchomp, missed", t(LoggedEvent.Move(me1, "dragonclaw", listOf(them0), missed = true)))
        assertEquals("Protect", t(LoggedEvent.Move(me1, "protect")))
        assertEquals(listOf("Fainted", "HP 45%", "HP 120"), listOf(LoggedEvent.Hp(them0, 0), LoggedEvent.Hp(them0, 45), LoggedEvent.Hp(me0, 120)).map(::t))
        assertEquals("Choice Scarf, used", t(LoggedEvent.Item(them0, "choicescarf", gone = true)))
        assertEquals("Rough Skin", t(LoggedEvent.Ability(them0, "roughskin")))
        assertEquals("Atk +2", t(LoggedEvent.Stage(me0, ATK, 2)))
        assertEquals("Sun, 1 turn left", t(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN", 1)))
        assertEquals("Your Tailwind", t(LoggedEvent.Field(FieldKey.MY_TAILWIND.key, ON)))
        val two = battle(LoggedEvent.Hp(them0, 45)).nextTurn().log(LoggedEvent.Hp(them1, 45)).log(LoggedEvent.Hp(me0, 5))
        assertEquals("newest first", listOf(1 to 1, 1 to 0, 0 to 0), logEntries(two).map { it.turn to it.index })
    }

    @Test fun howLongAgo() {
        val m = 60_000L
        assertEquals(
            listOf("just now", "1 minute ago", "22 minutes ago", "1 hour ago", "3 hours ago", "1 day ago", "2 days ago"),
            listOf(0L, m, 22 * m, 60 * m, 200 * m, 24 * 60 * m, 50 * 60 * m).map { agoText(1_000, 1_000 + it) },
        )
        assertEquals("a clock set back", "just now", agoText(5_000_000, 0))
    }

    @Test fun whoCanComeIn() {
        val st = state(battle(LoggedEvent.SwitchIn(Ref(false, 3), 0), LoggedEvent.Hp(them1, 0)))
        assertEquals("seen ones first, the fainted left out", listOf(0, 2), benchRefs(st, mine = false).map { it.index })
        assertEquals(listOf(2, 3), benchRefs(st, mine = true).map { it.index })
        assertEquals(listOf(Ref(false, 3), me0, me1), activeRefs(st.read))
    }

    // ---- The end ----

    @Test fun theResultShowsOnTheField() {
        val down = (0..3).map { LoggedEvent.Hp(Ref(false, it), 0) }
        fun r(vararg e: LoggedEvent) = battle(*e).let { shownResult(it, readSession(it, data)) }
        assertNull(r())
        assertNull(r(*down.take(3).toTypedArray()))
        assertEquals(MatchResult.WIN, r(*down.toTypedArray()))
        assertEquals(MatchResult.LOSS, r(*(0..3).map { LoggedEvent.Hp(Ref(true, it), 0) }.toTypedArray()))
        assertNull("both sides down: a tie or a slip, so it asks", r(*(down + (0..3).map { LoggedEvent.Hp(Ref(true, it), 0) }).toTypedArray()))
    }

    @Test fun aSetCountsItsGames() {
        fun set(vararg r: MatchResult?) = battle(bestOf3 = true).copy(games = r.map { GameLog(result = it) })
        val w = MatchResult.WIN; val l = MatchResult.LOSS; val t = MatchResult.TIE
        assertEquals("Set 1-0", setTitle(set(w, null), ended = false))
        assertEquals(listOf("Set won 2-1", "Set lost 0-2", "Set tied 1-1"), listOf(set(w, l, w), set(l, l), set(w, l, t)).map { setTitle(it, ended = true) })
        assertEquals(listOf(false, false, true, true, true, false), listOf(set(w), set(w, l), set(w, w), set(l, l), set(w, l, t), set(w, l, null)).map(::setOver))
        assertEquals("Winter set, best of 3", setLine(set(w).copy(setName = " Winter set ")))
        assertEquals("Best of 3", setLine(set(w)))
        assertEquals("End game 2", endTitle(set(w, null))); assertEquals("End game", endTitle(battle()))
        assertEquals("16123", ratingTyped("1,612 345"))
    }

    // ---- Set up and preview ----

    @Test fun resumeHeadingNamesGameTurnOrPreview() {
        val three = battle().nextTurn().nextTurn()
        assertEquals("Turn 3", resumeHeading(three))
        assertEquals("Game 2 · Turn 3", resumeHeading(three.copy(bestOf3 = true, games = listOf(GameLog()) + three.games)))
        assertEquals("Team preview", resumeHeading(three.copy(stage = TrackerStage.PREVIEW)))
        assertEquals("Game 2 · Team preview", resumeHeading(three.copy(stage = TrackerStage.PREVIEW, bestOf3 = true, games = listOf(GameLog(), GameLog()))))
    }

    @Test fun leadReasonCountsOnlyWhenPlural() {
        assertEquals("Pick your lead", pickLeadsText(1, "your"))
        assertEquals("Pick their 2 leads", pickLeadsText(2, "their"))
        assertEquals("Seen in game 1", seenTitle(1)); assertEquals("Seen in games 1 and 2", seenTitle(2))
    }
}
