package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.core.designsystem.components.StatusTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SummaryPartTest {
    private val data = RealData.data
    private val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
    private fun jobs(slots: List<TeamSlot>, doubles: Boolean = true) = teamJobs(data, slots, doubles).associateBy { it.kind }
    private fun mon(id: String, vararg moves: String, ability: String? = null, item: String? = null) =
        TeamSlot(id, ability, item, moves = moves.toList() + List(4 - moves.size) { null })
    private fun Job.text() = who.map { "${it.how}: ${it.names.joinToString(", ")}" }

    @Test fun aMissingPivotSaysWhyItMatters() {
        val full = List(6) { i -> listOf("salamence" to "intimidate", "garchomp" to null, "rillaboom" to null, "kingambit" to null, "sneasler" to null, "whimsicott" to null)[i] }
            .map { (id, ab) -> mon(id, "protect", "tackle", "rockslide", "earthquake", ability = ab) }
        val j = jobs(full).getValue(JobKind.PIVOT)
        assertEquals(JobStatus.MISSING, j.status)
        assertEquals("No switching move: one like U-turn would bring Salamence's Intimidate back each time.", j.note)
    }

    @Test fun theHandWorkedTeamsJobs() {
        val j = jobs(handTeam)
        assertEquals(listOf("Tailwind: Whimsicott"), j.getValue(JobKind.SPEED).text())
        assertEquals("Only one way: Taunt, Fake Out or a knockout stops it.", j.getValue(JobKind.SPEED).note)
        assertEquals(listOf("Fake Out: Incineroar, Rillaboom"), j.getValue(JobKind.FAKE_OUT).text())
        assertEquals(listOf("Parting Shot: Incineroar", "Volt Switch: Rotom-Wash"), j.getValue(JobKind.PIVOT).text())
        assertEquals(listOf("Intimidate: Incineroar"), j.getValue(JobKind.INTIMIDATE).text())
        assertEquals(listOf("Protect: Garchomp, Whimsicott, Kingambit, Rotom-Wash, Rillaboom"), j.getValue(JobKind.PROTECT).text())
        assertEquals(listOf("Earthquake and Rock Slide: Garchomp"), j.getValue(JobKind.SPREAD).text())
        assertEquals(JobStatus.PARTLY, j.getValue(JobKind.SPREAD).status)
        assertEquals(listOf("Sucker Punch: Kingambit", "Grassy Glide in Grassy Terrain: Rillaboom", "Prankster: Whimsicott"), j.getValue(JobKind.PRIORITY).text())
        assertEquals(listOf("Grassy Surge (Grassy Terrain): Rillaboom"), j.getValue(JobKind.FIELD).text())
        assertEquals("Grassy Terrain helps Rillaboom. It halves your own Earthquake.", j.getValue(JobKind.FIELD).note)
        assertEquals(listOf("Encore: Whimsicott"), j.getValue(JobKind.SUPPORT).text())
        assertEquals(listOf("Physical: Garchomp, Incineroar, Kingambit, Rillaboom", "Special: Whimsicott, Rotom-Wash"), j.getValue(JobKind.BALANCE).text())
        assertEquals(Job(JobKind.REDIRECTION, JobStatus.MISSING), teamJobs(data, handTeam, true).last()) // every move is chosen, so it is really missing
        assertEquals(1, j.values.count { it.status == JobStatus.MISSING })
    }

    @Test fun anOpenChoiceIsNotAMissingJob() {
        val arcanine = jobs(listOf(mon("arcanine", "flareblitz", "protect", "closecombat", "extremespeed")))
        assertEquals(JobStatus.NOT_YET, arcanine.getValue(JobKind.INTIMIDATE).status)
        assertEquals("Arcanine can have Intimidate. Its ability isn't chosen yet.", arcanine.getValue(JobKind.INTIMIDATE).note)
        assertEquals(JobStatus.MISSING, jobs(listOf(mon("arcanine", "flareblitz", "protect", "closecombat", "extremespeed", ability = "flashfire"))).getValue(JobKind.INTIMIDATE).status)
        val free = jobs(listOf(mon("whimsicott", "moonblast", ability = "prankster"))).getValue(JobKind.SPEED)
        assertEquals(JobStatus.NOT_YET to "Whimsicott learns Tailwind and has a free move.", free.status to free.note)
    }

    /** Review M6: one Mud Shot is no Tailwind, even as the team's only way. */
    @Test fun aSingleTargetDropIsOnlyPartly() {
        val mud = jobs(listOf(mon("swampert", "mudshot", "earthquake", "protect", ability = "torrent"))).getValue(JobKind.SPEED)
        assertEquals(JobStatus.PARTLY to "Slows one foe at a time.", mud.status to mud.note)
        val wind = jobs(listOf(mon("whimsicott", "tailwind", "moonblast", ability = "prankster"))).getValue(JobKind.SPEED)
        assertEquals(JobStatus.DONE, wind.status)
    }

    @Test fun missingJobsSayWhyOnlyWhenItMatters() {
        val room = jobs(listOf(mon("hatterene", "trickroom", "psychic", "dazzlinggleam", "mysticalfire", ability = "healer")))
        assertEquals("Nothing keeps Hatterene safe while it uses Trick Room.", room.getValue(JobKind.FAKE_OUT).note)
        assertNull(room.getValue(JobKind.REDIRECTION).note)
        val sun = jobs(listOf(mon("venusaur", "sludgebomb", "gigadrain", "earthpower", "protect", ability = "chlorophyll")))
        assertEquals(JobStatus.MISSING to "Venusaur's Chlorophyll needs sun.", sun.getValue(JobKind.FIELD).let { it.status to it.note })
        assertEquals(JobStatus.DONE, jobs(listOf(mon("torkoal", ability = "drought"), mon("venusaur", "gigadrain", ability = "chlorophyll"))).getValue(JobKind.FIELD).status)
        assertEquals("Sun helps Venusaur.", jobs(listOf(mon("ninetales", ability = "drought"), mon("venusaur", "gigadrain", ability = "chlorophyll"))).getValue(JobKind.FIELD).note)
    }

    @Test fun partlyDoneJobsSayWhatIsWrong() {
        assertEquals(JobStatus.PARTLY, jobs(listOf(mon("garchomp", "earthquake", "protect", "dragonclaw", "rockslide", item = "choicescarf"))).getValue(JobKind.SPEED).status)
        val sun = jobs(listOf(mon("ninetales", ability = "drought"), mon("venusaur", "gigadrain", ability = "chlorophyll"))).getValue(JobKind.SPEED)
        assertEquals(listOf("Chlorophyll in sun: Venusaur") to JobStatus.PARTLY, sun.text() to sun.status)
        val two = jobs(listOf(mon("torkoal", ability = "drought"), mon("pelipper", ability = "drizzle"))).getValue(JobKind.FIELD)
        assertEquals("Only one can be up at a time: sun and rain.", two.note)
        val gyarados = mon("gyarados", "waterfall", "protect", "crunch", "dragondance", ability = "intimidate", item = "gyaradosite")
        assertEquals(JobStatus.PARTLY to "Only until it Mega Evolves.", jobs(listOf(gyarados)).getValue(JobKind.INTIMIDATE).let { it.status to it.note })
        val fists = jobs(listOf(handTeam[0], handTeam[1], handTeam[3])).getValue(JobKind.BALANCE)
        assertEquals("All 3 of your attackers are physical. One Intimidate weakens Garchomp and Incineroar: add a special attacker.", fists.note)
    }

    @Test fun singlesLeavesOutWhatNeedsAPartner() {
        val kinds = jobs(handTeam, doubles = false).keys
        assertTrue(listOf(JobKind.FAKE_OUT, JobKind.REDIRECTION, JobKind.SPREAD).none { it in kinds })
    }

    /** The jobs the brain's checklist also judges: Summary may not call a job done that the grade counts as missing, or the other way round. */
    @Test fun jobsAgreeWithTheBrainsChecklist() {
        val slow = handTeamWith(2) { mon("torkoal", "eruption", "protect", "earthpower", "yawn", ability = "drought") }
        for (slots in listOf(handTeam, slow, handTeam.take(3) + List(3) { TeamSlot() })) {
            val mine = jobs(slots).values.filter { it.kind.check != null }.associate { it.kind.check to (it.status == JobStatus.DONE) }
            val theirs = brain.checklist(slots).associate { it.kind to (it.status == CheckStatus.DONE) }
            assertEquals(mine, theirs.filterKeys { it in mine })
        }
    }

    /** Review: the Summary said "Incineroar can't learn Knock Off." while the Pokémon sheet, where the move is changed, said nothing. */
    @Test fun theSheetGetsTheSummarysMoveBreaksForItsSlot() {
        val ids = pageInput().rosterIds
        val knockOff = handTeamWith(1) { it.copy(moves = listOf("fakeout", "flareblitz", "knockoff", "partingshot")) }
        assertTrue("Incineroar can't learn Knock Off." in leftToDo(data, ids, knockOff).filter { it.broken }.map { it.label })
        assertEquals(listOf("Incineroar can't learn Knock Off."), breaksIn(data, ids, knockOff, 1, SheetField.MOVES))
        assertEquals(emptyList<String>(), breaksIn(data, ids, knockOff, 0, SheetField.MOVES))
        assertEquals(emptyList<String>(), breaksIn(data, ids, knockOff, 1, SheetField.ITEM))
        // No moves yet is an open choice, not a break, as in the Summary.
        assertEquals(emptyList<String>(), breaksIn(data, ids, handTeamWith(1) { it.copy(moves = List(4) { null }) }, 1, SheetField.MOVES))
    }

    @Test fun leftToDoListsEveryOpenChoiceWithItsField() {
        assertEquals(emptyList<Todo>(), leftToDo(data, pageInput().rosterIds, handTeam))
        val open = summaryPart(pageInput(listOf(TeamSlot("venusaur")))) {}.todo
        assertEquals(
            listOf(
                Todo(0, SheetField.ABILITY, "Ability", "Not chosen"), Todo(0, SheetField.ITEM, "Item", "Not chosen"), Todo(0, SheetField.NATURE, "Nature", "Not chosen"),
                Todo(0, SheetField.MOVES, "Moves", "0 of 4"), Todo(0, SheetField.STAT_POINTS, "Stat Points", "66 left"),
            ), open.filter { it.slot == 0 },
        )
        assertEquals(listOf(Todo(5, null, "Slot 6", "Empty")), open.filter { it.slot == 5 })
        val half = handTeamWith(0) { it.copy(nature = Nature.HARDY, sp = Stats(2, 32, 0, 0, 0, 20), moves = listOf("earthquake", null, "protect", null)) }
        assertEquals(listOf("Moves" to "2 of 4", "Stat Points" to "12 left"), summaryPart(pageInput(half)) {}.todo.map { it.label to it.value })
    }

    @Test fun ruleBreaksComeFirstAndOpenThePokemonThatBreaksThem() {
        val twice = handTeamWith(5) { it.copy(item = "lifeorb", moves = listOf("grassyglide", "icebeam", "fakeout", "protect")) }
        assertEquals(
            listOf(Todo(5, SheetField.MOVES, "Rillaboom can't learn Ice Beam.", broken = true), Todo(5, SheetField.ITEM, "Item Clause: more than one Pokémon holds Life Orb.", broken = true)),
            summaryPart(pageInput(twice)) {}.todo,
        )
    }

    private fun analysis(input: AnalysisInput) = TeamTab.entries.fold(TeamAnalysis(input)) { a, t -> a.with(t, analysisPart(t, input, AnalysisCache()) {}) }

    @Test fun headlinesAreTheTabsOwnAnswers() {
        val (d, o, t) = headlines(analysis(pageInput(foes = Foes.Top(listOf("garchomp", "incineroar")))))
        assertEquals("Weak to Fighting", d.text)
        assertEquals("No super effective move vs Normal", o.text)
        assertEquals(TeamTab.THREATS, t.tab)
        val threats = analysis(pageInput(foes = Foes.Top(listOf("garchomp", "incineroar")))).threats!!
        assertEquals(threatHeadline(threats), t.text) // the Threats tab's own words
        assertTrue(headlines(TeamAnalysis(pageInput())).all { it.word == "Checking" })
        val empty = headlines(analysis(pageInput(emptyList())))
        assertTrue(empty.all { it.word == "Not yet" && it.tone == StatusTone.NEUTRAL })
        assertEquals("Fine so far", headlines(analysis(pageInput(listOf(handTeam[0]))))[0].word)
        assertEquals("Not yet", headlines(analysis(pageInput(listOf(TeamSlot("garchomp")), foes = Foes.Top(listOf("incineroar")))))[2].word) // no moves: not "no answer"
    }

    @Test fun theGradeFailingLeavesTheRest() {
        assertEquals(brain.score(handTeam), summaryPart(pageInput(brain = brain)) {}.score)
        val broken = object : TeamBrain by brain { override fun score(slots: List<TeamSlot>, checkCancel: () -> Unit): TeamScore = error("engine bug") }
        val part = summaryPart(pageInput(brain = broken)) {}
        assertNull(part.score)
        assertEquals(13, part.jobs.size)
    }
}
