package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.builder.BuilderProblem
import app.pokihelp.core.domain.builder.BuilderTask
import app.pokihelp.core.domain.builder.ChangeLimit
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** One builder instead of many tools: what each way in asks, what the pop-up saves to the team, and that no screen offers an old tool. */
class OneBuilderWaysTest {
    private val chomp = TeamSlot("garchomp", item = "lifeorb")
    private val cat = TeamSlot("incineroar")
    private val team = Team("t", "Sand", listOf(chomp, cat) + List(4) { TeamSlot() }, main = "garchomp")

    @Test fun theButtonNamesWhatItDoes() {
        assertEquals(BUILD_TEAM, builderLabel(List(6) { TeamSlot() }))
        assertEquals(IMPROVE_TEAM, builderLabel(team.slots))
        assertEquals(IMPROVE_TEAM, builderTitle(builderRequest(team), null))
        assertEquals(FILL_PLACE, builderTitle(builderRequest(team), 3))
        assertEquals(TUNE_SET, builderTitle(builderRequest(team, BuilderTask.TUNE, onlySlot = 1), null))
    }

    @Test fun aRequestIsAboutTheTeamAsItIs() {
        val r = builderRequest(team)
        assertEquals(BuilderTask.BETTER, r.task)
        assertEquals(team.slots, r.slots)
        assertEquals("garchomp", r.main)
        assertEquals(ChangeLimit.FEW, r.limit)
        assertNull("a main Pokémon that left the team counts no more", builderRequest(team.copy(main = "rillaboom")).main)
        val tune = builderRequest(team, BuilderTask.TUNE, onlySlot = 1)
        assertEquals(ChangeLimit.SETS, tune.limit)
        assertEquals(1, tune.onlySlot)
    }

    @Test fun theLocksOfThePopUpGoToTheTeam() {
        val r = builderRequest(team)
        assertNull("nothing new to save", withRequestLocks(team, r))
        val locked = r.copy(slots = r.slots.mapIndexed { i, s -> if (i == 0) s.copy(locks = SlotLocks(item = true), keep = setOf(1)) else s }, main = "incineroar")
        val saved = withRequestLocks(team, locked)!!
        assertTrue(saved.slots[0].locks.item)
        assertEquals(setOf(1), saved.slots[0].keep)
        assertEquals("incineroar", saved.main)
        assertEquals("the sets stay as they are", team.slots.map { it.item }, saved.slots.map { it.item })
        // Edited while the pop-up was open: its locks are not for this team.
        assertNull(withRequestLocks(team.copy(slots = listOf(cat, chomp) + team.slots.drop(2)), locked))
    }

    @Test fun aQuestionFromAnotherPageIsTakenOnceByItsTeam() {
        val problem = BuilderProblem.Type("Rock")
        BuilderAsked.fix("t", problem)
        assertNull(BuilderAsked.take("other"))
        val q = BuilderAsked.take("t")!!
        assertEquals(BuilderTask.FIX, q.task)
        assertEquals(problem, q.problem)
        assertNull("only once", BuilderAsked.take("t"))
        BuilderAsked.ask("t", BuilderAsked.Question(BuilderTask.BETTER, null, "m1"), now = 1_000L)
        assertNull("an old question is dropped", BuilderAsked.take("t", now = 1_001L + BuilderAsked.TTL_MS))
    }

    @Test fun tuneOffersOnlyWhatIsPossible() {
        val all = tuneRows(TuneWays(onTeam = {}, onFill = {}, onMostUsed = {}, onGoals = {})).map { it.label }
        assertEquals(listOf(TUNE_FOR_TEAM, FILL_EMPTY_PARTS, BACK_TO_MOST_USED, EXACT_GOALS), all)
        assertEquals(listOf(EXACT_GOALS), tuneRows(TuneWays(onGoals = {})).map { it.label })
    }

    @Test fun theMainPokemonIsSetAndClearedFromItsMenu() {
        var hits = 0
        val on = slotMenu("t", 0, {}, {}, onMain = { hits++ }).first { it.label == MAIN_ON }
        on.onClick()
        assertEquals(1, hits)
        assertTrue(slotMenu("t", 0, {}, {}, main = true, onMain = {}).any { it.label == MAIN_OFF })
        assertFalse(slotMenu("t", 0, {}, {}).any { it.label == MAIN_ON })
    }

    /** No text on any screen names a tool that is gone. */
    @Test fun noScreenOffersAnOldTool() {
        val old = Regex("Check gaps|Improve team\\b|Fit team|Fit whole team|Optimize vs meta|Optimize sets|Suggest a Pokémon|Autofill|Best 6|Step by step", RegexOption.IGNORE_CASE)
        // The history of versions names what was new then.
        val bad = File("src/main/java/app/pokihelp").walk().filter { it.extension == "kt" && ("feature" in it.path || "ui" in it.path) && it.name !in setOf("CalcSpreadTools.kt") }.flatMap { f ->
            f.readLines().filterNot { l -> l.trim().let { it.startsWith("*") || it.startsWith("/") || it.startsWith("import ") } }
                .flatMap { l -> Regex("\"((?:[^\"\\\\]|\\\\.)*)\"").findAll(l.substringBefore(" // ")).map { it.groupValues[1] } }
                .filter { it !in SEARCH_WORDS && old.containsMatchIn(it) }.map { "${f.name}: $it" }
        }.toList()
        assertEquals(emptyList<String>(), bad)
    }

    private companion object {
        /** What a player who knew the old names may still type into the search; it is never shown. */
        val SEARCH_WORDS = setOf("best six 6 around step by step")
    }
}
