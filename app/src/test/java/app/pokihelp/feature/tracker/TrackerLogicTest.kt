package app.pokihelp.feature.tracker

import app.pokihelp.core.designsystem.Confidence
import app.pokihelp.core.data.BattleFormat
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.pro.MatchResult
import app.pokihelp.core.data.pro.MatchSource
import app.pokihelp.core.domain.damage.Status
import app.pokihelp.core.domain.pro.LiveHit
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.ProFixtures
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.infer.DefaultSetInference
import app.pokihelp.core.domain.pro.itemShares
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
        assertEquals("Garchomp: Choice Scarf · Speed 200-205", factLine(data, "garchomp", read.facts[0], SpeedRange(200, 205, 203, 0.5)))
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

    @Test fun guessWordsAndPercents() {
        assertEquals("46% (maybe)", guess(0.46))
        assertEquals("<1%", pct(0.001))
        assertEquals("0%", pct(0.0))
        assertEquals("100%", pct(1.0))
        assertEquals("very likely", sureWord(0.95))
        assertEquals("90% (very likely)", guess(0.8996)) // the word follows the percent shown
        assertEquals("85% (very likely)", guess(0.849))
        assertEquals("84% (likely)", guess(0.844))
        assertEquals("35% (maybe)", guess(0.35))
        assertEquals("30% (unlikely)", guess(0.2999))
        assertEquals("unlikely", sureWord(0.1))
    }

    @Test fun noGuessContradictsItsPercent() {
        // A low share that is still the top guess is "unsure", never "unlikely".
        assertEquals("22% unsure", topGuessText(0.22))
        assertEquals("42% maybe", topGuessText(0.42))
        assertEquals("63-112", speedRangeText(SpeedRange(63, 112, 70, 0.22)))
        assertEquals("Top guess 70: 22% unsure", speedNote(SpeedRange(63, 112, 70, 0.22)))
        assertEquals("70", speedRangeText(SpeedRange(70, 70, 70, 1.0)))
        assertEquals("100% very likely", speedNote(SpeedRange(70, 70, 70, 1.0)))
    }

    @Test fun whoMovesFirstIsNamedFromTheLikelierSide() {
        assertEquals(FirstRead("You first", "100%", Confidence.VERY_LIKELY), firstRead(0.0))
        assertEquals(FirstRead("Foe first", "92%", Confidence.VERY_LIKELY), firstRead(0.92))
        assertEquals(FirstRead("Foe first", "64%", Confidence.LIKELY), firstRead(0.64))
        assertEquals(FirstRead("Even", "50%", null), firstRead(0.5)) // "Even 50% maybe" says nothing
        assertEquals(FirstRead("You first", "51%", Confidence.MAYBE), firstRead(0.49))
    }

    @Test fun damageKeepsTheWiderRangeInSight() {
        assertEquals("43-51%+", damageText(LiveHit("moonblast", 43.0, 51.0, 40.0, 61.0, 0.0, 1.0)))
        assertEquals("70-83%", damageText(LiveHit("flareblitz", 70.0, 83.0, 70.0, 83.2, 0.0, 1.0)))
        assertEquals("You hit with Moonblast: 43 to 51%, up to 61% with other sets, KO 46% this hit.", hitSpoken(data, "You hit", LiveHit("moonblast", 43.0, 51.0, 40.0, 61.0, 0.46, 1.0)))
        assertEquals("They hit: no damaging move known.", hitSpoken(data, "They hit", null))
    }

    @Test fun aHitThatWontKoSaysHowManyItTakes() {
        fun hit(few: Int, many: Int, ko: Double = 0.0, share: Double = 1.0) = LiveHit("moonblast", 43.0, 51.0, 43.0, 51.0, ko, 1.0, share, few, many)
        assertNull(koText(hit(2, 3)))
        assertNull(koText(hit(2, 2, ko = 0.04))) // a sliver doesn't hide the useful answer
        assertEquals("KO 5%", koText(hit(1, 2, ko = 0.05)))
        assertEquals("KO 100%", koText(hit(1, 1, ko = 1.0)))
        assertEquals("KO likely", koText(hit(1, 1, ko = 1.0, share = 0.22)))
        assertEquals("KO >90%", koText(hit(1, 1, ko = 1.0, share = 0.93)))
        assertEquals("1 hit", hitsText(hit(1, 1)))
        assertEquals("2 hits", hitsText(hit(2, 2)))
        assertEquals("2-3 hits", hitsText(hit(2, 3)))
        assertEquals("3+ hits", hitsText(hit(3, 5)))
        assertEquals("5+ hits", hitsText(hit(5, 5)))
        assertEquals("They hit with Moonblast: 43 to 51%, KO in 2 hits, charges first.", hitSpoken(data, "They hit", hit(2, 2).copy(charges = true)))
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

    @Test fun n1AChipThenTypingLogsWhatTheFieldShows() {
        val chip = HitEntry(me1, "dragonclaw", listOf(them0)).set(them0, 50, 100)
        assertEquals(listOf(5), chip.type(them0, 5).event().hp) // typed over the chip
        assertEquals(50, chip.type(them0, 5).hp[them0]) // the field still shows the chip while typing
        assertEquals(listOf(50), chip.type(them0, 5).type(them0, null).event().hp) // emptied: the chip stays chosen
        val left = chip.type(them0, 7).commit(them0) // the field loses focus
        assertEquals(7, left.hp[them0])
        assertEquals(emptyMap<Ref, Int>(), left.typed)
        assertEquals(listOf(7), left.event().hp)
    }

    @Test fun n2ASheetRestoredWithoutItsHpStepGoesBackToTheMoves() {
        val all = Aim.All(listOf(them0, them1))
        assertNull(shownMove("earthquake", hitOpen = false, aim = all)) // "Earthquake on" with nothing to pick
        assertEquals("earthquake", shownMove("earthquake", hitOpen = true, aim = all))
        assertEquals("dragonclaw", shownMove("dragonclaw", hitOpen = false, aim = Aim.Pick(listOf(them0, them1))))
        assertNull(shownMove(null, hitOpen = false, aim = null))
    }

    @Test fun aClearedHpInTheMoveSheetLogsNothing() {
        var h = HitEntry(me1, "dragonclaw", listOf(them0))
        for (v in listOf(10, 1)) h = h.type(them0, v)
        assertNull(h.hp[them0]) // typed digits wait
        assertEquals(listOf(null), h.type(them0, null).event().hp)
        assertEquals(listOf(45), h.type(them0, 45).event().hp)
        assertEquals(46, h.type(them0, 45).step(them0, 1, 100, 100).hp[them0])
        assertEquals(listOf(75), h.type(them0, 4).set(them0, 75, 100).event().hp) // a chip replaces it
        assertEquals(listOf(100), h.type(them0, 100).event().hp)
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

    @Test fun theItemShownIsSeenGoneOrAGuess() {
        val b = DefaultSetInference(data, ProFixtures.usage).prior("garchomp")
        val top = b.itemShares().first()
        assertEquals(ItemRead(top.value, guessItemName(data, top.value), topGuessText(top.p), guessed = true, sure = top.p), itemRead(data, b, SeenFacts()))
        assertEquals(ItemRead("choicescarf", "Choice Scarf", "seen"), itemRead(data, b, SeenFacts("choicescarf", itemKnown = true)))
        assertEquals(ItemRead("choicescarf", "Choice Scarf", "gone now"), itemRead(data, b, SeenFacts("choicescarf", itemKnown = true), gone = true))
        assertEquals(ItemRead(null, "No item", "seen"), itemRead(data, b, SeenFacts(null, itemKnown = true)))
        assertEquals(ItemRead(null, "Item gone", "not seen"), itemRead(data, b, SeenFacts(), gone = true))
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

    @Test fun c1ExactHpAfterAHitIsLoggedAsEntered() {
        var e = HitEntry(me1, "dragonclaw", listOf(them0)).set(them0, 50, 100) // a chip only chooses
        repeat(6) { e = e.step(them0, 1, now = 100, max = 100) }
        assertEquals(listOf<Int?>(56), e.event().hp)
        assertEquals(listOf<Int?>(37), e.set(them0, 37, 100).event().hp) // typed
        assertEquals(listOf<Int?>(99), HitEntry(me1, "dragonclaw", listOf(them0)).step(them0, -1, now = 100, max = 100).event().hp)
        assertEquals(listOf<Int?>(null), HitEntry(me1, "dragonclaw", listOf(them0)).event().hp) // not seen: no damage read
        assertTrue(e.event(missed = true).let { it.missed && it.hp.isEmpty() })
        val took = readSession(battle().log(e.event()), data).observations[0].filterIsInstance<Observation.TookHit>().single()
        assertEquals(56.0, took.after, 0.0)
    }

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
}
