package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.reviewTeam1
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamScorerTest {
    private val b = brain()
    private fun part(s: TeamScore, p: Part) = s.parts.first { it.part == p }

    /** Speed control's sources alone: what a Taunt on the setter costs (Plan B, PlanBTest) is added back. */
    private fun sources(s: TeamScore) = part(s, Part.SPEED_CONTROL).let { p -> p.points - p.reasons.filter { it.key.startsWith("planb:") }.sumOf { it.points } }

    /** Meta threats as the scorer reads it: rank-weighted answer level, times 1 until a threat beats over a third of the team. */
    private fun threatPoints(max: Double, n: Int, cells: List<DoubleArray>): Double {
        val t = b.threats.size
        fun pressure(beaten: Int): Double {
            val free = Math.ceil(n / 3.0).toInt()
            return if (beaten <= free || n <= free) 1.0 else (1.0 - (beaten - free).toDouble() / (n - free)).coerceIn(0.0, 1.0)
        }
        val sum = (0 until t).sumOf { k -> threatWeight(k) * answerLevel(cells.sumOf { it[k] }) * pressure(cells.count { it[k] == 0.0 }) }
        return max * sum / (0 until t).sumOf { threatWeight(it) }
    }

    @Test fun typeBalanceThreeGroundWeakAndOneLevitate() {
        val s = b.score(six(mon("incineroar"), mon("kingambit"), mon("archaludon"), mon("rotomwash")))
        val ground = part(s, Part.TYPE_BALANCE).reasons.first { it.key.startsWith("weak:Ground") }
        // weak 3, answers 1 (Levitate): net 2, plus 1 for three weak members.
        assertEquals("weak:Ground:3.0", ground.key)
        assertEquals("Ground: 3 weak, 1 immune (Levitate)", ground.text)
        // Weights 2026-12-26: a type costs in full only when 3 or more top threats carry it (0.4 of it with none).
        val tb = part(s, Part.TYPE_BALANCE)
        assertTrue(ground.points < 0.0 && ground.points >= -tb.max / TYPE_POINTS * 3 - 1e-9)
        assertEquals(Tone.BAD, ground.tone)
        assertEquals(maxOf(0.0, tb.max + tb.reasons.sumOf { it.points }), tb.points, 1e-9)
    }

    @Test fun typeBalanceAndCoverageOfALoneGarchomp() {
        // Ice x4 (2), Dragon x2 (1), Fairy x2 (1): penalty 4 at most, each type weighed by how many top threats carry it.
        val s = b.score(six(mon("garchomp", "earthquake")))
        val tb = part(s, Part.TYPE_BALANCE)
        assertTrue("${tb.points}", tb.points < tb.max && tb.points >= tb.max - tb.max / TYPE_POINTS * 4 - 1e-9)
        // Earthquake: 5 types super-effective, Grass, Bug and Flying resist or are immune, 10 neutral.
        assertEquals(part(s, Part.COVERAGE).max * 10 / 18, part(s, Part.COVERAGE).points, 1e-9)
        val cov = part(s, Part.COVERAGE).reasons
        assertTrue(cov.any { it.key == "resisted:Flying" && it.tone == Tone.BAD })
        assertTrue(cov.any { it.text == "Nothing hits Steel super-effectively" } .not())
        assertTrue(cov.any { it.text == "Nothing hits Water super-effectively" && it.tone == Tone.WARN })
        assertNull(s.grade)
        assertEquals(1, s.filled)
    }

    @Test fun trickRoomNeedsTwoSlowMembers() {
        val one = b.score(six(mon("hatterene", "trickroom")))
        val max = part(one, Part.SPEED_CONTROL).max
        assertEquals(max * 0.75 * 0.5, sources(one), 1e-9)
        assertTrue(part(one, Part.SPEED_CONTROL).reasons.any { it.text == "Trick Room with only 1 slow member" })
        val fast = b.score(six(mon("indeedeef", "trickroom")))
        assertTrue(part(fast, Part.SPEED_CONTROL).reasons.toString(), part(fast, Part.SPEED_CONTROL).reasons.any { it.text == "Trick Room with no slow members" })
        val two = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave")))
        assertEquals(max * 0.75, sources(two), 1e-9) // one source: Taunt or a knockout stops it
        assertTrue(part(two, Part.SPEED_CONTROL).reasons.any { it.text == "Only one way to control speed" })
        val both = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("whimsicott", "tailwind")))
        assertEquals(max, sources(both), 1e-9)
        val none = b.score(six(mon("garchomp", "earthquake")))
        assertEquals(0.0, sources(none), 0.0)
        assertEquals("No speed control", part(none, Part.SPEED_CONTROL).reasons.single().text)
    }

    @Test fun speedPlanReadsTheSettersAndTheSlowMembers() {
        fun plan(vararg slots: TeamSlot) = speedPlan(slots.map { b.member(it)!! })
        assertEquals(SpeedPlan.TRICK_ROOM, plan(mon("hatterene", "trickroom"), mon("torkoal", "heatwave")))
        assertEquals(SpeedPlan.NONE, plan(mon("hatterene", "trickroom"), mon("garchomp", "earthquake"))) // one slow member: no plan yet
        assertEquals(SpeedPlan.TAILWIND, plan(mon("whimsicott", "tailwind"), mon("torkoal", "heatwave"), mon("kingambit", "ironhead")))
        assertEquals(SpeedPlan.NONE, plan(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("whimsicott", "tailwind"))) // mixed
        assertEquals(SpeedPlan.NONE, plan(mon("garchomp", "earthquake"), mon("torkoal", "heatwave")))
    }

    @Test fun underTrickRoomOnlyTrickRoomCounts() {
        // Spec 2026-12-24: Icy Wind makes the foe slower, so under Trick Room it moves first. It used to bring the part to full (12).
        val icy = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("spiritomb", "icywind")))
        val max = part(icy, Part.SPEED_CONTROL).max
        assertEquals(max * 0.75, sources(icy), 1e-9)
        assertTrue(part(icy, Part.SPEED_CONTROL).reasons.any { it.text == "Icy Wind: Spiritomb, no help under Trick Room" && it.tone == Tone.INFO })
        assertTrue(part(icy, Part.SPEED_CONTROL).reasons.none { it.text == "Icy Wind: Spiritomb" })
        // A second setter is the backup: half its credit, as any second source.
        val backup = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("farigiraf", "trickroom")))
        assertEquals(max, sources(backup), 1e-9)
        // Choice Scarf works against it too.
        val scarf = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave", item = "choicescarf")))
        assertEquals(max * 0.75, sources(scarf), 1e-9)
        // Under Tailwind every other source still counts: Icy Wind is the second way.
        val tailwind = b.score(six(mon("whimsicott", "tailwind"), mon("spiritomb", "icywind")))
        assertEquals(max * minOf(1.0, ONE_SOURCE * 1.0 + 0.5 * 0.6), sources(tailwind), 1e-9)
        // The checklist reads the same rule.
        val check = b.checklist(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("spiritomb", "icywind"))).first { it.kind == CheckKind.SPEED_CONTROL }
        assertEquals("Trick Room: Hatterene", check.text)
    }

    @Test fun protectNeedForThreeAndSix() {
        val three = b.score(six(mon("garchomp", "protect"), mon("incineroar"), mon("kingambit")))
        val pmax = part(three, Part.PROTECT).max
        assertEquals(pmax / 2, part(three, Part.PROTECT).points, 1e-9) // need 2, one has it
        val sixTwo = b.score(List(6) { i -> listOf("garchomp", "incineroar", "kingambit", "rotomwash", "whimsicott", "sinistcha")[i].let { if (i < 2) mon(it, "protect") else mon(it) } })
        assertEquals(pmax / 2, part(sixTwo, Part.PROTECT).points, 1e-9) // need 4
        assertEquals("Only 2 of 6 can Protect", part(sixTwo, Part.PROTECT).reasons.single().text)
        val sixFour = b.score(List(6) { i -> listOf("garchomp", "incineroar", "kingambit", "rotomwash", "whimsicott", "sinistcha")[i].let { if (i < 4) mon(it, "protect") else mon(it) } })
        assertEquals(pmax, part(sixFour, Part.PROTECT).points, 1e-9)
    }

    @Test fun twoWeathersClash() {
        val s = b.score(six(mon("torkoal", ability = "drought"), mon("pelipper", ability = "drizzle")))
        val f = part(s, Part.FIELD)
        // Weights 2026-12-26: Field is a no-conflict check from full; a clash costs half, an unused setter a third.
        assertEquals(f.max / 2, f.points, 1e-9)
        assertEquals("Sun and rain setters fight each other", f.reasons.single { it.tone == Tone.BAD }.text)
        val sunUsed = b.score(six(mon("torkoal", "heatwave", ability = "drought"), mon("venusaur", "leafstorm", ability = "chlorophyll")))
        assertEquals(f.max, part(sunUsed, Part.FIELD).points, 1e-9)
        val unused = b.score(six(mon("torkoal", ability = "drought")))
        assertEquals(f.max - f.max / 3, part(unused, Part.FIELD).points, 1e-9)
    }

    @Test fun aSecondMegaStoneCostsNothing() {
        val s = b.score(six(mon("charizard", "heatwave", item = "charizarditey"), mon("tyranitar", "rockslide", item = "tyranitarite")))
        assertTrue(s.parts.none { it.part == Part.MEGA })
        assertTrue(s.parts.flatMap { it.reasons }.none { "Mega Evolve" in it.text })
        assertTrue(b.score(six(mon("charizard", "heatwave", item = "charizarditey"))).parts.none { it.part == Part.MEGA })
    }

    /** Review: Team 1's grade counted Knock Off on Incineroar and Body Press on Archaludon, which the Summary says they can't learn. */
    @Test fun aMoveItCantLearnEarnsNothing() {
        val legal = mon("incineroar", "fakeout", "flareblitz", "partingshot", ability = "intimidate")
        val knockOff = mon("incineroar", "fakeout", "flareblitz", "partingshot", "knockoff", ability = "intimidate")
        assertEquals(b.score(six(legal)), b.score(six(knockOff)))
        assertEquals(b.member(legal)!!.cells.toList(), b.member(knockOff)!!.cells.toList())
    }

    /** Power counts a member's unspent Stat Points as stats it doesn't have yet. */
    @Test fun unspentStatPointsCountAgainstPower() {
        val spent = b.score(six(mon("garchomp", "earthquake", sp = Stats(2, 32, 0, 0, 0, 32))))
        val max = part(spent, Part.POWER).max
        assertEquals(max, part(spent, Part.POWER).points, 1e-9) // BST 600
        val none = b.score(six(mon("garchomp", "earthquake")))
        assertEquals(max * (600 - 66 - 400) / 200, part(none, Part.POWER).points, 1e-9)
        val left = part(none, Part.POWER).reasons.single { it.key.startsWith("power:sp:") }
        assertEquals("Garchomp has 66 Stat Points left", left.text)
        assertEquals(part(none, Part.POWER).points - max, left.points, 1e-9)
    }

    /**
     * Review: a 1st-place tournament team graded A 75 while the unfinished Team 1 graded A 76. Team 1 left every Stat Point
     * unspent and counted two moves it can't learn; neither may earn points.
     */
    @Test fun anUnfinishedTeamGradesBelowAFinishedFirstPlaceTeam() {
        fun set(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, ability, item, nature, sp, moves.toList())
        val firstPlace = listOf( // 1st, Friday Fight Night 85 (Limitless, Reg M-D)
            set("charizard", "blaze", "charizarditey", Nature.MODEST, Stats(30, 0, 31, 1, 0, 4), "heatwave", "weatherball", "solarbeam", "protect"),
            set("metagross", "clearbody", "metagrossite", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "ironhead", "stompingtantrum", "psychicfangs", "protect"),
            set("regidrago", "dragonsmaw", "lifeorb", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "dragonenergy", "earthpower", "dracometeor", "protect"),
            set("sneasler", "unburden", "psychicseed", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "closecombat", "rocktomb", "direclaw", "protect"),
            set("indeedeef", "psychicsurge", "rockyhelmet", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0), "psychic", "helpinghand", "followme", "protect"),
            set("whimsicott", "prankster", "focussash", Nature.TIMID, Stats(2, 0, 0, 32, 0, 32), "moonblast", "tailwind", "encore", "protect"),
        )
        val finished = b.score(firstPlace)
        val unfinished = b.score(reviewTeam1)
        // Against the real top teams it is an A; the six made-up ones here leave it a third of a point under (74.7 since Pair play).
        assertEquals(Grade.A, MetaBrainFixture.brain.score(firstPlace).grade)
        // A little closer since 0.66.0: with no Stat Points in Speed the unfinished six are slow, so their Trick Room counts as a tool.
        assertTrue("${unfinished.total} vs ${finished.total}", unfinished.total + 4 < finished.total)
        assertEquals(Grade.B, unfinished.grade)
    }

    @Test fun fullTeamGetsAGradeAndPartsSumToTheTotal() {
        val s = b.score(sun)
        assertNotNull(s.grade)
        assertEquals(gradeOf(s.total, 6, s.parts), s.grade)
        assertEquals(s.parts.sumOf { it.points }.coerceIn(0.0, 100.0), s.total, 1e-9)
        assertEquals(100.0, s.parts.sumOf { it.max }, 1e-9)
        s.parts.forEach { assertTrue(it.part.name, it.reasons.isNotEmpty() && it.points in 0.0..it.max) }
        // Turn-1 support (2026-12-26): Fake Out counts as cover for the team's speed setter, not as a box of its own.
        assertEquals("Incineroar covers Whimsicott's Tailwind", part(s, Part.FAKE_OUT).reasons.single().text)
    }

    @Test fun noThreatsScalesTheOtherParts() {
        val s = brain(withMeta = false).score(sun)
        assertTrue(s.parts.none { it.part == Part.THREATS })
        assertEquals(partMax(Part.TYPE_BALANCE, true, hasThreats = false), part(s, Part.TYPE_BALANCE).max, 1e-9)
        assertEquals(100.0, s.parts.sumOf { it.max }, 1e-9)
        val singles = brain(doubles = false).score(sun)
        assertTrue(singles.parts.none { it.part in setOf(Part.FAKE_OUT, Part.REDIRECTION, Part.SPREAD) })
        assertEquals(100.0, singles.parts.sumOf { it.max }, 1e-9)
    }

    @Test fun emptyTeamScoresZero() {
        val s = b.score(six())
        assertEquals(0.0, s.total, 0.0)
        assertEquals(0, s.filled)
        assertTrue(s.parts.all { it.reasons.isNotEmpty() })
    }

    @Test fun threatReasonsNameTheAnswers() {
        val s = b.score(sun)
        val reasons = part(s, Part.THREATS).reasons
        assertEquals(b.threats.size, reasons.size)
        assertTrue(reasons.all { it.key.startsWith("threat:") })
        reasons.filter { it.tone == Tone.WARN }.forEach { assertTrue(it.text, it.text.contains(": ")) }
    }

    @Test fun diffExplainsAnAddedFakeOut() {
        val before = b.score(six(mon("garchomp", "earthquake")))
        val after = b.score(six(mon("garchomp", "earthquake"), mon("incineroar", "fakeout", "flareblitz", ability = "intimidate")))
        val d = diffReasons(before, after, 10)
        // 2026-12-26: Fake Out scores as disruption against the top threats' Tailwind, Trick Room and set-up, not as a box of its own.
        assertTrue(d.toString(), d.any { it.text == "Adds an answer to set-up" && it.points > 0.0 })
        assertTrue(d.toString(), d.any { it.text == "Adds Intimidate" })
    }

    @Test fun trickRoomTeamsReadReversedCellsForSlowMembers() {
        val b = brain()
        val setter = b.member(mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect"))!!
        val torkoal = b.member(mon("torkoal", "eruption", "heatwave", ability = "drought"))!!
        val chomp = b.member(mon("garchomp", "earthquake"))!!
        assertSame(torkoal.cellsTr, torkoal.cellsIn(true)); assertSame(torkoal.cells, torkoal.cellsIn(false)); assertSame(chomp.cells, chomp.cellsIn(true))
        val ms = listOf(setter, torkoal, chomp)
        val part = b.scorer.score(ms).parts.first { it.part == Part.THREATS }
        val expected = threatPoints(part.max, ms.size, ms.map { it.cellsIn(true) })
        assertEquals(expected, part.points, 1e-9)
        // Pin the behaviour: the reversed cells differ for a slow member, and only in its favour (Torkoal is the slowest of the three).
        assertTrue(b.threats.indices.any { torkoal.cellsTr[it] != torkoal.cells[it] })
        assertTrue(b.threats.indices.all { torkoal.cellsTr[it] >= torkoal.cells[it] })
        assertTrue(b.threats.indices.any { torkoal.cellsTr[it] == 1.0 && torkoal.cells[it] < 1.0 })
        // No setter on the team: the normal cells are read, whatever the slow member's reversed cells say.
        val noSetter = listOf(torkoal, chomp)
        val plain = b.scorer.score(noSetter).parts.first { it.part == Part.THREATS }
        val plainExpected = threatPoints(plain.max, 2, noSetter.map { it.cells })
        assertEquals(plainExpected, plain.points, 1e-9)
        val reversed = threatPoints(plain.max, 2, listOf(torkoal.cellsTr, chomp.cells))
        assertTrue(plain.points != reversed)
    }
}
