package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.builder.BuilderStyle
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Tailwind and Trick Room in one team ([TeamStyle.BOTH]): when it is one, the four of each mode, the speed part and the search. */
class DualModeTest {
    private val brain = MetaBrainFixture.brain

    private fun ms(team: List<TeamSlot>) = brain.membersOf(team)
    private fun speed(team: List<TeamSlot>) = brain.score(team).parts.first { it.part == Part.SPEED_CONTROL }

    @Test fun twoSettersTwoFastAndTwoSlowAttackersAreBothModes() {
        assertEquals(setOf(TeamStyle.BOTH), stylesOf(data, both))
        assertEquals("the grade's own plan stays as it was", SpeedPlan.NONE, speedPlan(ms(both)))
        assertEquals("Tailwind and Trick Room", styleLabel(stylesOf(data, both)))
    }

    @Test fun withoutSlowAttackersOrOneSetterItIsNot() {
        val fast = both.toMutableList().also { it[4] = dragapult; it[5] = basculegion }
        assertFalse(TeamStyle.BOTH in stylesOf(data, fast))
        assertTrue(TeamStyle.TAILWIND in stylesOf(data, fast))
        val noRoom = both.toMutableList().also { it[1] = farigiraf.copy(moves = listOf("psychic", "hypervoice", "protect", "helpinghand")) }
        assertEquals(setOf(TeamStyle.TAILWIND), stylesOf(data, noRoom))
        val noWind = both.toMutableList().also { it[0] = whimsicott.copy(moves = listOf("moonblast", "encore", "protect", "energyball")) }
        assertEquals(setOf(TeamStyle.TRICK_ROOM), stylesOf(data, noWind))
        assertNull(dualModes(ms(fast)))
    }

    @Test fun eachModeHasItsOwnFour() {
        val d = dualModes(ms(both))!!
        assertEquals("whimsicott", d.tailwind.setter.id)
        assertEquals("farigiraf", d.trickRoom.setter.id)
        assertEquals(4, d.tailwind.four.distinct().size)
        assertEquals(4, d.trickRoom.four.distinct().size)
        assertTrue(d.tailwind.four.map { it.id }.containsAll(listOf("garchomp", "sneasler")))
        assertTrue(d.trickRoom.four.map { it.id }.containsAll(listOf("kingambit", "primarina")))
        val turned = dualModes(ms(both.reversed()))!!
        assertEquals("the slots' order changes nothing", d.trickRoom.four.map { it.id }.toSet(), turned.trickRoom.four.map { it.id }.toSet())
        assertEquals(d.tailwind.four.map { it.id }.toSet(), turned.tailwind.four.map { it.id }.toSet())
    }

    @Test fun theGamePlanNamesAFourForEachMode() {
        val p = gamePlan(brain, both)!!
        println("BOTH PLAN ${p.style} | ${p.winCondition}\n  ${p.winDetail.joinToString("\n  ")}\n  ${p.leads}\n  ${p.back}")
        assertEquals("Tailwind and Trick Room", p.style)
        assertTrue(p.winCondition, "Whimsicott" in p.winCondition && "Farigiraf" in p.winCondition && "of the top" in p.winCondition)
        assertEquals(2, p.modes.size)
        assertTrue(p.modes.all { it.slots.distinct().size == 4 })
        assertTrue(p.winDetail.toString(), p.winDetail.any { it.startsWith("Tailwind four: ") } && p.winDetail.any { it.startsWith("Trick Room four: ") })
        assertTrue("other teams have none", gamePlan(brain, ImproveOwnerTeamTest.ownerTeam)!!.modes.isEmpty())
    }

    @Test fun theSpeedPartIsJudgedPerMode() {
        val good = speed(both)
        assertTrue(good.reasons.toString(), good.reasons.any { it.key == "speed:mode:tailwind" } && good.reasons.any { it.key == "speed:mode:trickroom" })
        // Five fast ones and a slow pair: Trick Room's four has to take a Pokémon that moves last under it.
        val lopsided = listOf(whimsicott, farigiraf.copy(moves = listOf("psychic", "hypervoice", "protect", "trickroom")), garchomp, dragapult, sneasler.copy(moves = listOf("closecombat", "direclaw", "protect", "rockslide")), kingambit)
        assertTrue(TeamStyle.BOTH in stylesOf(data, lopsided))
        val part = speed(lopsided)
        println("LOPSIDED ${part.points}/${part.max} ${part.reasons.map { it.text }}")
        assertTrue("${part.points} under ${good.points}", part.points < good.points)
        assertTrue(part.reasons.toString(), part.reasons.any { it.points < 0 && "under Trick Room" in it.text })
        assertEquals("the lines say what the part costs", part.max - part.points, -part.reasons.sumOf { it.points }, 1e-9)
    }

    @Test fun otherTeamsNeverSeeTheNewLines() {
        for (t in TeamCoachTest.coachTeams().map { it.slots } + listOf(ImproveOwnerTeamTest.ownerTeam, BrainFixtures.reviewTeam1)) {
            if (TeamStyle.BOTH in stylesOf(data, t)) continue
            assertNull(dualModes(ms(t)))
            assertTrue(brain.estimate(t).parts.flatMap { it.reasons }.none { it.key.startsWith("speed:mode") })
        }
    }

    @Test fun picksKnowWhatTheTwoModesStillNeed() {
        val four = ms(listOf(whimsicott, farigiraf, garchomp, sneasler))
        fun fit(s: TeamSlot, style: TeamStyle?) = pickFit(data, four, ms(listOf(s)).single(), style = style)
        assertTrue(fit(kingambit, TeamStyle.BOTH).rank > fit(dragapult, TeamStyle.BOTH).rank)
        assertFalse(fit(kingambit, TeamStyle.BOTH).clashes)
        assertEquals("no style asked: as before", pickFit(data, four, ms(listOf(kingambit)).single()), fit(kingambit, null))
    }

    @Test fun theSearchBuildsBothModes() {
        for (anchor in listOf("garchomp", "kingambit")) {
            val r = TeamSearch(brain).run(SearchConstraints(anchors = listOf(anchor), styles = setOf(TeamStyle.BOTH)), SearchTuning(maxEvals = 2500, budgetMs = 60_000))
            assertTrue("$anchor: a team", r.teams.isNotEmpty())
            r.teams.forEach { t -> println("BOTH $anchor ${"%.1f".format(t.eval.score)} ${t.eval.grade} ${t.plan} | ${jobsLine(data, t.slots)}\n    ${t.slots.joinToString("\n    ") { "${it.speciesId} @ ${it.item} ${it.nature} ${it.moves}" }}") }
            for (t in r.teams) {
                assertTrue(t.styles.toString(), TeamStyle.BOTH in t.styles)
                assertTrue(t.slots.any { it.speciesId == anchor })
                assertEquals("the shown score is the full one", brain.score(t.slots).total, t.eval.score, 1e-6)
            }
        }
    }

    @Test fun aSlotPickForBothModesFillsWhatIsMissing() {
        val open = both.toMutableList().also { it[1] = TeamSlot() }
        val picks = TeamSearch(brain).rankSlot(open, 1, 3, SearchConstraints(styles = setOf(TeamStyle.BOTH)))
        println("BOTH picks ${picks.map { it.first.speciesId to it.second.score }}")
        assertTrue(picks.first().first.moves.toString(), "trickroom" in picks.first().first.moves)
    }

    @Test fun bothModesAreOfferedInDoublesOnly() {
        assertTrue(BuilderStyle.BOTH in buildableStyles(brain, null))
        assertFalse(BuilderStyle.BOTH in buildableStyles(BrainFixtures.brain(doubles = false), null))
        assertNotNull(buildableStyles(brain, "garchomp").firstOrNull { it == BuilderStyle.ANY })
    }

    companion object {
        private val fastPhys = Stats(2, 32, 0, 0, 0, 32)
        private val slowPhys = Stats(32, 32, 0, 0, 2, 0)
        val whimsicott = mon("whimsicott", "moonblast", "tailwind", "encore", "protect", item = "focussash", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "prankster")
        val farigiraf = mon("farigiraf", "psychic", "trickroom", "protect", "helpinghand", item = "sitrusberry", nature = Nature.SASSY, sp = Stats(32, 0, 17, 0, 17, 0), ability = "armortail")
        val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "lifeorb", nature = Nature.JOLLY, sp = fastPhys, ability = "roughskin")
        val sneasler = mon("sneasler", "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb", nature = Nature.JOLLY, sp = fastPhys, ability = "unburden")
        val kingambit = mon("kingambit", "kowtowcleave", "ironhead", "suckerpunch", "protect", item = "blackglasses", nature = Nature.BRAVE, sp = slowPhys, ability = "defiant")
        val primarina = mon("primarina", "hypervoice", "moonblast", "haze", "protect", item = "leftovers", nature = Nature.QUIET, sp = Stats(32, 0, 0, 32, 2, 0), ability = "liquidvoice")
        val dragapult = mon("dragapult", "dragondarts", "phantomforce", "uturn", "protect", item = "choiceband", nature = Nature.JOLLY, sp = fastPhys, ability = "clearbody")
        val basculegion = mon("basculegion", "wavecrash", "lastrespects", "aquajet", "protect", item = "mysticwater", nature = Nature.ADAMANT, sp = fastPhys, ability = "adaptability")
        val both = listOf(whimsicott, farigiraf, garchomp, sneasler, kingambit, primarina)
    }
}
