package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.pro.prep.MetaSetup
import app.pokihelp.core.domain.pro.prep.MetaSpeed
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Owner 2026-12-31: a Choice item goes only on a Pokémon that players normally give one, never on any attacker because it reaches a KO. */
class ChoiceUseTest {
    private val brain = MetaBrainFixture.brain
    private val teams by lazy { MetaBrainFixture.tournaments.tournaments.flatMap { t -> t.teams.map { it.slots } }.filter { t -> t.size == 6 && t.all { it.speciesId in data.speciesById } } }

    @Test fun realHoldersAreKnown() {
        val of = brain.choice::of
        assertTrue(of("basculegion").containsAll(setOf("choiceband", "choicescarf")))
        assertTrue("choiceband" in of("dragonite"))
        assertTrue("choicespecs" in of("gholdengo"))
        assertTrue("choicescarf" in of("garchomp"))
        assertTrue("choicescarf" in of("staraptor"))
        for (id in listOf("rillaboom", "sneasler", "kingambit", "incineroar", "whimsicott", "heatran", "farigiraf")) assertEquals(id, emptySet<String>(), of(id))
    }

    @Test fun noPokemonIsOfferedAChoiceItemPlayersDontRunOnIt() {
        val mates = teams.first().take(5)
        val wrong = brain.roster.flatMap { sp ->
            val i = 5
            val team = mates + brain.proposed(sp).copy(item = null)
            val item = brain.proposed(sp).item
            val shown = brain.itemsFor(team, i, 60).suggested.map { it.itemId } + listOfNotNull(item)
            shown.filter { it in CHOICE_ITEMS && it !in brain.choice.of(sp.id) }.map { "${sp.id} $it" }
        }
        assertEquals(emptyList<String>(), wrong)
    }

    /** The first member of real teams with its item taken away: what tuning gives it back. */
    @Test fun tuningGivesNoRareChoiceItem() {
        val wrong = teams.filter { t -> t[0].item !in brain.megaStones && brain.choice.of(t[0].speciesId!!).isEmpty() }.distinctBy { it[0].speciesId }.take(6).mapNotNull { t ->
            val set = fitTeam(brain, t.mapIndexed { i, s -> if (i == 0) s.copy(item = null) else s }, 0)?.slot
            set?.takeIf { it.item in CHOICE_ITEMS }
        }
        assertEquals(emptyList<TeamSlot>(), wrong)
    }

    @Test fun optimizerReadsUsageAndKeepsTheUsersOwn() {
        val rilla = teams.flatten().first { it.speciesId == "rillaboom" }
        val side = brain.member(rilla)!!.side(data, "woodhammer")
        assertEquals(emptySet<String>(), MetaSetup(side, listOf("woodhammer"), MetaSpeed.PLAIN, usage = brain.builds.usageOf(rilla)).choiceItems)
        // A Choice Band the player put on Rillaboom is theirs: the set is no problem and nothing takes it off.
        assertEquals("choiceband", repairSet(data, rilla.copy(item = "choiceband", moves = listOf("woodhammer", "grassyglide", "uturn", "highhorsepower"))).item)
    }
}
