package app.pokihelp.feature.tracker

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.feature.battle.sixSlots
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackerLogicTest {
    private val data = ProFixtures.data
    private val mine = sixSlots(listOf(ProFixtures.incineroar, ProFixtures.garchomp, ProFixtures.kingambit, ProFixtures.talonflame))
    private val me0 = Ref(true, 0)
    private val me1 = Ref(true, 1)
    private val them0 = Ref(false, 0)
    private val them1 = Ref(false, 1)

    /** Doubles, my Incineroar + Garchomp against their Garchomp + Kingambit, battle started. */
    private fun battle(bestOf3: Boolean = false) = TrackerSession(
        id = "s", startedAt = 1000, format = BattleFormat.DOUBLES, teamId = "t", teamName = "Team", slots = mine,
        oppPreview = listOf("garchomp", "kingambit", "incineroar", "charizard", null, null), bestOf3 = bestOf3, setId = if (bestOf3) "set" else null,
        games = listOf(GameLog(myBrought = listOf(0, 1, 2, 3), myLeads = listOf(0, 1), oppLeads = listOf(0, 1))), stage = TrackerStage.BATTLE,
    )

    private fun TrackerSession.logAll(vararg e: LoggedEvent) = e.fold(this) { s, x -> s.log(x) }

    @Test fun aFourMoveTurnGivesAnOrderForEveryMineTheirsPair() {
        val s = battle().logAll(
            LoggedEvent.Move(them0, "earthquake"), LoggedEvent.Move(me0, "fakeout", listOf(them1)),
            LoggedEvent.Move(them1, "kowtowcleave", listOf(me1)), LoggedEvent.Move(me1, "dragonclaw", listOf(them0)),
        )
        val read = readSession(s, data)
        val o0 = read.observations[0].filterIsInstance<Observation.Order>()
        val o1 = read.observations[1].filterIsInstance<Observation.Order>()
        assertEquals(listOf(true, true), o0.map { it.theyFirst })
        assertEquals(listOf("fakeout", "dragonclaw"), o0.map { it.myMoveId })
        assertEquals(listOf(false, true), o1.map { it.theyFirst })
        assertEquals(listOf(ProFixtures.incineroar, ProFixtures.garchomp), o1.map { it.mine.slot })
        // Moves of a later turn never pair with this one.
        val next = readSession(s.nextTurn().logAll(LoggedEvent.Move(them0, "earthquake")), data)
        assertEquals(2, next.observations[0].count { it is Observation.Order })
        assertEquals(1, next.observations[0].count { it is Observation.MoveSeen }) // a move is revealed once
    }

    @Test fun intimidateLowersEveryFoeOutAndEndsWhenTheyLeave() {
        // My Incineroar leads with Intimidate: both their leads take it, my own side doesn't.
        val s = battle()
        val read = readSession(s, data)
        assertEquals(listOf(1, 1), read.theirs.take(2).map { it.intimidated })
        assertEquals(listOf(0, 0), read.mine.take(2).map { it.intimidated })
        // Their Charizard comes in after it: no drop. Their Garchomp leaves and comes back: its drop is gone.
        val swapped = readSession(s.logAll(LoggedEvent.SwitchIn(Ref(false, 3), 0), LoggedEvent.SwitchIn(them0, 1)), data)
        assertEquals(0, swapped.theirs[3].intimidated)
        assertEquals(0, swapped.theirs[0].intimidated)
        // My Incineroar out and back in: it intimidates again, once per entry.
        val again = readSession(s.logAll(LoggedEvent.SwitchIn(Ref(true, 2), 0)).nextTurn().logAll(LoggedEvent.SwitchIn(me0, 0)), data)
        assertEquals(listOf(2, 2), again.theirs.take(2).map { it.intimidated })
        // Their Incineroar's Intimidate, once logged, lowers both of mine; my Kingambit coming in after it misses it.
        val theirs = s.logAll(LoggedEvent.SwitchIn(Ref(false, 2), 0), LoggedEvent.Ability(Ref(false, 2), "intimidate"))
        assertEquals(listOf(1, 1), readSession(theirs, data).mine.take(2).map { it.intimidated })
        val later = readSession(theirs.logAll(LoggedEvent.SwitchIn(Ref(true, 2), 1)), data)
        assertEquals(listOf(1, 0), listOf(later.mine[0].intimidated, later.mine[2].intimidated))
        // Once known (a pasted sheet, an earlier game), its entry needs no log; logging it again doesn't count twice.
        val known = s.copy(oppFacts = listOf(LoggedEvent.Ability(Ref(false, 2), "intimidate")))
        val entered = known.logAll(LoggedEvent.SwitchIn(Ref(false, 2), 0))
        assertEquals(listOf(1, 1), readSession(entered, data).mine.take(2).map { it.intimidated })
        assertEquals(listOf(1, 1), readSession(entered.logAll(LoggedEvent.Ability(Ref(false, 2), "intimidate")), data).mine.take(2).map { it.intimidated })
    }

    @Test fun mirrorArmorSendsIntimidateBack() {
        val corviknight = ProFixtures.slot("corviknight", "mirrorarmor", null, Nature.IMPISH, Stats(32, 2, 32, 0, 0, 0), "bravebird")
        val s = battle().copy(slots = sixSlots(listOf(ProFixtures.garchomp, corviknight)), oppFacts = listOf(LoggedEvent.Ability(Ref(false, 2), "intimidate")))
        val read = readSession(s.logAll(LoggedEvent.SwitchIn(Ref(false, 2), 0)), data)
        assertEquals(listOf(1, 0), read.mine.take(2).map { it.intimidated })
        assertEquals(1, read.theirs[2].intimidated)
    }

    @Test fun twoDifferentMovesInOneStintMeanNotChoiceLocked() {
        val s = battle().logAll(LoggedEvent.Move(them0, "earthquake")).nextTurn().logAll(LoggedEvent.Move(them0, "earthquake"))
        assertFalse(Observation.NotChoiceLocked in readSession(s, data).observations[0])
        val two = s.nextTurn().logAll(LoggedEvent.Move(them0, "dragonclaw"))
        assertEquals(1, readSession(two, data).observations[0].count { it == Observation.NotChoiceLocked })
        // A switch starts a new stint.
        val switched = s.logAll(LoggedEvent.SwitchIn(Ref(false, 2), 0), LoggedEvent.SwitchIn(them0, 0), LoggedEvent.Move(them0, "dragonclaw"))
        assertFalse(Observation.NotChoiceLocked in readSession(switched, data).observations[0])
    }

    @Test fun aSeenItemIsTakenForTheOthersAndAMegaRulesOutOtherMegas() {
        val s = battle().logAll(LoggedEvent.Item(them0, "choicescarf"), LoggedEvent.Mega(them1, "kingambit"))
        val read = readSession(s, data)
        assertEquals(Observation.ItemSeen("choicescarf"), read.observations[0].first())
        listOf(1, 2, 3).forEach { assertTrue(Observation.ItemTaken("choicescarf") in read.observations[it]) }
        assertTrue(read.observations[0].contains(Observation.MegaElsewhere))
        assertFalse(read.observations[1].contains(Observation.MegaElsewhere))
        assertTrue(read.facts[0].itemKnown)
        assertEquals("choicescarf", read.facts[0].item)
        assertTrue(read.observations[4].isEmpty()) // empty preview slots get nothing
    }

    @Test fun hpAfterAHitBecomesDamageObservations() {
        val s = battle().logAll(
            LoggedEvent.Move(me1, "earthquake", listOf(them0, them1, me0), listOf(40, 60, null)),
            LoggedEvent.Move(them1, "kowtowcleave", listOf(me1), listOf(50)),
        )
        val read = readSession(s, data)
        val took = read.observations[0].filterIsInstance<Observation.TookHit>().single()
        assertEquals(100.0, took.before, 0.0)
        assertEquals(40.0, took.after, 0.0)
        assertTrue(took.spread)
        val dealt = read.observations[1].filterIsInstance<Observation.DealtHit>().single()
        val maxHp = read.mine[1].maxHp
        assertEquals(maxHp - 50, dealt.hpLost)
        assertEquals(maxHp, dealt.defender.hp) // the defender as it was before the hit
        assertEquals(50, read.mine[1].hp)
        assertEquals(40, read.theirs[0].hp)
        // No HP change, or a missed move, reads nothing.
        val missed = readSession(battle().logAll(LoggedEvent.Move(me1, "dragonclaw", listOf(them0), listOf(50), missed = true)), data)
        assertTrue(missed.observations[0].none { it is Observation.TookHit })
        assertEquals(100, missed.theirs[0].hp)
    }

    @Test fun fieldMovesTurnOnFieldEffectsThatRunOut() {
        var s = battle().logAll(LoggedEvent.Move(Ref(true, 1), "tailwind"))
        assertEquals(4, readSession(s, data).turnsLeft(FieldKey.MY_TAILWIND))
        assertTrue(readSession(s, data).fieldState(true).myTailwind)
        repeat(3) { s = s.nextTurn() }
        assertEquals(1, readSession(s, data).turnsLeft(FieldKey.MY_TAILWIND))
        s = s.nextTurn()
        assertFalse(readSession(s, data).fieldState(true).myTailwind)
        val tr = battle().logAll(LoggedEvent.Move(them0, "trickroom"), LoggedEvent.Move(them1, "trickroom"))
        assertFalse(readSession(tr, data).fieldState(true).trickRoom) // set while up ends it
    }

    @Test fun undoRemovesTheLastLogThenAnEmptyTurnButNeverTheLeads() {
        val s = battle().logAll(LoggedEvent.Hp(them0, 50)).nextTurn()
        assertTrue(s.canUndo)
        val a = s.undo()
        assertEquals(1, a.game.turns.size)
        val b = a.undo()
        assertEquals(100, readSession(b, data).theirs[0].hp)
        assertFalse(b.canUndo)
        assertEquals(b, b.undo())
        assertEquals(0, readSession(b, data).theirs[0].position)
    }

    @Test fun aBestOf3SetCarriesObservationsButResetsHpAndField() {
        val g1 = battle(bestOf3 = true).logAll(LoggedEvent.Item(them0, "choicescarf"), LoggedEvent.Hp(them0, 0), LoggedEvent.Move(me0, "tailwind"))
            .withGame { it.copy(result = MatchResult.WIN, note = "Scarf chomp") }
        val g2 = g1.copy(games = g1.games + GameLog(myBrought = listOf(0, 1, 2, 3), myLeads = listOf(0, 1), oppLeads = listOf(2, 3)))
        val read = readSession(g2, data)
        assertEquals(Observation.ItemSeen("choicescarf"), read.observations[0].first())
        assertEquals(100, read.theirs[0].hp)
        assertTrue(read.field.isEmpty())
        assertEquals(listOf(GameSummary(1, listOf(0, 1), listOf(0, 1), "Scarf chomp")), read.history)
        assertEquals("They led Garchomp and Kingambit", gameLine(data, g2.oppPreview, read.history.single()))
        assertEquals("choicescarf", read.facts[0].item) // "Seen in game 1" reads it
    }

    @Test fun theSessionSurvivesAJsonRoundTrip() {
        val s = battle(bestOf3 = true).logAll(
            LoggedEvent.Move(me1, "earthquake", listOf(them0, them1), listOf(40, null), crit = true), LoggedEvent.SwitchIn(Ref(true, 2), 0),
            LoggedEvent.Item(them0, null), LoggedEvent.Ability(them1, "defiant"), LoggedEvent.Mega(them1, "kingambit"),
            LoggedEvent.SetStatus(me0, app.pokihelp.core.domain.damage.Status.PARALYSIS), LoggedEvent.Stage(them0, SPE, -1), LoggedEvent.Field("weather", "RAIN"),
        ).nextTurn()
        assertEquals(s, decodeSession(encodeSession(s)))
        assertNull(decodeSession("{not json"))
    }

    @Test fun savingBuildsAValidMatchRecord() {
        val s = battle().logAll(LoggedEvent.Item(them0, "choicescarf"), LoggedEvent.Move(them0, "earthquake"), LoggedEvent.Move(me1, "dragonclaw", listOf(them0)), LoggedEvent.SwitchIn(Ref(false, 2), 1))
        val read = readSession(s, data)
        val r = matchRecordOf(s, read, mapOf(0 to SpeedRange(200, 205, 203, 0.6), 1 to SpeedRange(100, 200, 150, 0.2)), MatchResult.LOSS, " gg ", "m1", 5000)
        assertEquals(MatchSource.TRACKER, r.source)
        assertEquals(1000, r.at)
        assertEquals(listOf("incineroar", "garchomp", "kingambit", "talonflame"), r.myBrought)
        assertEquals(listOf("incineroar", "garchomp"), r.myLeads)
        assertEquals(listOf("garchomp", "kingambit"), r.oppLeads)
        assertEquals(listOf("garchomp", "kingambit", "incineroar"), r.oppBrought)
        assertEquals("gg", r.note)
        val chomp = r.reveals.single { it.speciesId == "garchomp" }
        assertEquals("choicescarf", chomp.item)
        assertEquals(listOf("earthquake"), chomp.moves)
        assertEquals(200, chomp.speedMin)
        assertTrue(r.reveals.none { it.speciesId == "kingambit" }) // nothing seen and a 100-point range is not kept
        assertNull(r.setId)
        assertEquals(app.pokihelp.core.data.pro.teamHash(mine), r.teamHash)
    }

    @Test fun pastingATeamSheetFillsSpeciesAndSeenFacts() {
        val text = """
            Garchomp @ Choice Scarf
            Ability: Rough Skin
            - Earthquake
            - Rock Slide

            Kingambit @ Black Glasses
            - Sucker Punch

            Garchomp @ Life Orb
        """.trimIndent()
        val r = pasteTheirTeam(text, data)
        assertEquals(listOf("garchomp", "kingambit", null, null, null, null), r.preview)
        assertTrue(LoggedEvent.Ability(Ref(false, 0), "roughskin") in r.facts)
        assertTrue(r.facts.none { it is LoggedEvent.Ability && it.ref.index == 1 }) // no Ability line: not seen
        assertEquals(6, r.facts.size) // 2 items, 1 ability, 3 moves
        assertTrue(r.notes.any { "Species Clause" in it })
        assertTrue(r.notes.none { "ability" in it }) // theirs is not ours to pick
    }

    @Test fun targetsFollowTheMoveTarget() {
        val actives = listOf(them0, them1, me0, me1)
        assertEquals(Aim.All(listOf(them0, them1)), aimOf(data, "rockslide", me1, actives))
        assertEquals(Aim.All(listOf(them0, them1, me0)), aimOf(data, "earthquake", me1, actives))
        assertEquals(Aim.Pick(listOf(them0, them1, me0)), aimOf(data, "dragonclaw", me1, actives))
        assertEquals(Aim.None, aimOf(data, "protect", me1, actives))
        assertEquals(Aim.All(listOf(them0)), aimOf(data, "dragonclaw", me1, listOf(them0, me1))) // one choice: no question
    }

    @Test fun everyStatusTheNumbersSkipIsSaidBesideThem() {
        fun warn(status: Status, ref: Ref = them0) = battle().log(LoggedEvent.SetStatus(ref, status)).let { statusWarnings(data, it, readSession(it, data)) }
        assertEquals(emptyList<String>(), warn(Status.PARALYSIS)) // counted
        assertEquals(listOf("Their Garchomp is asleep: these numbers assume it can move."), warn(Status.SLEEP))
        assertEquals(listOf("Their Garchomp is frozen: these numbers assume it can move."), warn(Status.FREEZE))
        assertEquals(listOf("Their Garchomp is poisoned: these numbers leave out the HP it loses each turn."), warn(Status.POISON))
        assertEquals(listOf("Their Garchomp is badly poisoned: these numbers leave out the HP it loses each turn."), warn(Status.TOXIC))
        assertEquals(listOf("Your Incineroar is burned: these numbers leave out its halved physical hits and the HP it loses each turn."), warn(Status.BURN, me0))
        // Only those out, and not once fainted.
        assertEquals(emptyList<String>(), warn(Status.SLEEP, Ref(false, 2)))
        val both = battle().logAll(LoggedEvent.SetStatus(them0, Status.SLEEP), LoggedEvent.SetStatus(me1, Status.POISON), LoggedEvent.Hp(them0, 0))
        assertEquals(1, statusWarnings(data, both, readSession(both, data)).size)
    }

    @Test fun theMegasOfferedAreTheirOwn() {
        fun ids(id: String) = megaForms(data, id).map { it.id }
        assertEquals(listOf("floettemega"), ids("floetteeternal"))
        assertEquals(listOf("meowsticfmega"), ids("meowsticf"))
        assertEquals(listOf("meowsticmmega"), ids("meowstic"))
        assertEquals(listOf("charizardmegax", "charizardmegay"), ids("charizard").sorted())
        assertEquals(listOf("tatsugiridroopymega"), ids("tatsugiridroopy"))
    }

    @Test fun n2ASheetRestoredWithoutItsHpStepGoesBackToTheMoves() {
        val all = Aim.All(listOf(them0, them1))
        assertNull(shownMove("earthquake", hitOpen = false, aim = all)) // "Earthquake on" with nothing to pick
        assertEquals("earthquake", shownMove("earthquake", hitOpen = true, aim = all))
        assertEquals("dragonclaw", shownMove("dragonclaw", hitOpen = false, aim = Aim.Pick(listOf(them0, them1))))
        assertNull(shownMove(null, hitOpen = false, aim = null))
    }

    @Test fun onlyStatusesTheGameAllowsAreOffered() {
        val every = Status.entries - Status.NONE
        assertEquals(every, statusChoices(listOf("Dragon", "Ground"), null, Status.NONE))
        assertEquals(every - Status.BURN, statusChoices(listOf("Fire", "Dark"), "intimidate", Status.NONE))
        assertEquals(every - Status.POISON - Status.TOXIC, statusChoices(listOf("Steel", "Dragon"), null, Status.NONE))
        assertEquals(every - Status.PARALYSIS, statusChoices(listOf("Dark"), "limber", Status.NONE)) // once its ability is known
        assertEquals(every, statusChoices(listOf("Fire"), null, Status.BURN)) // the one it has can always be turned off
        val s = battle().log(LoggedEvent.SetStatus(them0, Status.SLEEP))
        assertEquals(Status.SLEEP, readSession(s, data).theirs[0].status)
        assertEquals("Asleep is only noted here: the numbers don't count it.", statusNote(Status.SLEEP))
        assertNull(statusNote(Status.NONE))
    }

    @Test fun theFieldFitsOneLineOfWords() {
        assertEquals("No field effects", fieldSummary(readSession(battle(), data)))
        val s = battle().logAll(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN"), LoggedEvent.Field(FieldKey.MY_TAILWIND.key, ON)).nextTurn()
        assertEquals("Your Tailwind 3 · Sun 4 turns left", fieldSummary(readSession(s, data)).replace(NBSP, ' '))
        assertEquals("Your Tailwind 1 turn left", fieldSummary(readSession(battle().log(LoggedEvent.Field(FieldKey.MY_TAILWIND.key, ON)).nextTurn().nextTurn().nextTurn(), data)).replace(NBSP, ' '))
        assertEquals("Grassy Terrain", fieldName(FieldKey.TERRAIN, "GRASSY"))
        assertEquals("Their Aurora Veil", fieldName(FieldKey.THEIR_VEIL, ON))
        assertEquals("Trick Room", fieldName(FieldKey.TRICK_ROOM, ON))
    }

    // ---- Review fixes ----

    @Test fun i4AMegaCountsForTheWholeTurnItIsLoggedIn() {
        val zard = battle().copy(oppPreview = listOf("charizard", "kingambit", null, null, null, null))
        val s = zard.logAll(LoggedEvent.Move(them0, "heatwave"), LoggedEvent.Move(me0, "fakeout", listOf(them1)), LoggedEvent.Mega(them0, "charizardmegay"))
        val order = readSession(s, data).observations[0].filterIsInstance<Observation.Order>().single()
        assertTrue(order.state.mega)
        val before = zard.logAll(LoggedEvent.Move(them0, "heatwave"), LoggedEvent.Move(me0, "fakeout", listOf(them1))).nextTurn().log(LoggedEvent.Mega(them0, "charizardmegay"))
        assertFalse(readSession(before, data).observations[0].filterIsInstance<Observation.Order>().single().state.mega) // an earlier turn keeps the base form
        val mine = zard.logAll(LoggedEvent.Move(me0, "fakeout", listOf(them1)), LoggedEvent.Move(them0, "heatwave"), LoggedEvent.Mega(me0, "x"))
        assertTrue(readSession(mine, data).observations[0].filterIsInstance<Observation.Order>().single().mine.mega)
    }

    @Test fun i5AMegaInGame1DoesNotRuleOutMegasInGame2() {
        val g1 = battle(bestOf3 = true).copy(oppPreview = listOf("charizard", "kingambit", null, null, null, null)).log(LoggedEvent.Mega(them0, "charizardmegay"))
        assertTrue(Observation.MegaElsewhere in readSession(g1, data).observations[1])
        val g2 = readSession(g1.copy(games = g1.games + GameLog(oppLeads = listOf(0, 1))), data)
        assertFalse(Observation.MegaElsewhere in g2.observations[1])
        assertTrue(Observation.MegaEvolved("charizardmegay") in g2.observations[0]) // the stone itself was seen
    }

    @Test fun i6AUsageOnlySpeedRangeIsNeverAReveal() {
        val narrow = SpeedRange(200, 205, 203, 0.6)
        val quiet = battle().log(LoggedEvent.Move(them0, "earthquake"))
        val read = readSession(quiet, data)
        assertNull(observedSpeed(read, 0, narrow))
        val r = matchRecordOf(quiet, read, mapOf(0 to narrow, 1 to narrow, 3 to narrow), MatchResult.WIN, "", "m", 1)
        assertEquals(listOf("garchomp"), r.reveals.map { it.speciesId }) // only its move was seen
        assertNull(r.reveals.single().speedMin)
        val ordered = readSession(quiet.log(LoggedEvent.Move(me0, "fakeout", listOf(them1))), data)
        assertEquals(narrow, observedSpeed(ordered, 0, narrow))
    }

    @Test fun i7FirstTurnOutFollowsWhenItCameInNotWhatWasLogged() {
        assertTrue(readSession(battle(), data).let { firstTurnOut(it.mine[0], it.turn) })
        val t2 = battle().nextTurn() // nothing logged on turn 1
        assertFalse(readSession(t2, data).let { firstTurnOut(it.mine[0], it.turn) })
    }

    /** Fake Out must be on offer on the first turn the newcomer can act: [turn] and not the one after. */
    private fun assertFirstActs(turn: Int, s: TrackerSession, r: Ref) {
        val next = generateSequence(s) { it.nextTurn() }.first { it.game.turns.size == turn }
        fun first(x: TrackerSession) = readSession(x, data).let { firstTurnOut((if (r.mine) it.mine else it.theirs)[r.index], it.turn) }
        assertTrue(first(next))
        assertFalse(first(next.nextTurn()))
    }

    @Test fun n1AVoluntarySwitchFirstActsNextTurnWhereverItIsLogged() {
        for (r in listOf(Ref(true, 2), Ref(false, 2))) {
            val t2 = battle().nextTurn()
            assertFirstActs(3, t2.logAll(LoggedEvent.SwitchIn(r, 0), LoggedEvent.Move(them1, "kowtowcleave", listOf(me1))), r) // before the turn's moves
            assertFirstActs(3, t2.logAll(LoggedEvent.Move(them1, "kowtowcleave", listOf(me1)), LoggedEvent.SwitchIn(r, 0)), r) // after them
        }
    }

    @Test fun n1AReplacementForAFaintActsFromTheTurnAfterTheFaint() {
        for ((r, out) in listOf(Ref(true, 2) to me0, Ref(false, 2) to them0)) {
            val fainted = battle().nextTurn().log(LoggedEvent.Hp(out, 0))
            assertFirstActs(3, fainted.log(LoggedEvent.SwitchIn(r, 0)), r) // logged in the turn of the faint
            assertFirstActs(3, fainted.nextTurn().log(LoggedEvent.SwitchIn(r, 0)), r) // logged after "Next turn": it was in before turn 3
        }
    }

    @Test fun i9ABurnOnTheBenchSaysNothing() =
        assertEquals(emptyList<String>(), battle().log(LoggedEvent.SetStatus(Ref(true, 3), Status.BURN)).let { statusWarnings(data, it, readSession(it, data)) })

    @Test fun i10TheGuessesNameTheirSource() {
        val (label, line) = usageSource(MetaFixtures.usageFile(), true)!!
        assertEquals("Smogon", label)
        assertTrue(line, "Reg M-D" in line && "Nov 2026" in line)
        assertEquals("Sample", usageSource(MetaFixtures.usageFile(label = "Sample"), true)!!.first)
        assertNull(usageSource(MetaFixtures.usageFile(), false)) // no Singles data in the file
        assertNull(noUsageNote(null, true, waited = false)) // still loading: nothing is claimed
        assertTrue(noUsageNote(null, true, waited = true) != null)
        assertTrue(noUsageNote(MetaFixtures.usageFile(), false, waited = false) != null)
        assertNull(noUsageNote(MetaFixtures.usageFile(), true, waited = true))
    }

    @Test fun hpSetBeforeItsMoveStillReadsTheDamage() {
        val s = battle().logAll(LoggedEvent.Hp(them0, 56), LoggedEvent.Move(me1, "dragonclaw", listOf(them0), listOf(56)))
        val took = readSession(s, data).observations[0].filterIsInstance<Observation.TookHit>().single()
        assertEquals(100.0, took.before, 0.0)
        assertEquals(56.0, took.after, 0.0)
    }

    @Test fun aProtectedTargetKeepsItsSpeedAfterIcyWind() {
        val s = battle().log(LoggedEvent.Move(me1, "icywind", listOf(them0, them1), listOf(100, 80)))
        val read = readSession(s, data)
        assertEquals(0, read.theirs[0].spe)
        assertEquals(-1, read.theirs[1].spe)
    }

    @Test fun repeatedHpAndStageEditsAreOneLog() {
        val s = battle().logAll(LoggedEvent.Hp(them0, 99), LoggedEvent.Hp(them0, 98), LoggedEvent.Hp(them1, 98), LoggedEvent.Stage(me0, SPE, 1), LoggedEvent.Stage(me0, SPE, 2), LoggedEvent.Stage(me0, ATK, 1))
        assertEquals(listOf(LoggedEvent.Hp(them0, 98), LoggedEvent.Hp(them1, 98), LoggedEvent.Stage(me0, SPE, 2), LoggedEvent.Stage(me0, ATK, 1)), s.game.turns.last())
    }

    @Test fun aSessionWithNoGamesStillReads() {
        val read = readSession(battle().copy(games = emptyList()), data)
        assertEquals(1, read.turn)
        assertEquals(1, battle().copy(games = emptyList()).log(LoggedEvent.Hp(them0, 5)).games.size)
    }

    // ---- The HP step of a move (design 0.51: it starts at the calculated number) ----

    @Test fun hpTheUserSetIsLoggedAsSeen() {
        val start = HitEntry(me1, "dragonclaw", listOf(them0)).calculated(mapOf(them0 to 61))
        val e = start.set(them0, 56, 100)
        assertEquals(listOf<Int?>(56), e.event().hp)
        assertEquals(emptyList<Ref>(), e.event().calculatedFor)
        assertEquals("a late number never replaces the user's", 56, e.calculated(mapOf(them0 to 61)).hp[them0])
        assertEquals(listOf<Int?>(0), start.set(them0, -5, 100).event().hp)
        val took = readSession(battle().log(e.event()), data).observations[0].filterIsInstance<Observation.TookHit>().single()
        assertEquals(56.0, took.after, 0.0)
    }

    @Test fun calculatedHpMovesTheBarButTeachesNothing() {
        val e = HitEntry(me1, "dragonclaw", listOf(them0)).calculated(mapOf(them0 to 61)).event()
        assertEquals(listOf(them0), e.calculatedFor)
        val read = readSession(battle().log(e), data)
        assertEquals(61, read.theirs[0].hp)
        assertTrue(read.observations[0].none { it is Observation.TookHit })
    }

    /** Earthquake into both foes, one bar set by hand: only that one was seen in the game. */
    @Test fun aSpreadMoveKnowsWhichTargetWasSet() {
        val from = mapOf(them0 to 61, them1 to 55)
        val h = HitEntry(me1, "earthquake", listOf(them0, them1)).calculated(from).set(them1, 40, 100)
        assertEquals("the other one still follows the numbers", mapOf(them0 to 30, them1 to 40), h.calculated(mapOf(them0 to 30, them1 to 20)).hp)
        val e = h.event()
        assertEquals(listOf<Int?>(61, 40) to listOf(them0), e.hp to e.calculatedFor)
        val read = readSession(battle().log(e), data)
        assertEquals(listOf(61, 40), listOf(0, 1).map { read.theirs[it].hp })
        assertTrue(read.observations[0].none { it is Observation.TookHit })
        assertEquals(40.0, read.observations[1].filterIsInstance<Observation.TookHit>().single().after, 0.0)
    }

    @Test fun aMissOrAnUnknownNumberLogsNoHp() {
        val miss = HitEntry(me1, "dragonclaw", listOf(them0)).calculated(mapOf(them0 to 61)).copy(missed = true).event()
        assertTrue(miss.missed && miss.hp.isEmpty() && miss.calculatedFor.isEmpty())
        assertEquals(100, readSession(battle().log(miss), data).theirs[0].hp)
        val unknown = HitEntry(me1, "dragonclaw", listOf(them0)).event()
        assertEquals(listOf<Int?>(null), unknown.hp)
        assertTrue(unknown.calculatedFor.isEmpty())
    }

    @Test fun hpAfterIsTheMiddleOfTheRange() {
        assertEquals(50, hpAfter(100, 100, 45.0, 55.0))
        assertEquals(0, hpAfter(30, 100, 45.0, 55.0))
        assertEquals(100, hpAfter(200, 200, 45.0, 55.0)) // my own HP counts in points
        assertEquals(80, hpAfter(80, 100, 0.0, 0.0))
    }

    // ---- Field turns, stages and the log's entries ----

    @Test fun turnsLeftCanBeSetByHand() {
        var s = battle().log(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN", left = 8))
        assertEquals(8, readSession(s, data).turnsLeft(FieldKey.WEATHER))
        repeat(5) { s = s.nextTurn() }
        assertEquals(3, readSession(s, data).turnsLeft(FieldKey.WEATHER))
        assertEquals("SUN", readSession(s, data).fieldState(true).weather.name)
        repeat(3) { s = s.nextTurn() }
        assertTrue(readSession(s, data).field.none { it.key == FieldKey.WEATHER && readSession(s, data).turnsLeft(it.key) > 0 })
        val low = battle().logAll(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN", left = 99))
        assertEquals(FIELD_TURNS_MAX, readSession(low, data).turnsLeft(FieldKey.WEATHER))
        // Tapping + three times is one entry; without a number an effect keeps its own turns.
        val steps = battle().logAll(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN"), LoggedEvent.Field(FieldKey.WEATHER.key, "SUN", 6), LoggedEvent.Field(FieldKey.WEATHER.key, "SUN", 7))
        assertEquals(2, steps.game.turns.last().size)
        assertEquals(5, readSession(battle().log(LoggedEvent.Field(FieldKey.WEATHER.key, "SUN")), data).turnsLeft(FieldKey.WEATHER))
    }

    @Test fun allFiveStagesAreKeptUntilItLeaves() {
        val up = battle().logAll(*STAGES.mapIndexed { i, (stat, _) -> LoggedEvent.Stage(them0, stat, i + 1) }.toTypedArray())
        assertEquals(listOf(1, 2, 3, 4, 5), STAGES.map { readSession(up, data).theirs[0].stage(it.first) })
        val back = up.logAll(LoggedEvent.SwitchIn(Ref(false, 2), 0), LoggedEvent.SwitchIn(them0, 0))
        assertTrue(STAGES.all { readSession(back, data).theirs[0].stage(it.first) == 0 })
    }

    @Test fun anEarlierEntryCanBeChangedOrTakenOut() {
        val move = LoggedEvent.Move(me1, "dragonclaw", listOf(them0), listOf(40))
        val s = battle().logAll(LoggedEvent.Move(me0, "fakeout", listOf(them0), listOf(80)), move).nextTurn().log(LoggedEvent.Hp(them0, 30))
        val changed = s.changeEntry(0, 1, move.copy(hp = listOf(55)))
        assertEquals(55, readSession(changed.before(1, 0), data).theirs[0].hp)
        assertEquals(30, readSession(changed, data).theirs[0].hp) // what came after still counts
        val gone = s.changeEntry(0, 1, null)
        assertEquals(listOf(1, 1), gone.game.turns.map { it.size })
        assertEquals(80, readSession(s.before(0, 1), data).theirs[0].hp)
        assertEquals(s, s.changeEntry(5, 0, null)) // an entry that is not there
    }

    /** A battle saved by 0.51, without the new fields: it opens where it stood. */
    @Test fun aBattleSavedByAnOlderVersionStillOpens() {
        val s = battle().logAll(LoggedEvent.Move(me1, "dragonclaw", listOf(them0), listOf(40)), LoggedEvent.Field(FieldKey.WEATHER.key, "SUN"), LoggedEvent.Stage(me0, ATK, 1))
        val json = kotlinx.serialization.json.Json { encodeDefaults = true; ignoreUnknownKeys = true }
        val old = json.encodeToString(TrackerSession.serializer(), s).replace(",\"calculatedFor\":[]", "").replace(",\"left\":null", "")
        assertFalse("calculatedFor" in old || "\"left\"" in old)
        assertEquals(s, json.decodeFromString(TrackerSession.serializer(), old))
    }

    /** The text 0.51.0 itself wrote, a spread hit in it: it opens, and its HP numbers were all set by the user. */
    @Test fun aSessionOf0510StillOpensWithItsSpreadHit() {
        val text = """{"id":"s","startedAt":5,"format":"DOUBLES","teamId":null,"teamName":"Rain","oppPreview":["garchomp","kingambit",null,null,null,null],"oppFacts":[],"bestOf3":true,"setId":"x","setName":"",""" +
            """"slots":[{"speciesId":"incineroar","moves":["fakeout",null,null,null]},{"speciesId":"garchomp","moves":["earthquake",null,null,null]},{},{},{},{}],""" +
            """"games":[{"myBrought":[0,1],"myLeads":[0,1],"oppLeads":[0,1],"turns":[[{"type":"move","user":{"mine":true,"index":1},"moveId":"earthquake","targets":[{"mine":false,"index":0},{"mine":false,"index":1}],""" +
            """"hp":[60,40],"crit":false,"missed":false},{"type":"field","key":"weather","value":"SUN"}]],"note":"","result":null,"matchId":"m"}],"stage":"BATTLE"}"""
        val s = kotlinx.serialization.json.Json { ignoreUnknownKeys = true }.decodeFromString(TrackerSession.serializer(), text)
        val move = s.game.turns[0][0] as LoggedEvent.Move
        assertTrue(move.calculatedFor.isEmpty())
        val read = readSession(s, data)
        assertEquals(listOf(60, 40), listOf(0, 1).map { read.theirs[it].hp })
        assertEquals(2, listOf(0, 1).sumOf { j -> read.observations[j].count { it is Observation.TookHit } })
        assertEquals(5, read.turnsLeft(FieldKey.WEATHER))
    }

    // ---- My own items that add turns ----

    /** The lead slots of mine with [item], the ability and moves given; [foe] stands across. */
    private fun rocks(item: String?, ability: String, id: String, foe: String = "garchomp", moves: List<String?> = listOf(null, null, null, null)) = battle().let { b ->
        b.copy(slots = b.slots.toMutableList().also { it[2] = TeamSlot(id, ability, item, moves = moves) }, oppPreview = listOf(foe, "kingambit", null, null, null, null))
    }
    private fun TrackerSession.left(k: FieldKey) = readSession(this, data).turnsLeft(k)
    private val third = Ref(true, 2)

    @Test fun myRockCountsWhenMineSetTheWeather() {
        fun rain(s: TrackerSession, vararg more: LoggedEvent) = s.nextTurn().logAll(LoggedEvent.SwitchIn(third, 0), *more, LoggedEvent.Field(FieldKey.WEATHER.key, "RAIN"))
        assertEquals(8, rain(rocks("damprock", "drizzle", "pelipper")).left(FieldKey.WEATHER))
        assertEquals("the turn after", 7, rain(rocks("damprock", "drizzle", "pelipper")).nextTurn().left(FieldKey.WEATHER))
        assertEquals("another item", 5, rain(rocks("leftovers", "drizzle", "pelipper")).left(FieldKey.WEATHER))
        assertEquals("the rock is gone", 5, rain(rocks("damprock", "drizzle", "pelipper"), LoggedEvent.Item(third, seen = false, gone = true)).left(FieldKey.WEATHER))
        assertEquals("a foe out may have set it", 5, rain(rocks("damprock", "drizzle", "pelipper", foe = "pelipper")).left(FieldKey.WEATHER))
        assertEquals("not mine: it stood there already", 5, rocks("damprock", "drizzle", "pelipper").nextTurn().log(LoggedEvent.SwitchIn(third, 0)).nextTurn().log(LoggedEvent.Field(FieldKey.WEATHER.key, "RAIN")).left(FieldKey.WEATHER))
        assertEquals("another weather", 5, rocks("damprock", "drizzle", "pelipper").nextTurn().logAll(LoggedEvent.SwitchIn(third, 0), LoggedEvent.Field(FieldKey.WEATHER.key, "SUN")).left(FieldKey.WEATHER))
        assertEquals("set by hand wins", 3, rain(rocks("damprock", "drizzle", "pelipper")).log(LoggedEvent.Field(FieldKey.WEATHER.key, "RAIN", left = 3)).left(FieldKey.WEATHER))
    }

    @Test fun everyRockAndLightClayCountForMyMoves() {
        for ((item, move, k) in listOf(
            Triple("damprock", "raindance", FieldKey.WEATHER), Triple("heatrock", "sunnyday", FieldKey.WEATHER), Triple("smoothrock", "sandstorm", FieldKey.WEATHER), Triple("icyrock", "snowscape", FieldKey.WEATHER),
            Triple("lightclay", "reflect", FieldKey.MY_REFLECT), Triple("lightclay", "lightscreen", FieldKey.MY_LIGHT_SCREEN), Triple("lightclay", "auroraveil", FieldKey.MY_VEIL),
        )) {
            fun used(holds: String?) = rocks(holds, "pressure", "pelipper").nextTurn().logAll(LoggedEvent.SwitchIn(third, 0), LoggedEvent.Move(third, move)).left(k)
            assertEquals(move, 8 to 5, used(item) to used("leftovers"))
        }
        // A foe's item is not known: its effects keep the short time.
        assertEquals(5, battle().log(LoggedEvent.Move(them0, "reflect")).left(FieldKey.THEIR_REFLECT))
        assertEquals(5, battle().log(LoggedEvent.Move(them0, "raindance")).left(FieldKey.WEATHER))
    }

    @Test fun aScreenTickedByHandCountsLightClay() {
        val s = rocks("lightclay", "prankster", "grimmsnarl", moves = listOf("reflect", null, null, null))
        assertEquals("nobody out knows the move", 5, s.log(LoggedEvent.Field(FieldKey.MY_REFLECT.key, ON)).left(FieldKey.MY_REFLECT))
        assertEquals(8, s.logAll(LoggedEvent.SwitchIn(third, 0), LoggedEvent.Field(FieldKey.MY_REFLECT.key, ON)).left(FieldKey.MY_REFLECT))
    }

    // ---- What the earlier games showed ----

    /** "Seen in game 1" holds nothing the running game or a pasted team showed. */
    @Test fun earlierFactsLeaveThisGameAndThePasteOut() {
        val one = battle().copy(bestOf3 = true, oppFacts = listOf(LoggedEvent.Item(them1, "focussash")))
            .logAll(LoggedEvent.Move(them0, "earthquake"), LoggedEvent.Item(them0, "choicescarf"))
        val two = one.copy(games = one.games + GameLog(myLeads = listOf(0, 1), oppLeads = listOf(0, 1)))
            .logAll(LoggedEvent.Move(them0, "dragonclaw"), LoggedEvent.Ability(them0, "roughskin"), LoggedEvent.Move(them1, "suckerpunch"), LoggedEvent.Move(me0, "fakeout", listOf(them1)))
        val read = readSession(two, data)
        assertEquals(SeenFacts("choicescarf", true, null, listOf("earthquake")), read.earlier[0])
        assertEquals(SeenFacts(), read.earlier[1])
        assertEquals(listOf("earthquake", "dragonclaw"), read.facts[0].moves)
        assertTrue("this game's order", read.speedEvidence[1])
        assertFalse(read.earlierSpeedSeen(1))
        assertEquals(emptyList<SeenFacts>(), readSession(one, data).earlier.filter { it != SeenFacts() })
    }

    // ---- Their team from a paste ----

    @Test fun aListOfNamesFillsTheirSix() {
        assertEquals(listOf("garchomp", "kingambit", "incineroar", null, null, null), readTheirTeam("Garchomp, kingambit / Incineroar", data).preview)
        assertEquals(listOf("garchomp", "kingambit", null, null, null, null), readTheirTeam("1. Garchomp\n2) Kingambit\n\nzzzz", data).preview)
        assertTrue(readTheirTeam("no such thing", data).preview.all { it == null })
        assertEquals("a second of the same Pokémon is skipped", 1, readTheirTeam("Garchomp, Garchomp", data).preview.count { it != null })
        val sheet = readTheirTeam("Garchomp @ Choice Scarf\nAbility: Rough Skin\n- Earthquake", data)
        assertEquals(3, sheet.facts.size)
    }

    @Test fun aPasteInTheBattleKeepsTheLogAndFillsEmptyPlaces() {
        val s = battle().log(LoggedEvent.Move(them1, "kowtowcleave", listOf(me1), listOf(50)))
        val r = pasteTheirTeam("Kingambit @ Black Glasses\n- Sucker Punch\n\nTalonflame @ Sharp Beak\n- Brave Bird", data)
        val now = withPasted(s, r, data)
        assertEquals(listOf("garchomp", "kingambit", "incineroar", "charizard", "talonflame", null), now.oppPreview)
        assertEquals(s.games, now.games)
        val read = readSession(now, data)
        assertEquals("blackglasses", read.facts[1].item)
        assertEquals("sharpbeak", read.facts[4].item)
        assertTrue("suckerpunch" in read.facts[1].moves && "kowtowcleave" in read.facts[1].moves)
        assertEquals("the same paste twice adds nothing", now, withPasted(now, r, data))
    }
}
