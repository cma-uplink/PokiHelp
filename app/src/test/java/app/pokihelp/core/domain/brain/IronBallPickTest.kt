package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.brainui.applySuggestion
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Single-slot picks propose an Iron Ball (owner 2026-12-25): on a Trick Room team a fast pick is also tried holding one, and the
 * version that ranks higher on its gain and fit stays. Load-bearing items stay, the halved Speed has to come down to the team's
 * Trick Room core, and a Flying type or Levitate user pays for being grounded.
 */
class IronBallPickTest {
    private val b = BrainFixtures.brain()

    /** Farigiraf and Hatterene set Trick Room; Torkoal is the sun attacker. */
    private val trTeam = six(
        mon("farigiraf", "trickroom", "psychic", "hypervoice", "protect", item = "sitrusberry", nature = Nature.QUIET, ability = "armortail"),
        mon("torkoal", "eruption", "heatwave", "earthpower", "protect", item = "charcoal", nature = Nature.QUIET, ability = "drought"),
        mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", item = "leftovers", nature = Nature.QUIET, ability = "magicbounce"),
    )
    private val trOthers get() = b.membersOf(trTeam)

    /** A brain whose collection is exactly [slots], one saved build each. */
    private fun owning(vararg slots: TeamSlot) = BrainFixtures.fresh(owned = slots.map { OwnedEntry(it.speciesId!!, listOf(OwnedBuild(it.speciesId!!, "", it))) })

    private fun only(vararg ids: String): (Member) -> Boolean = { it.id in ids }

    /** Paldean Tauros (Combat), slow enough with the ball: Intimidate and an answer to Basculegion the team lacks. */
    private val taurosSlow = mon("taurospaldeacombat", "closecombat", "rockslide", "protect", "bulkup", item = "lifeorb", nature = Nature.ADAMANT, ability = "intimidate")

    // (a)
    @Test fun aFastPickThatCoversTheTeamsGapsComesWithAnIronBall() {
        val g = b.fillGaps(trTeam, limit = 10)
        val tauros = g.notOwned.single { it.candidate.speciesId == "taurospaldeacombat" }
        assertEquals(IRON_BALL, tauros.candidate.slot.item)
        assertEquals(IRON_BALL_LINE, tauros.reasons.first().text)
        assertEquals(Tone.GOOD, tauros.reasons.first().tone)
        assertTrue(tauros.reasons.size in 1..3)
        val m = b.member(tauros.candidate.slot)!!
        assertTrue(Role.INTIMIDATE in m.roles)
        assertTrue(m.speed <= ironBallSpeedLine(trOthers, b.threats))
        // Its "+x.x" is the plain team score change, as for any pick: no bonus for the ball.
        assertEquals(b.scorer.score(trOthers + m).total - b.scorer.score(trOthers).total, tauros.gain, 1e-9)
        // Without the ball it is too fast for Trick Room and ranks lower.
        val bare = b.member(tauros.candidate.slot.copy(item = null))!!
        assertTrue(pickFit(data, trOthers, m).rank > pickFit(data, trOthers, bare).rank + 3)
        // "Add" puts in the set with the ball.
        var applied: TeamSlot? = null
        applySuggestion(3, tauros, trTeam, data, object : TeamEditorActions { override fun onApplySlot(slot: Int, value: TeamSlot) { applied = value } })
        assertEquals(IRON_BALL, applied?.item)
    }

    // (b)
    @Test fun aSlowPickThatFitsBetterStaysAhead() {
        val filler = GapFiller(b)
        // Incineroar (slow, Fake Out and Intimidate) fits better: it ranks first, and with one place the balled Tauros is left out.
        val (_, both) = filler.rank(trTeam, 3, only("incineroar", "taurospaldeacombat"), 2)
        assertEquals(listOf("incineroar", "taurospaldeacombat"), both.map { it.candidate.speciesId })
        assertTrue(both[0].gain > both[1].gain)
        val (_, one) = filler.rank(trTeam, 3, only("incineroar", "taurospaldeacombat"), 1)
        assertEquals(listOf("incineroar"), one.map { it.candidate.speciesId })
        // Against a slow pick that fits worse, the balled Tauros ranks first.
        val (_, kecleon) = filler.rank(trTeam, 3, only("kecleon", "taurospaldeacombat"), 2)
        assertEquals("taurospaldeacombat", kecleon.first().candidate.speciesId)
        // Over picks that suit Trick Room with no item (slow ones, redirectors) the ball earns its place on its "+x.x": each one an
        // Iron Ball pick sits above gains less.
        val list = b.fillGaps(trTeam, limit = 10).notOwned
        fun suits(s: Suggestion) = b.member(s.candidate.slot)!!.let { !it.ironBall && (it.slow || Role.REDIRECTION in it.roles && it.form.baseStats.spe < TRICK_ROOM_TOO_FAST) }
        list.forEachIndexed { i, s ->
            if (s.candidate.slot.item != IRON_BALL) return@forEachIndexed
            list.drop(i + 1).filter(::suits).forEach { below -> assertTrue("${below.candidate.speciesId} below", below.gain < s.gain) }
        }
        // The rest keep the order of gain plus fit.
        val plain = list.filter { it.candidate.slot.item != IRON_BALL }
        val totals = plain.map { s -> s.gain + pickFit(data, trOthers, b.member(s.candidate.slot)!!).rank }
        assertEquals(totals.sortedDescending(), totals)
    }

    // (c)
    @Test fun aSetThatReliesOnItsItemNeverGetsAnIronBall() {
        val plan = pickPlan(trOthers)
        for (item in listOf("choicescarf", "focussash", "choiceband", "choicespecs")) {
            val slot = taurosSlow.copy(item = item)
            assertFalse(item, ironBallPickFits(b.member(slot)!!, plan, b.megaStones))
            val owned = owning(slot).fillGaps(trTeam, limit = 5).owned
            assertEquals(item, item, owned.single { it.candidate.speciesId == "taurospaldeacombat" }.candidate.slot.item)
        }
        val mega = mon("aerodactyl", "rockslide", "dualwingbeat", "protect", "tailwind", item = "aerodactylite")
        assertFalse(ironBallPickFits(b.member(mega)!!, plan, b.megaStones))
        assertEquals("aerodactylite", owning(mega).fillGaps(trTeam, limit = 5).owned.single().candidate.slot.item)
        // An Assault Vest on a bulky set stays too; a plain power item gives way.
        assertFalse(ironBallPickFits(b.member(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "stompingtantrum", item = "assaultvest"))!!, plan, b.megaStones))
        assertTrue(ironBallPickFits(b.member(taurosSlow)!!, plan, b.megaStones))
    }

    @Test fun aSavedBuildIsOfferedTheBallAsAChange() {
        val pick = owning(taurosSlow).fillGaps(trTeam, limit = 5).owned.single()
        assertEquals(IRON_BALL, pick.candidate.slot.item)
        assertEquals(taurosSlow.copy(item = IRON_BALL), pick.candidate.slot) // the rest of the set as saved
        assertEquals(listOf(IRON_BALL_LINE, GIVE_IRON_BALL), pick.reasons.take(2).map { it.text })
        assertTrue(pick.reasons.size <= 3)
    }

    // (d)
    @Test fun aFlyingPickIsWarnedItIsGroundedAndAnEarthquakeTeamPushesItDown() {
        // Hardy with no Speed SP: halved it comes down to Trick Room speed.
        val salamence = mon("salamence", "dracometeor", "flamethrower", "hydropump", "protect", item = "lifeorb", nature = Nature.MODEST, ability = "intimidate")
        val brain = owning(salamence)
        val pick = brain.fillGaps(trTeam, limit = 5).owned.single()
        assertEquals(IRON_BALL, pick.candidate.slot.item)
        val grounded = pick.reasons.single { it.key == GROUNDED_NOTE.key }
        assertEquals("Iron Ball grounds it: Ground moves now hit", grounded.text)
        assertEquals(Tone.WARN, grounded.tone)
        assertTrue(pick.reasons.size <= 3)
        // The grade counts it: Ground now hits it (Dragon takes it neutrally), as the calc says.
        assertEquals(0.0, brain.member(salamence)!!.takesFrom("Ground"), 0.0)
        assertEquals(1.0, brain.member(pick.candidate.slot)!!.takesFrom("Ground"), 0.0)
        assertEquals(2.0, brain.member(mon("talonflame", "bravebird", item = IRON_BALL))!!.takesFrom("Ground"), 0.0)

        // Beside a partner's Earthquake it drops far: the ball loses to keeping its own item.
        val quakeTeam = six(trTeam[0], trTeam[2], mon("hippowdon", "earthquake", "rockslide", "slackoff", "protect", item = "leftovers", nature = Nature.RELAXED, ability = "sandstream"))
        val quakeOthers = brain.membersOf(quakeTeam)
        assertEquals(SpeedPlan.TRICK_ROOM, pickPlan(quakeOthers))
        assertEquals(GROUNDED_QUAKE_RANK, groundedQuakeRank(quakeOthers, brain.member(pick.candidate.slot)!!), 0.0)
        assertEquals(0.0, groundedQuakeRank(brain.membersOf(trTeam), brain.member(pick.candidate.slot)!!), 0.0)
        val onQuake = brain.fillGaps(quakeTeam, limit = 5).owned.single()
        assertNotEquals(IRON_BALL, onQuake.candidate.slot.item)
    }

    // (e)
    @Test fun aFastTeamNeverGetsAnIronBallPick() {
        val tailwind = six(
            mon("whimsicott", "tailwind", "moonblast", "encore", "protect", ability = "prankster"),
            mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect"),
            mon("dragapult", "dracometeor", "shadowball", "uturn", "protect"),
        )
        val noPlan = six(mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", ability = "intimidate"))
        for (team in listOf(tailwind, noPlan)) {
            val g = b.fillGaps(team, limit = 10)
            assertTrue((g.owned + g.notOwned).none { it.candidate.slot.item == IRON_BALL })
            val (_, tauros) = GapFiller(b).rank(team, 3, only("taurospaldeacombat"), 1)
            assertTrue(tauros.none { it.candidate.slot.item == IRON_BALL })
        }
        val g = owning(taurosSlow).fillGaps(tailwind, limit = 5)
        assertEquals("lifeorb", g.owned.single().candidate.slot.item)
    }

    // (f)
    @Test fun aPickStillTooFastWithTheBallIsSkipped() {
        // Jolly with full Speed SP: halved, Tauros is still faster than the team's Trick Room core and the meta's slow threats.
        val fast = taurosSlow.copy(nature = Nature.JOLLY, sp = Stats(0, 32, 0, 0, 2, 32))
        val brain = owning(fast)
        val balled = brain.member(fast.copy(item = IRON_BALL))!!
        assertTrue("${balled.speed} vs ${ironBallSpeedLine(trOthers, b.threats)}", balled.speed > ironBallSpeedLine(trOthers, b.threats))
        val pick = brain.fillGaps(trTeam, limit = 5).owned.single()
        assertEquals("lifeorb", pick.candidate.slot.item)
        assertTrue(pick.reasons.none { it.text == IRON_BALL_LINE })
    }

    @Test fun theSpeedLineIsTheTrickRoomCoreOrTheMetasSlowThreats() {
        val line = ironBallSpeedLine(trOthers, b.threats)
        val core = trOthers.filter { it.slow }.maxOf { it.speed }
        assertTrue(line >= core)
        // With no slow member and no threats: a base-60 Pokémon with no Speed SP.
        assertEquals(80, ironBallSpeedLine(emptyList(), emptyList()))
    }
}
