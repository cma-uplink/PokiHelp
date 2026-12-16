package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TeamScorerTest {
    private val b = brain()
    private fun part(s: TeamScore, p: Part) = s.parts.first { it.part == p }

    @Test fun typeBalanceThreeGroundWeakAndOneLevitate() {
        val s = b.score(six(mon("incineroar"), mon("kingambit"), mon("archaludon"), mon("rotomwash")))
        val ground = part(s, Part.TYPE_BALANCE).reasons.first { it.key.startsWith("weak:Ground") }
        // weak 3, answers 1 (Levitate): net 2, plus 1 for three weak members.
        assertEquals("weak:Ground:3.0", ground.key)
        assertEquals("Ground: 3 weak, 1 immune (Levitate)", ground.text)
        assertEquals(-18.0 / TYPE_POINTS * 3, ground.points, 1e-9)
        assertEquals(Tone.BAD, ground.tone)
        val tb = part(s, Part.TYPE_BALANCE)
        assertEquals(maxOf(0.0, 18.0 + tb.reasons.sumOf { it.points }), tb.points, 1e-9)
    }

    @Test fun typeBalanceAndCoverageOfALoneGarchomp() {
        // Ice x4 (2), Dragon x2 (1), Fairy x2 (1): penalty 4, so 18 - 0.75 * 4.
        val s = b.score(six(mon("garchomp", "earthquake")))
        assertEquals(15.0, part(s, Part.TYPE_BALANCE).points, 1e-9)
        // Earthquake: 5 types super-effective, Grass, Bug and Flying resist or are immune, 10 neutral.
        assertEquals(14.0 * 10 / 18, part(s, Part.COVERAGE).points, 1e-9)
        val cov = part(s, Part.COVERAGE).reasons
        assertTrue(cov.any { it.key == "resisted:Flying" && it.tone == Tone.BAD })
        assertTrue(cov.any { it.text == "Nothing hits Steel super-effectively" } .not())
        assertTrue(cov.any { it.text == "Nothing hits Water super-effectively" && it.tone == Tone.WARN })
        assertNull(s.grade)
        assertEquals(1, s.filled)
    }

    @Test fun trickRoomNeedsTwoSlowMembers() {
        val one = b.score(six(mon("hatterene", "trickroom")))
        assertEquals(12 * 0.75 * 0.5, part(one, Part.SPEED_CONTROL).points, 1e-9)
        assertTrue(part(one, Part.SPEED_CONTROL).reasons.any { it.text == "Trick Room with only 1 slow member" })
        val two = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave")))
        assertEquals(9.0, part(two, Part.SPEED_CONTROL).points, 1e-9) // one source: Taunt or a knockout stops it
        assertTrue(part(two, Part.SPEED_CONTROL).reasons.any { it.text == "Only one way to control speed" })
        val both = b.score(six(mon("hatterene", "trickroom"), mon("torkoal", "heatwave"), mon("whimsicott", "tailwind")))
        assertEquals(12.0, part(both, Part.SPEED_CONTROL).points, 1e-9)
        val none = b.score(six(mon("garchomp", "earthquake")))
        assertEquals(0.0, part(none, Part.SPEED_CONTROL).points, 0.0)
        assertEquals("No speed control", part(none, Part.SPEED_CONTROL).reasons.single().text)
    }

    @Test fun protectNeedForThreeAndSix() {
        val three = b.score(six(mon("garchomp", "protect"), mon("incineroar"), mon("kingambit")))
        assertEquals(2.5, part(three, Part.PROTECT).points, 1e-9) // need 2, one has it
        val sixTwo = b.score(List(6) { i -> listOf("garchomp", "incineroar", "kingambit", "rotomwash", "whimsicott", "sinistcha")[i].let { if (i < 2) mon(it, "protect") else mon(it) } })
        assertEquals(2.5, part(sixTwo, Part.PROTECT).points, 1e-9) // need 4
        assertEquals("Only 2 of 6 can Protect", part(sixTwo, Part.PROTECT).reasons.single().text)
        val sixFour = b.score(List(6) { i -> listOf("garchomp", "incineroar", "kingambit", "rotomwash", "whimsicott", "sinistcha")[i].let { if (i < 4) mon(it, "protect") else mon(it) } })
        assertEquals(5.0, part(sixFour, Part.PROTECT).points, 1e-9)
    }

    @Test fun twoWeathersClash() {
        val s = b.score(six(mon("torkoal", ability = "drought"), mon("pelipper", ability = "drizzle")))
        val f = part(s, Part.FIELD)
        assertEquals(3.5 - 7.0 / 3, f.points, 1e-9)
        assertEquals("Drought and Drizzle cancel each other", f.reasons.single { it.tone == Tone.BAD }.text)
        val sunUsed = b.score(six(mon("torkoal", "heatwave", ability = "drought"), mon("venusaur", "leafstorm", ability = "chlorophyll")))
        // users: Torkoal 0.5 (Fire STAB), Venusaur 1.0 -> + min(3.5, 1.75 * 1.5)
        assertEquals(3.5 + 1.75 * 1.5, part(sunUsed, Part.FIELD).points, 1e-9)
        val unused = b.score(six(mon("torkoal", ability = "drought")))
        assertEquals(4.0, part(unused, Part.FIELD).points, 1e-9)
    }

    @Test fun aSecondMegaStoneIsPenalised() {
        val s = b.score(six(mon("charizard", "heatwave", item = "charizarditey"), mon("tyranitar", "rockslide", item = "tyranitarite")))
        val mega = part(s, Part.MEGA)
        assertEquals(-4.0, mega.points, 0.0)
        assertEquals(0.0, mega.max, 0.0)
        assertEquals("Only one Pokémon can Mega Evolve per battle: Tyranitarite on Tyranitar is wasted", mega.reasons.single().text)
        assertTrue(b.score(six(mon("charizard", "heatwave", item = "charizarditey"))).parts.none { it.part == Part.MEGA })
    }

    @Test fun fullTeamGetsAGradeAndPartsSumToTheTotal() {
        val s = b.score(sun)
        assertNotNull(s.grade)
        assertEquals(Grade.entries.first { s.total >= it.min }, s.grade)
        assertEquals(s.parts.sumOf { it.points }.coerceIn(0.0, 100.0), s.total, 1e-9)
        assertEquals(100.0, s.parts.sumOf { it.max }, 1e-9)
        s.parts.forEach { assertTrue(it.part.name, it.reasons.isNotEmpty() && it.points in 0.0..it.max) }
        assertEquals("Fake Out: Incineroar", part(s, Part.FAKE_OUT).reasons.single().text)
    }

    @Test fun noThreatsScalesTheOtherParts() {
        val s = brain(withMeta = false).score(sun)
        assertTrue(s.parts.none { it.part == Part.THREATS })
        assertEquals(18.0 * 100 / 84, part(s, Part.TYPE_BALANCE).max, 1e-9)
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
        assertTrue(d.any { it.text == "No Fake Out → fixed" && it.points == 5.0 })
        assertTrue(d.any { it.text == "No Intimidate → fixed" })
    }
}
