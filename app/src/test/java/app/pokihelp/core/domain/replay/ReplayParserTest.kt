package app.pokihelp.core.domain.replay

import app.pokihelp.RealData
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.damage.Weather
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.management.ManagementFactory

class ReplayParserTest {
    private val data = RealData.data
    /** A hand-written Reg M-D doubles battle (made-up teams and turns, players "Alice" / "Bob"): no real replay. */
    private val json = File("src/test/resources/replay/synthetic_doubles.json").readText()
    private fun review(side: Int? = 0) = parseReplay(json, data, side)!!
    private fun mon(r: ReplayReview, side: Int, id: String) = r.mons.single { it.side == side && it.speciesId == id }

    private fun withLog(log: String, formatId: String = "gen9championsvgc2026regmd", players: List<String> = listOf("Alice", "Bob")): String {
        val o = Json.parseToJsonElement(json).jsonObject.toMutableMap()
        o["log"] = JsonPrimitive(log); o["formatid"] = JsonPrimitive(formatId)
        o["players"] = kotlinx.serialization.json.JsonArray(players.map(::JsonPrimitive))
        return JsonObject(o).toString()
    }
    private val head = """
        |gametype|doubles
        |poke|p1|Garchomp, L50|
        |poke|p2|Kingambit, L50|
        |start
        |switch|p1a: Garchomp|Garchomp, L50|100/100
        |switch|p2a: Kingambit|Kingambit, L50|100/100
    """.trimIndent()

    @Test fun headerFieldsComeFromTheJsonAndTheLog() {
        val r = review(null)
        assertEquals("gen9championsvgc2026regmd-1000000001", r.id)
        assertEquals("gen9championsvgc2026regmd", r.formatId)
        assertEquals(listOf("Alice", "Bob"), r.players)
        assertNull(r.rating) // the fixture has no rating
        assertEquals(listOf(null, null), r.ratingsAfter)
        assertEquals(1_800_000_300L, r.uploadedAt)
        assertEquals(1_800_000_000L, r.startedAt) // the first |t:| line
        assertTrue(r.doubles); assertFalse(r.notChampions); assertFalse(r.openSheets)
        assertEquals(0, r.winner)
    }

    @Test fun ratingLinesGiveEachSidesRatingAfter() {
        val log = "|raw|Alice's rating: 1500 &rarr; <strong>1520</strong><br />(+20 for winning)\n" +
            "|raw|Bob's rating: 1400 &rarr; <strong>1380</strong><br />(-20 for losing)\n|raw|<b>Mallory's rating: 1 &rarr; <strong>9</strong>"
        assertEquals(listOf(1520, 1380), parseReplay(withLog(log), data)!!.ratingsAfter)
    }

    @Test fun teamsBroughtAndLeads() {
        val r = review()
        assertEquals(listOf("whimsicott", "charizard", "incineroar", "rillaboom", "garchomp", "kingambit"), r.mons.filter { it.side == 0 }.map { it.speciesId })
        assertEquals(listOf("pelipper", "talonflame", "indeedeef", "hatterene", "sneasler", "kingambit"), r.mons.filter { it.side == 1 }.map { it.speciesId })
        assertEquals(setOf("whimsicott", "charizard", "rillaboom", "incineroar"), r.mons.filter { it.side == 0 && it.brought }.mapNotNull { it.speciesId }.toSet())
        assertEquals(setOf("pelipper", "sneasler", "hatterene", "kingambit"), r.mons.filter { it.side == 1 && it.brought }.mapNotNull { it.speciesId }.toSet())
        assertEquals(setOf("whimsicott", "charizard"), r.mons.filter { it.side == 0 && it.led }.mapNotNull { it.speciesId }.toSet())
        assertEquals(setOf("pelipper", "sneasler"), r.mons.filter { it.side == 1 && it.led }.mapNotNull { it.speciesId }.toSet())
    }

    @Test fun movesItemsAbilitiesMegaAndFaints() {
        val r = review()
        val zard = mon(r, 0, "charizard")
        assertEquals("charizardmegay", zard.megaForm); assertEquals("charizarditey", zard.item)
        assertNull("a Mega's own ability (Drought) says nothing about the set", zard.ability)
        assertEquals(listOf("heatwave"), zard.moves); assertTrue(zard.fainted)
        assertEquals("drizzle", mon(r, 1, "pelipper").ability)
        assertEquals("grassysurge", mon(r, 0, "rillaboom").ability)
        assertEquals("intimidate", mon(r, 0, "incineroar").ability)
        val gambit = mon(r, 1, "kingambit")
        assertEquals("airballoon", gambit.item); assertTrue(gambit.itemGone); assertEquals("defiant", gambit.ability)
        assertEquals(listOf("suckerpunch", "knockoff", "kowtowcleave"), gambit.moves)
        val rilla = mon(r, 0, "rillaboom")
        assertEquals("sitrusberry", rilla.item); assertTrue(rilla.itemGone) // knocked off: still its own item
        assertNull("an item got by Trick isn't the set's own", mon(r, 0, "whimsicott").item)
        assertNull(mon(r, 1, "hatterene").item)
        assertEquals(listOf("tailwind", "encore", "protect", "moonblast"), mon(r, 0, "whimsicott").moves)
        assertEquals(listOf("dazzlinggleam", "trick", "trickroom"), mon(r, 1, "hatterene").moves)
        assertFalse(mon(r, 0, "incineroar").fainted)
        assertEquals(1.0, mon(r, 0, "incineroar").hpEnd, 0.01)
        assertTrue(r.mons.filter { it.side == 1 && it.brought }.all { it.fainted })
        assertFalse(r.mons.any { !it.brought && it.led })
    }

    @Test fun turnsHoldTheEventsInOrder() {
        val r = review()
        assertEquals(9, r.turns.size) // Start + 8 turns
        val start = r.turns[0].map { it.text }
        assertEquals(listOf("You sent in Whimsicott", "You sent in Charizard", "They sent in Pelipper", "They sent in Sneasler", "Rain started"), start)
        val t1 = r.turns[1].map { it.text }
        assertTrue(t1.toString(), t1.containsAll(listOf("Charizard Mega Evolved", "Sun started", "Sneasler used Fake Out on Mega Charizard Y (-9%)",
            "Mega Charizard Y flinched", "Whimsicott used Tailwind", "Tailwind started on your side", "Pelipper used Hurricane on Whimsicott (missed)")))
        assertTrue(t1.indexOf("Sneasler used Fake Out on Mega Charizard Y (-9%)") < t1.indexOf("Mega Charizard Y flinched"))
        assertTrue(r.turns[1].any { it.kind == EventKind.MISS })
        assertTrue(r.turns[2].any { it.kind == EventKind.CRIT })
        val t2 = r.turns[2].map { it.text }
        assertTrue(t2.indexOf("Mega Charizard Y used Heat Wave: Sneasler fainted, Pelipper -30%") < t2.indexOf("Sneasler fainted"))
    }

    @Test fun spreadMovesListEveryTargetAndProtect() {
        assertTrue(review().turns[3].any { it.text == "Hatterene used Dazzling Gleam: Whimsicott protected, Mega Charizard Y -20%" })
    }

    @Test fun trickAndKnockOffAreWordedForWhatHappened() {
        val t4 = review().turns[4].map { it.text }
        assertTrue(t4.toString(), "Whimsicott got Choice Scarf from Trick" in t4)
        assertTrue(t4.toString(), "Hatterene got Focus Sash from Trick" in t4)
        assertTrue(t4.none { "was revealed" in it })
        val t5 = review().turns[5].map { it.text }
        assertTrue(t5.toString(), "Rillaboom's Sitrus Berry was knocked off" in t5)
        assertTrue(t5.toString(), "Their Kingambit's Air Balloon popped" in t5)
        assertTrue(t5.toString(), "The weather cleared" in t5)
        assertTrue(review().turns[3].any { it.text == "Their Kingambit's Air Balloon was revealed" })
    }

    @Test fun keyMomentsIncludeKosBigHitsMegaFieldProtectTurningPointAndResult() {
        val m = review().moments
        val texts = m.map { it.text }
        fun tone(t: String) = m.first { it.text == t }.tone
        assertEquals(Tone.GOOD, tone("Turn 2: Mega Charizard Y's Heat Wave KO'd Sneasler"))
        assertEquals(Tone.GOOD, tone("Turn 2: Mega Charizard Y's Heat Wave landed a critical hit on Sneasler"))
        assertEquals(Tone.GOOD, tone("Turn 1: Pelipper's Hurricane missed Whimsicott"))
        assertEquals(Tone.BAD, tone("Turn 2: Pelipper's Hurricane took 51% from Mega Charizard Y"))
        assertEquals(Tone.BAD, tone("Turn 4: Their Kingambit's Sucker Punch KO'd Mega Charizard Y"))
        assertEquals(Tone.BAD, tone("Turn 7: Their Kingambit's Kowtow Cleave took 65% from Incineroar"))
        assertEquals(Tone.GOOD, tone("Turn 8: Incineroar's Flare Blitz KO'd their Kingambit"))
        assertEquals(Tone.GOOD, tone("Turn 3: Whimsicott's Protect blocked Dazzling Gleam"))
        assertEquals(Tone.GOOD, tone("Turn 1: Tailwind on your side"))
        for (t in listOf("Start: Rain started", "Turn 1: Sun started", "Turn 1: Charizard Mega Evolved", "Turn 4: Grassy Terrain started", "Turn 5: Trick Room started")) {
            assertTrue(texts.toString(), t in texts)
        }
        assertTrue(texts.toString(), "Turn 8: turning point. You took the lead for good" in texts)
        assertEquals(KeyMoment(8, "Result: You won 1-0", Tone.GOOD), m.last())
        assertEquals(m.map { it.turn }, m.map { it.turn }.sorted())
    }

    @Test fun theOtherSideSeesTheSameBattleFromItsChair() {
        val m = review(1).moments
        assertEquals(KeyMoment(8, "Result: You lost 0-1", Tone.BAD), m.last())
        assertEquals(Tone.BAD, m.first { "turning point" in it.text }.tone)
        val noSide = review(null)
        assertEquals("Result: Alice won 1-0", noSide.moments.last().text)
        assertTrue(noSide.moments.all { it.tone == Tone.INFO })
        assertTrue(noSide.turns[3].any { it.text == "Kingambit (Side 2)'s Air Balloon was revealed" })
    }

    @Test fun speedFactsSkipPriorityPranksterTrickRoomAndTurnsWithASpeedChange() {
        val facts = review().speedFacts
        assertEquals(facts.toString(), listOf(2, 3, 4, 5), facts.map { it.turn })
        assertEquals(SpeedFact(2, "Mega Charizard Y (my Tailwind)", "Pelipper", "Sun"), facts[0]) // Whimsicott's Encore may be Prankster
        assertEquals(SpeedFact(3, "Mega Charizard Y (my Tailwind)", "Hatterene", "Sun"), facts[1]) // Protect (+4) is not paired
        assertEquals(SpeedFact(4, "Whimsicott (my Tailwind)", "Hatterene", "Sun"), facts[2]) // Sucker Punch (+1) is not paired
        assertEquals(SpeedFact(5, "Whimsicott", "Their Kingambit", "Sun"), facts[3]) // Grassy Glide is +1 in Grassy Terrain; Trick Room is -7
        assertTrue(facts.none { it.turn == 1 }) // Drought changed the weather before anyone moved
        assertTrue(facts.none { it.turn >= 6 }) // Trick Room
        assertTrue(review(null).orders.isEmpty())
    }

    @Test fun speedFactsKeepTheFieldAsItWasWhenTheMovesHappened() {
        val r = review()
        assertEquals(4, r.orders.size)
        val t4 = r.orders.single { it.turn == 4 }
        assertTrue("Tailwind ended in turn 4's upkeep, after the moves", t4.field.myTailwind)
        assertEquals(Weather.SUN, t4.field.weather)
        val t5 = r.orders.single { it.turn == 5 }
        assertFalse(t5.field.myTailwind)
        assertEquals(Weather.SUN, t5.field.weather) // the Sun cleared in turn 5's upkeep
        assertEquals("whimsicott", r.mons[t5.mine].speciesId)
        assertEquals("kingambit", r.mons[t5.theirs].speciesId)
        assertFalse(t5.theyFirst)
    }

    @Test fun trickRoomTurnsGiveNoSpeedFacts() {
        val log = "$head\n" + """
            |turn|1
            |move|p1a: Garchomp|Dragon Claw|p2a: Kingambit
            |-damage|p2a: Kingambit|80/100
            |move|p2a: Kingambit|Iron Head|p1a: Garchomp
            |-damage|p1a: Garchomp|70/100
            |turn|2
            |-fieldstart|move: Trick Room|[of] p2a: Kingambit
            |move|p1a: Garchomp|Dragon Claw|p2a: Kingambit
            |-damage|p2a: Kingambit|60/100
            |move|p2a: Kingambit|Iron Head|p1a: Garchomp
            |-damage|p1a: Garchomp|40/100
            |turn|3
            |move|p2a: Kingambit|Iron Head|p1a: Garchomp
            |-damage|p1a: Garchomp|10/100
            |move|p1a: Garchomp|Dragon Claw|p2a: Kingambit
            |-damage|p2a: Kingambit|40/100
            |win|Alice
        """.trimIndent()
        val r = parseReplay(withLog(log), data, 0)!!
        assertEquals(listOf(1), r.speedFacts.map { it.turn })
        assertTrue(r.moments.any { it.text == "Turn 2: Trick Room started" })
    }

    @Test fun theScoreCountsTheNumberBroughtNotTheWholeTeam() {
        val log = "|teampreview|4\n|teamsize|p1|6\n|teamsize|p2|6\n$head\n|turn|1\n|move|p1a: Garchomp|Dragon Claw|p2a: Kingambit\n|-damage|p2a: Kingambit|0 fnt\n|faint|p2a: Kingambit\n|-message|Bob forfeited.\n|win|Alice"
        val r = parseReplay(withLog(log), data, 0)!!
        assertEquals("Result: They forfeited. You won", r.moments.last().text)
        val plain = parseReplay(withLog(log.replace("|-message|Bob forfeited.\n", "")), data, 0)!!
        assertEquals("Result: You won 4-3", plain.moments.last().text)
    }

    @Test fun symbolOnlyNamesAndPlaceholdersStillFindTheWinner() {
        val log = "$head\n|turn|1\n|win|~~"
        assertEquals(1, parseReplay(withLog(log, players = listOf("Alice", "~~")), data)!!.winner)
        assertNull(parseReplay(withLog(log, players = listOf("Alice", "Bob")), data)!!.winner)
        assertEquals(listOf("Side 1", "Side 2"), parseReplay(withLog(log, players = emptyList()), data)!!.players)
    }

    @Test fun openTeamSheetsFillTheSets() {
        val log = """
            |gametype|doubles
            |poke|p1|Sneasler, L50, F|
            |poke|p2|Garchomp, L50, F|
            |showteam|p1|Sneasler||WhiteHerb|Unburden|FakeOut,CloseCombat,DireClaw,Protect|Adamant||F|||50|]Bogus||Leftovers|Pressure|Tackle|||||||
            |showteam|p2|Chompy|Garchomp|ChoiceScarf|RoughSkin|Earthquake,RockSlide,NotAMove|Jolly||F|||50|
            |start
            |switch|p1a: Sneasler|Sneasler, L50, F|100/100
            |switch|p2a: Chompy|Garchomp, L50, F|100/100
            |turn|1
            |move|p2a: Chompy|Earthquake|p1a: Sneasler|[spread] p1a
            |-damage|p1a: Sneasler|0 fnt
            |faint|p1a: Sneasler
            |win|Bob
        """.trimIndent()
        val r = parseReplay(withLog(log), data, 0)!!
        assertTrue(r.openSheets)
        val sneasler = mon(r, 0, "sneasler")
        assertTrue(sneasler.fromSheet)
        assertEquals("whiteherb", sneasler.item); assertEquals("unburden", sneasler.ability)
        assertEquals(listOf("fakeout", "closecombat", "direclaw", "protect"), sneasler.moves)
        val chomp = mon(r, 1, "garchomp")
        assertEquals(listOf("earthquake", "rockslide"), chomp.moves) // unknown ids dropped
        assertEquals("choicescarf", chomp.item)
        assertEquals(2, r.mons.size) // the bogus sheet entry matched no previewed Pokémon
        assertEquals(1, r.winner)
    }

    @Test fun packedTeamsParseFieldByField() {
        val sets = parsePackedTeam("Sneasler||WhiteHerb|Unburden|FakeOut,CloseCombat,DireClaw,Protect|Adamant||F|||50|]Nick|Garchomp|LifeOrb|RoughSkin|Earthquake|Jolly||||||")
        assertEquals(PackedSet("Sneasler", "sneasler", "whiteherb", "unburden", listOf("fakeout", "closecombat", "direclaw", "protect")), sets[0])
        assertEquals("garchomp", sets[1].species)
        assertTrue(parsePackedTeam("x|y").isEmpty())
        assertEquals(6, parsePackedTeam((1..9).joinToString("]") { "M$it||||Tackle|||||||" }).size)
    }

    @Test fun forfeitsTiesAndOtherFormats() {
        val base = head.replace("|gametype|doubles", "|gametype|singles") + "\n|turn|1"
        val ff = parseReplay(withLog("$base\n|-message|Bob forfeited.\n|win|Alice", "gen9ou"), data, 0)!!
        assertTrue(ff.notChampions); assertFalse(ff.doubles); assertTrue(ff.forfeit)
        assertEquals("Result: They forfeited. You won", ff.moments.last().text)
        assertTrue(ff.turns[1].any { it.text == "They forfeited." })
        val tie = parseReplay(withLog("$base\n|tie"), data, 0)!!
        assertNull(tie.winner); assertTrue(tie.tie)
        assertEquals("Result: a tie", tie.moments.last().text)
    }

    @Test fun hostileOrBrokenInputIsRefusedOrCleaned() {
        assertNull(parseReplay("not json", data))
        assertNull(parseReplay("[]", data))
        assertNull(parseReplay("""{"id":"../../etc","log":"|start"}""", data))
        assertNull(parseReplay("""{"id":"gen9ou-1"}""", data))
        val evil = buildJsonObject {
            put("id", "gen9ou-12"); put("rating", "999999"); put("uploadtime", -5); put("formatid", "<script>")
            putJsonArray("players") { add("‮evilNameThatIsWayTooLongForShowdown"); add("b\u0000ob") }
            put("log", "|switch|p9a: X|Garchomp|100/100\n|move|p1a: Nobody|Tackle|\n|-damage|p1a|abc\n|turn|x\n|poke|p1|NotAPokemon, L50|\n|start\n|switch|p1a: Q|NotAPokemon, L50|NaN/100")
        }.toString()
        val r = parseReplay(evil, data)!!
        assertEquals(listOf("evilNameThatIsWayT", "bob"), r.players)
        assertNull(r.rating)
        assertEquals(0L, r.uploadedAt)
        assertEquals("gen9ou", r.formatId)
        assertNull(r.mons.single().speciesId)
        assertTrue(r.mons.single().brought)
        assertNotNull(parseReplay(withLog("|turn|1\n".repeat(5000)), data)) // turn cap, no crash
    }

    @Test fun floodsAreCappedAndStayFast() {
        // No |turn| after turn 1, 20,000 alternating moves of one priority, and 40 made-up Pokémon switching in.
        val flood = StringBuilder("$head\n|turn|1\n")
        repeat(40) { flood.append("|switch|p2b: Fake$it|NotAPokemon$it, L50|100/100\n") }
        repeat(10_000) { flood.append("|move|p1a: Garchomp|Dragon Claw|p2a: Kingambit\n|move|p2a: Kingambit|Iron Head|p1a: Garchomp\n") }
        flood.append("|win|Alice")
        val bean = ManagementFactory.getThreadMXBean()
        val t0 = bean.currentThreadCpuTime
        val r = parseReplay(withLog(flood.toString()), data, 0)!!
        val ms = (bean.currentThreadCpuTime - t0) / 1_000_000
        assertTrue(r.mons.size <= 12)
        assertTrue(r.speedFacts.size <= 200)
        assertTrue(r.orders.size <= 200)
        assertTrue(r.turns.sumOf { it.size } <= 2_000)
        assertTrue(r.moments.size <= 302)
        assertTrue("flood took $ms ms of CPU", ms < 3_000)
    }

    @Test fun threeHundredTurnsParseFast() {
        val log = (Json.parseToJsonElement(json).jsonObject["log"] as JsonPrimitive).content
        val start = log.substringBefore("|turn|1")
        val turn = """
            |turn|N
            |move|p1a: Whimsicott|Moonblast|p2a: Pelipper
            |-damage|p2a: Pelipper|90/100
            |move|p2a: Pelipper|Hurricane|p1a: Whimsicott
            |-damage|p1a: Whimsicott|90/100
            |move|p1b: Charizard|Heat Wave|p2b: Sneasler|[spread] p2a,p2b
            |-damage|p2b: Sneasler|90/100
            |-heal|p2b: Sneasler|100/100|[from] item: Leftovers
            |-heal|p1a: Whimsicott|100/100|[from] Grassy Terrain
            |-heal|p2a: Pelipper|100/100|[from] Grassy Terrain
            |upkeep
        """.trimIndent()
        val long = withLog(start + (1..300).joinToString("\n") { turn.replace("|turn|N", "|turn|$it") })
        val bean = ManagementFactory.getThreadMXBean()
        repeat(3) { parseReplay(long, data, 0) } // warm-up
        val best = (1..3).minOf {
            val t0 = bean.currentThreadCpuTime
            val r = parseReplay(long, data, 0)!!
            assertEquals(301, r.turns.size)
            (bean.currentThreadCpuTime - t0) / 1_000_000
        }
        assertTrue("300 turns took $best ms of CPU", best < 600) // spec JVM limit 150 ms; slack for CI
    }
}
