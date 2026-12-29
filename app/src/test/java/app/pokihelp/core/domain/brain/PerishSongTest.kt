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

/** The Perish Song style: who sings, who keeps the foes in, who buys the turns, and where it is offered. */
class PerishSongTest {
    private val brain = MetaBrainFixture.brain
    private fun ms(team: List<TeamSlot>) = brain.membersOf(team)

    /** The ids the rules rest on, read from the game data: this fails when the data changes, so nobody has to assume. */
    @Test fun theDataHasTheseSingersAndTrappers() {
        val singers = brain.roster.filter { PERISH_SONG in it.learnset }.map { it.id }.toSet()
        assertEquals(setOf("wigglytuff", "gengar", "azumarill", "politoed", "altaria", "absol", "primarina"), singers)
        assertEquals(listOf("gengarmega"), data.species.filter { s -> TRAP_ABILITIES.any { it == s.abilities.slot0 } }.map { it.id })
        assertTrue("every trapping move is in the data", TRAP_MOVES.all { it in data.movesById })
        assertTrue("Fairy Lock holds for one turn only", "fairylock" !in TRAP_MOVES)
    }

    @Test fun rolesComeFromTheSet() {
        val g = memberFacts(data, gengar)!!
        assertTrue(Role.PERISH_SONG in g.roles && Role.TRAP in g.roles)
        assertFalse("no stone, no Shadow Tag", Role.TRAP in memberFacts(data, gengar.copy(item = "focussash"))!!.roles)
        assertTrue(Role.TRAP in memberFacts(data, heatran)!!.roles)
    }

    @Test fun aSingerATrapperAndTwoThatStallAreTheStyle() {
        assertTrue(TeamStyle.PERISH_SONG in stylesOf(data, team))
        assertTrue(styleLabel(stylesOf(data, team)), "Perish Song" in styleLabel(stylesOf(data, team)))
        val plan = perishPlan(ms(team))!!
        assertEquals("gengar", plan.trapper.id)
        assertEquals("gengar", plan.singer.id)
        assertEquals("the Fake Out users buy the first turns", setOf("incineroar", "rillaboom"), plan.stallers.take(2).map { it.id }.toSet())
        // Someone else sings, a trapping move holds.
        val other = listOf(politoed, heatran, incineroar, rillaboom, DualModeTest.kingambit, DualModeTest.garchomp)
        assertEquals("politoed" to "heatran", perishPlan(ms(other))!!.let { it.singer.id to it.trapper.id })
        assertTrue(TeamStyle.PERISH_SONG in stylesOf(data, other))
    }

    @Test fun aSingerWithoutATrapperOrStallersIsNot() {
        val alone = team.toMutableList().also { it[0] = DualModeTest.garchomp }
        assertFalse(TeamStyle.PERISH_SONG in stylesOf(data, alone))
        val noSong = listOf(gengar.copy(moves = listOf("shadowball", "sludgebomb", "protect", "icywind")), incineroar, rillaboom, DualModeTest.kingambit, DualModeTest.garchomp, DualModeTest.sneasler)
        assertNull(perishPlan(ms(noSong)))
        val bare = team.mapIndexed { i, s -> if (i == 0) s else s.copy(moves = s.moves.map { m -> if (m == "protect" || m == "fakeout") null else m }) }
        assertNull("nobody buys the turns", perishPlan(ms(bare)))
    }

    @Test fun thePlanTellsTheThreeTurns() {
        val p = gamePlan(brain, team)!!
        println("PERISH PLAN ${p.style} | ${p.winCondition}\n  ${p.winDetail.joinToString("\n  ")}\n  ${p.leads}\n  ${p.back}")
        assertTrue(p.winCondition, p.winCondition.startsWith("Perish Song from Mega Gengar") && "of the top" in p.winCondition)
        assertTrue(p.winDetail.toString(), p.winDetail.any { "third turn after" in it })
        assertTrue(p.winDetail.toString(), p.winDetail.any { it.startsWith("Third turn: ") })
        assertTrue("the lead is the trapper and a Pokémon that covers it: ${p.leads.first()}", 0 in p.leads.first().slots && p.leads.first().slots.any { it == 1 || it == 2 })
        assertTrue("nobody leads and waits in the back", p.back!!.slots.none { it in p.leads.first().slots })
        assertTrue("no shorthand", (p.winDetail + p.winCondition).none { "trap" in it.lowercase() })
    }

    @Test fun itCountsAsAWinCondition() {
        val part = brain.score(team).parts.first { it.part == Part.WIN_CONDITION }
        assertEquals(part.max, part.points, 1e-9)
        assertTrue(part.reasons.toString(), part.reasons.single().text.startsWith("Perish Song"))
    }

    @Test fun aSwapKeepsThePlan() {
        val facts: (TeamSlot) -> Member? = { brain.member(it) }
        val broken = jobBreak(team, 0, DualModeTest.dragapult, facts)
        assertNotNull(broken)
        val quiet = jobBreak(team, 0, gengar.copy(moves = listOf("shadowball", "sludgebomb", "protect", "icywind")), facts)
        // Politoed still sings beside it.
        if (perishPlan(ms(team.toMutableList().also { it[0] = gengar.copy(moves = listOf("shadowball", "sludgebomb", "protect", "icywind")) })) == null) assertNotNull(quiet)
    }

    @Test fun picksKnowWhatTheSongStillNeeds() {
        val others = ms(listOf(politoed, incineroar, DualModeTest.kingambit))
        fun fit(s: TeamSlot, style: TeamStyle?) = pickFit(data, others, brain.member(s)!!, style = style)
        assertTrue(fit(gengar, TeamStyle.PERISH_SONG).rank > fit(DualModeTest.garchomp, TeamStyle.PERISH_SONG).rank)
        assertTrue(fit(gengar, TeamStyle.PERISH_SONG).notes.toString(), fit(gengar, TeamStyle.PERISH_SONG).notes.any { it.key == "fit:style" })
        assertTrue(fit(gengar, null).notes.none { it.key == "fit:style" })
    }

    @Test fun theSearchBuildsAPerishSongTeam() {
        for (c in listOf(SearchConstraints(styles = setOf(TeamStyle.PERISH_SONG)), SearchConstraints(anchors = listOf("politoed"), styles = setOf(TeamStyle.PERISH_SONG)))) {
            val r = TeamSearch(brain).run(c, SearchTuning(maxEvals = 2500, budgetMs = 60_000))
            assertTrue("${c.anchors}: a team", r.teams.isNotEmpty())
            r.teams.forEach { t -> println("PERISH ${c.anchors} ${"%.1f".format(t.eval.score)} ${t.eval.grade} ${t.plan} | ${jobsLine(data, t.slots)}\n    ${t.slots.joinToString("\n    ") { "${it.speciesId} @ ${it.item} ${it.nature} ${it.moves}" }}") }
            for (t in r.teams) {
                assertTrue(t.styles.toString(), TeamStyle.PERISH_SONG in t.styles)
                assertTrue("both foes held", perishPlan(ms(t.slots))!!.holdsBoth)
                assertEquals(brain.score(t.slots).total, t.eval.score, 1e-6)
                val items = t.slots.mapNotNull { it.item }
                assertEquals("Item Clause", items.toSet().size, items.size)
            }
        }
    }

    @Test fun offeredOnlyWithASingerAndATrapper() {
        assertTrue(BuilderStyle.PERISH_SONG in buildableStyles(brain, null))
        assertTrue(BuilderStyle.PERISH_SONG in buildableStyles(brain, "gengar"))
        assertFalse("another Mega: no Shadow Tag", BuilderStyle.PERISH_SONG in buildableStyles(brain, "cameruptmega"))
        // Data without Mega Gengar, and data where nobody learns the move.
        val c = brain.context
        fun without(change: (app.pokihelp.core.data.Species) -> app.pokihelp.core.data.Species?) =
            DefaultTeamBrain(c.copy(data = data.copy(species = data.species.mapNotNull(change))))
        assertFalse(BuilderStyle.PERISH_SONG in buildableStyles(without { s -> s.takeIf { it.id != "gengarmega" } }, null))
        assertFalse(BuilderStyle.PERISH_SONG in buildableStyles(without { s -> s.copy(learnset = s.learnset - PERISH_SONG) }, null))
        assertFalse("Singles", BuilderStyle.PERISH_SONG in buildableStyles(BrainFixtures.brain(doubles = false), null))
    }

    companion object {
        val gengar = mon("gengar", "shadowball", "protect", "sludgebomb", "perishsong", item = "gengarite", nature = Nature.TIMID, sp = Stats(32, 0, 2, 0, 0, 32), ability = "cursedbody")
        val incineroar = mon("incineroar", "fakeout", "partingshot", "flareblitz", "darkestlariat", item = "sitrusberry", nature = Nature.CAREFUL, sp = Stats(32, 0, 2, 0, 32, 0), ability = "intimidate")
        val rillaboom = mon("rillaboom", "fakeout", "grassyglide", "woodhammer", "protect", item = "miracleseed", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "grassysurge")
        val politoed = mon("politoed", "weatherball", "protect", "icebeam", "perishsong", item = "leftovers", nature = Nature.CALM, sp = Stats(32, 0, 17, 0, 17, 0), ability = "drizzle")
        val heatran = mon("heatran", "magmastorm", "earthpower", "flashcannon", "protect", item = "leftovers", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0), ability = "flashfire")
        val team = listOf(gengar, incineroar, rillaboom, politoed, DualModeTest.kingambit, DualModeTest.garchomp)
    }
}
