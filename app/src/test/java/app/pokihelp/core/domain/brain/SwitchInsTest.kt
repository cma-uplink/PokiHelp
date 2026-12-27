package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The switch-in model (pivot spec §1): who can come in on a foe's real attack aimed at a teammate, what it takes (immunities, absorbs,
 * Air Balloon once, resists), whether the foe's next attack then KOs it ("safe once"), and the Doubles covers (Wide Guard, redirection,
 * our own spread Ground moves over floating partners).
 */
class SwitchInsTest {
    private val data = BrainFixtures.data
    private val max = Stats(32, 32, 0, 32, 0, 0)

    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun threat(slot: TeamSlot, weight: Double = 1.0): SwitchThreat { val t = m(slot); return SwitchThreat(t, weight, t.damaging) }
    private fun report(team: List<TeamSlot>, vararg threats: SwitchThreat) = switchIns(data, true, team.map(::m), threats.toList())
    private fun case(r: SwitchInReport, attack: String, threatened: String) = r.cases.single { it.attack.id == attack && it.threatened.id == threatened }
    private fun pivot(c: SwitchCase, id: String) = c.pivots.single { it.member.id == id }

    private val torkoal = mon("torkoal", "heatwave", "eruption", "earthpower", "protect", item = "charcoal", nature = Nature.MODEST, sp = max, ability = "drought")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "lifeorb", nature = Nature.JOLLY, sp = max, ability = "roughskin")
    private val meganium = mon("meganium", "solarbeam", "dazzlinggleam", "protect", nature = Nature.MODEST, sp = max, ability = "overgrow")
    private val heatran = mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", nature = Nature.MODEST, sp = max, ability = "flashfire")
    private val balloonTran = heatran.copy(item = "airballoon")
    private val rotom = mon("rotomwash", "hydropump", "thunderbolt", "protect", nature = Nature.MODEST, sp = max, ability = "levitate")
    private val clawitzer = mon("clawitzer", "waterpulse", "aurasphere", "darkpulse", "protect", item = "airballoon", nature = Nature.MODEST, sp = max, ability = "megalauncher")

    @Test fun flashFireIsImmuneToFire() {
        val c = case(report(listOf(meganium, heatran), threat(torkoal)), "heatwave", "meganium")
        val p = pivot(c, "heatran")
        assertEquals("flashfire", p.immunity)
        assertEquals(0.0, p.taken, 0.0)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("immune (Flash Fire"))
    }

    @Test fun levitateFloatsOverGroundAndStaysSafe() {
        val c = case(report(listOf(heatran, rotom), threat(garchomp)), "earthquake", "heatran")
        val p = pivot(c, "rotomwash")
        assertEquals("levitate", p.immunity)
        assertFalse(p.once)
        assertEquals(SwitchSafety.SAFE, p.safety)
    }

    @Test fun airBalloonFloatsOverGroundOnlyOnce() {
        val c = case(report(listOf(heatran, clawitzer), threat(garchomp)), "earthquake", "heatran")
        val p = pivot(c, "clawitzer")
        assertEquals("airballoon", p.immunity)
        assertTrue(p.once)
        assertEquals(SwitchSafety.ONCE, p.safety)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("Clawitzer immune once (Air Balloon"))
    }

    @Test fun ownAirBalloonIsReadAsImmuneOnce() {
        val c = case(report(listOf(balloonTran, meganium), threat(garchomp)), "earthquake", "heatran")
        assertTrue(c.selfBalloon)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("Air Balloon Heatran: immune once"))
    }

    @Test fun waterAbsorbAndStormDrainSoakWater() {
        val bascu = mon("basculegion", "wavecrash", "lastrespects", "aquajet", "protect", item = "mysticwater", nature = Nature.ADAMANT, sp = max, ability = "adaptability")
        val vaporeon = mon("vaporeon", "scald", "icebeam", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "waterabsorb")
        val tatsugiri = mon("tatsugiri", "dracometeor", "muddywater", "protect", nature = Nature.MODEST, sp = max, ability = "stormdrain")
        val c = case(report(listOf(heatran, vaporeon, tatsugiri), threat(bascu)), "wavecrash", "heatran")
        assertEquals("waterabsorb", pivot(c, "vaporeon").immunity)
        assertEquals("stormdrain", pivot(c, "tatsugiri").immunity)
        // Storm Drain also pulls a single-target Water move away from its partner.
        assertTrue(c.covers.any { it.kind == CoverKind.ABILITY_REDIRECT && it.member.id == "tatsugiri" })
    }

    @Test fun doubleResistTakesAQuarter() {
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", item = "miracleseed", nature = Nature.ADAMANT, sp = max, ability = "grassysurge")
        val swampert = mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", nature = Nature.ADAMANT, sp = max, ability = "torrent")
        val c = case(report(listOf(swampert, heatran), threat(rillaboom)), "woodhammer", "swampert")
        val p = pivot(c, "heatran")
        assertEquals(0.25, p.effectiveness, 0.0)
        assertTrue("took ${p.taken}", p.taken < 25.0)
    }

    @Test fun followUpThatKosFlipsSafeToSafeOnce() {
        val specsTran = mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", item = "choicespecs", nature = Nature.MODEST, sp = max, ability = "flashfire")
        val c = case(report(listOf(meganium, heatran), threat(specsTran)), "heatwave", "meganium")
        val p = pivot(c, "heatran")
        assertEquals("flashfire", p.immunity)
        assertEquals(SwitchSafety.ONCE, p.safety)
        assertEquals("earthpower", p.followUp?.move?.id)
        assertTrue(p.followUp!!.kos)
        val line = switchCaseLine(data, c)
        assertTrue(line, line.contains("safe once") && line.contains("Earth Power"))
    }

    @Test fun ownSpreadGroundMoveCountsFloatingPartners() {
        val swampert = mon("swampert", "earthquake", "waterfall", "icywind", "protect", nature = Nature.ADAMANT, sp = max, ability = "torrent")
        val talonflame = mon("talonflame", "bravebird", "tailwind", "protect", nature = Nature.JOLLY, sp = max, ability = "galewings")
        val r = report(listOf(swampert, balloonTran, talonflame, meganium))
        val s = r.synergies.single { it.user.id == "swampert" && it.move.id == "earthquake" }
        val tran = s.partners.single { it.member.id == "heatran" }
        assertEquals("airballoon", tran.immunity)
        assertTrue(tran.once)
        assertEquals("Flying", s.partners.single { it.member.id == "talonflame" }.immunity)
        assertNull(s.partners.single { it.member.id == "meganium" }.immunity)
        val line = spreadSynergyLine(data, s)
        assertTrue(line, line.contains("Earthquake") && line.contains("Talonflame immune (Flying)") && line.contains("Heatran immune once (Air Balloon)"))
    }

    @Test fun wideGuardCoversSpreadButNotSingleTargetMoves() {
        val talonflame = mon("talonflame", "bravebird", "tailwind", "protect", nature = Nature.JOLLY, sp = Stats(32, 0, 0, 0, 0, 0), ability = "galewings")
        val pelipper = mon("pelipper", "hurricane", "weatherball", "wideguard", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "drizzle")
        val r = report(listOf(talonflame, pelipper), threat(garchomp))
        val c = case(r, "rockslide", "talonflame")
        assertTrue(c.covers.any { it.kind == CoverKind.WIDE_GUARD && it.member.id == "pelipper" })
        r.cases.filter { it.attack.id == "dragonclaw" }.forEach { assertTrue(it.covers.none { cv -> cv.kind == CoverKind.WIDE_GUARD }) }
    }

    @Test fun ragePowderCoversSingleTargetButNotFromAGrassType() {
        val sinistcha = mon("sinistcha", "matchagotcha", "ragepowder", "trickroom", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "hospitality")
        val sneasler = mon("sneasler", "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb", nature = Nature.JOLLY, sp = max, ability = "unburden")
        val r = report(listOf(heatran, sinistcha), threat(sneasler))
        val c = case(r, "closecombat", "heatran")
        assertTrue(c.covers.any { it.kind == CoverKind.REDIRECT && it.member.id == "sinistcha" })
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", item = "miracleseed", nature = Nature.ADAMANT, sp = max, ability = "grassysurge")
        val swampert = mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", nature = Nature.ADAMANT, sp = max, ability = "torrent")
        val r2 = report(listOf(swampert, sinistcha), threat(rillaboom))
        assertTrue(case(r2, "woodhammer", "swampert").covers.none { it.kind == CoverKind.REDIRECT })
    }

    @Test fun noSwitchInNamesTheAttackAndTheTarget() {
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", nature = Nature.ADAMANT, sp = max, ability = "grassysurge")
        val r = report(listOf(meganium, rillaboom), threat(torkoal))
        val c = case(r, "heatwave", "meganium")
        assertTrue(c.pivots.isEmpty())
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).let { it.startsWith("No safe switch-in: Torkoal's Heat Wave (90% to hit) into Meganium") })
    }

    @Test fun coverageFollowsTheGivenWeights() {
        val team = listOf(heatran, rotom, meganium)
        val even = report(team, threat(garchomp, 1.0), threat(torkoal, 1.0))
        val scaled = report(team, threat(garchomp, 5.0), threat(torkoal, 5.0))
        assertEquals(even.coverage, scaled.coverage, 1e-9)
        val g = report(team, threat(garchomp)).coverage
        val t = report(team, threat(torkoal)).coverage
        val leaning = report(team, threat(garchomp, 3.0), threat(torkoal, 1.0)).coverage
        assertTrue("$g $t $leaning", if (g > t) leaning > even.coverage else leaning <= even.coverage)
        assertTrue(even.coverage in 0.0..1.0)
    }

    @Test fun everyCaseLineNamesTheAttackTheDamageAndTheFollowUp() {
        val r = report(listOf(heatran, rotom, meganium, clawitzer), threat(garchomp), threat(torkoal))
        assertTrue(r.cases.isNotEmpty())
        r.cases.forEach { c ->
            val line = switchCaseLine(data, c)
            assertTrue(line, line.contains(c.attack.name) && line.contains(c.threat.member.name))
            c.pivots.forEach { p ->
                assertTrue(line, line.contains(p.member.name))
                assertTrue(line, p.immunity != null && line.contains("immune") || line.contains("takes ${p.taken.toInt()}%") || line.contains("takes ${Math.round(p.taken)}%"))
                assertNotNull("follow-up named", p.followUp)
                assertTrue(line, line.contains(p.followUp!!.move.name))
            }
        }
    }
}
