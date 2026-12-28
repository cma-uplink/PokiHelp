package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.feature.teams.slotWithSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Picks fit the team they join (owner 2026-12-25): the speed mode (Trick Room, fast or both), Iron Ball, the male or female form
 * whose stats fit the job, Cloud Nine and Air Lock against the team's weather, and two weather setters fighting.
 */
class PickFitTest {
    private val b = BrainFixtures.brain()
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun ms(vararg slots: TeamSlot) = slots.map(::m)
    private fun fit(team: List<Member>, pick: TeamSlot) = pickFit(data, team, m(pick))

    /** The owner's team (screenshot 2026-12-25): Farigiraf sets Trick Room; Meganium and Clawitzer. */
    private val trTeam = six(
        mon("farigiraf", "trickroom", "psychic", "hypervoice", "protect", ability = "armortail"),
        mon("meganium", "dazzlinggleam", "gigadrain", "weatherball", "protect", item = "meganiumite"),
        mon("clawitzer", "waterpulse", "darkpulse", "aurasphere", "protect", ability = "megalauncher"),
    )
    private val rainTeam = six(
        mon("politoed", "weatherball", "icywind", "helpinghand", "protect", ability = "drizzle"),
        mon("basculegion", "wavecrash", "lastrespects", "aquajet", "protect", ability = "swiftswim"),
        mon("archaludon", "electroshot", "dracometeor", "flashcannon", "protect", ability = "stamina"),
    )

    @Test fun theTeamsSpeedModeIsTrickRoomFastOrBoth() {
        val hatterene = mon("hatterene", "trickroom", "dazzlinggleam")
        val pelipper = mon("pelipper", "tailwind", "hurricane")
        assertEquals(SpeedPlan.TRICK_ROOM, pickPlan(ms(hatterene, mon("garchomp", "earthquake"))))
        assertEquals(SpeedPlan.TAILWIND, pickPlan(ms(pelipper)))
        assertEquals(SpeedPlan.DUAL, pickPlan(ms(hatterene, pelipper)))
        assertEquals(SpeedPlan.DUAL, pickPlan(ms(hatterene, mon("garchomp", "earthquake"), mon("dragapult", "dracometeor"))))
        assertEquals(SpeedPlan.FAST, pickPlan(ms(mon("garchomp", "earthquake"), mon("dragapult", "dracometeor"), mon("talonflame", "bravebird"))))
        assertEquals(SpeedPlan.NONE, pickPlan(ms(mon("garchomp", "earthquake"))))
        // An Iron Ball takes a fast member out of the fast count.
        assertEquals(SpeedPlan.TRICK_ROOM, pickPlan(ms(hatterene, mon("garchomp", "earthquake"), mon("dragapult", "dracometeor", item = "ironball"))))
    }

    @Test fun aTrickRoomTeamIsOfferedIndeedeeFAndNoFastPickWithoutAPlan() {
        val g = b.fillGaps(trTeam, limit = 8)
        val all = g.owned + g.notOwned
        assertTrue(all.isNotEmpty())
        for (s in all) {
            val pick = m(s.candidate.slot)
            assertTrue("${s.candidate.speciesId} is too fast for this Trick Room team", pick.planSpeed < TRICK_ROOM_TOO_FAST)
            assertTrue(s.reasons.size in 1..3)
        }
        // Redirection on a Trick Room team: the slower, bulkier female form with Follow Me, never both forms.
        val (_, forms) = GapFiller(b).rank(trTeam, 3, { it.species.baseSpecies == "indeedee" }, 2)
        // 2026-12-27: with accuracy in duels the two forms are within a point (the Iron Ball male's Expanding Force beats a little
        // more); both are offered, one shows, and the female brings Follow Me.
        assertEquals(setOf("indeedeef", "indeedee"), forms.map { it.candidate.speciesId }.toSet())
        assertEquals(1, forms.oneFormEach(data).size)
        assertTrue("followme" in forms.first { it.candidate.speciesId == "indeedeef" }.candidate.slot.moves)
        // The fast form offered alone: its own Psychic Surge stops Fake Out on grounded foes, so its build runs none, and it still comes
        // with an Iron Ball and says so (owner 2026-12-25). The female form gains within a point of it (2026-12-27, see above).
        val (_, male) = GapFiller(b).rank(trTeam, 3, { it.id == "indeedee" }, 1)
        assertFalse(FAKE_OUT in male.single().candidate.slot.moves)
        assertEquals("psychicsurge", male.single().candidate.slot.ability)
        assertEquals(IRON_BALL, male.single().candidate.slot.item)
        assertEquals(IRON_BALL_LINE, male.single().reasons.first().text)
        val female = forms.first { it.candidate.speciesId == "indeedeef" }
        // 2026-12-27 (meta-proof, switch-ins): the Top teams part now plays the event teams' full rosters, where the male's Expanding
        // Force under its own terrain wins more; the female with Follow Me stays within two and a half points (2.1 since Pair play).
        assertTrue("${female.gain} vs ${male.single().gain}", female.gain > male.single().gain - 2.5)
    }

    @Test fun aFastTeamPrefersTheFastForm() {
        val tailwind = six(
            mon("whimsicott", "tailwind", "moonblast", "encore", "protect", ability = "prankster"),
            mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect"),
            mon("dragapult", "dracometeor", "shadowball", "uturn", "protect"),
        )
        val (_, forms) = GapFiller(b).rank(tailwind, 3, { it.species.baseSpecies == "indeedee" }, 2)
        assertEquals(listOf("indeedee", "indeedeef"), forms.map { it.candidate.speciesId })
        val torkoal = fit(ms(*tailwind.take(3).toTypedArray()), mon("torkoal", "eruption"))
        assertEquals(listOf("Slow even with Tailwind"), torkoal.notes.map { it.text })
        assertTrue(torkoal.clashes && torkoal.rank < 0)
    }

    @Test fun ironBallSlowsAFastPickForTrickRoomAndGroundsAFlyingOne() {
        val team = ms(*trTeam.take(3).toTypedArray())
        val plain = fit(team, mon("talonflame", "bravebird", "flareblitz"))
        val ball = fit(team, mon("talonflame", "bravebird", "flareblitz", item = "ironball"))
        assertEquals(listOf("Too fast for Trick Room"), plain.notes.map { it.text })
        assertEquals(listOf("Iron Ball halves its Speed for Trick Room", "Iron Ball grounds it: Ground moves now hit"), ball.notes.map { it.text })
        assertTrue(ball.rank > plain.rank + 3)
        assertFalse(ball.clashes)
        // Slow enough with the ball: it moves first under Trick Room and the line names the ball.
        val corv = fit(team, mon("corviknight", "bravebird", item = "ironball"))
        assertEquals("Iron Ball halves its Speed for Trick Room", corv.notes.first().text)
        assertEquals(PLAN_FIT_RANK, corv.rank, 1e-9)
        // The member facts follow the calc: grounded, half Speed.
        val t = m(mon("talonflame", "bravebird", item = "ironball"))
        assertTrue(t.grounded && t.airborne)
        assertEquals(m(mon("talonflame", "bravebird")).speed / 2, t.speed)
        // A Levitate user is grounded by it too.
        val levitate = data.species.first { "levitate" in listOfNotNull(it.abilities.slot0, it.abilities.slot1, it.abilities.hidden) && it.status == "legal" && !it.isMega && it.battleOnly == null }
        val lev = fit(team, mon(levitate.id, item = "ironball", ability = "levitate"))
        assertTrue(lev.notes.any { it.text == "Iron Ball grounds it: Ground moves now hit" })
    }

    @Test fun aDualModeTeamSaysWhichModeThePickServes() {
        val team = ms(mon("hatterene", "trickroom", "dazzlinggleam"), mon("pelipper", "tailwind", "hurricane"))
        assertEquals(listOf("Fast option for when Trick Room ends"), fit(team, mon("salamence", "dragonclaw")).notes.map { it.text })
        assertEquals(listOf("Slow: moves first under Trick Room"), fit(team, mon("torkoal", "heatwave")).notes.map { it.text })
        assertEquals(0.0, fit(team, mon("salamence", "dragonclaw")).rank, 1e-9)
    }

    @Test fun cloudNineOnARainTeamRanksLowAndSaysWhy() {
        val drampa = mon("drampa", "dracometeor", "hypervoice", "protect", item = "sitrusberry", ability = "cloudnine") // no Mega Stone: Mega Drampa loses Cloud Nine
        val owned = listOf(OwnedEntry("drampa", listOf(OwnedBuild("d", "", drampa))), OwnedEntry("incineroar"), OwnedEntry("garchomp"), OwnedEntry("rillaboom"))
        val g = BrainFixtures.fresh(owned = owned).fillGaps(rainTeam, limit = 4)
        val d = g.owned.single { it.candidate.speciesId == "drampa" }
        assertEquals(g.owned.last(), d)
        assertTrue(d.reasons.toString(), d.reasons.any { it.text == "Cloud Nine cancels your rain" })
        // The grade says it too, for a team that already has both.
        val score = b.score(rainTeam.take(3) + drampa + List(2) { TeamSlot() })
        assertTrue(score.parts.flatMap { it.reasons }.any { it.text == "Cloud Nine cancels your rain" && it.tone == Tone.BAD })
        // Swift Swim alone is a rain team too; with no weather Cloud Nine is neutral.
        assertEquals("Cloud Nine cancels your rain", fit(ms(rainTeam[1]), drampa).notes.first().text)
        assertTrue(fit(ms(mon("garchomp", "earthquake")), drampa).notes.isEmpty())
        // The builder never gives Cloud Nine to a pick for a weather team.
        val built = b.builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue("drampa")), ms(*rainTeam.take(3).toTypedArray()), b.builds.needs(ms(*rainTeam.take(3).toTypedArray()))).slot
        assertTrue(built.ability != "cloudnine")
    }

    @Test fun twoWeatherSettersFightEachOther() {
        val torkoal = mon("torkoal", "eruption", "heatwave", ability = "drought")
        val f = fit(ms(*rainTeam.take(3).toTypedArray()), torkoal)
        assertEquals("Rain and sun setters fight each other", f.notes.first().text)
        assertTrue(f.clashes && f.rank <= WEATHER_FIGHT_RANK)
        val score = b.score(rainTeam.take(3) + torkoal + List(2) { TeamSlot() })
        assertTrue(score.parts.flatMap { it.reasons }.any { it.text == "Rain and sun setters fight each other" })
        // Built for this team, Torkoal leaves Drought off.
        val built = b.builds.propose(slotWithSpecies(TeamSlot(), data.speciesById.getValue("torkoal")), ms(*rainTeam.take(3).toTypedArray()), b.builds.needs(ms(*rainTeam.take(3).toTypedArray()))).slot
        assertTrue(built.ability != "drought")
    }

    @Test fun fitNotesShowLastAndKeepThreeLines() {
        val reasons = listOf("a", "b", "c").map { Reason(it, it, 1.0, Tone.GOOD) }
        val two = PickFit(listOf(Reason("x", "x"), Reason("y", "y")), 0.0)
        assertEquals(listOf("a", "x", "y"), withFit(reasons, two).map { it.text })
        assertEquals(listOf("a", "b", "c"), withFit(reasons, PickFit.NONE).map { it.text })
        assertEquals(listOf("a", "b", "x"), withFit(reasons + Reason("x", "x"), PickFit(listOf(Reason("x", "x")), 0.0)).map { it.text })
    }
}
