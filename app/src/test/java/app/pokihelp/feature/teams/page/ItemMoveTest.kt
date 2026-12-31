package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.ItemAdvice
import app.pokihelp.core.domain.brain.ItemSuggestion
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.feature.teams.TeamEditorActions
import app.pokihelp.feature.teams.brainui.megaStoneUsers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item Clause by hand (owner, 2026-12-26): a held item moves after a confirm, and the previous holder gets a free replacement. */
class ItemMoveTest {
    private val data = BrainFixtures.data
    private val stones = megaStoneUsers(data)

    private val claw = mon("clawitzer", "waterpulse", "darkpulse", "aurasphere", "protect", item = "lifeorb")
    private val chomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "leftovers")
    private val roar = mon("incineroar", "fakeout", item = "sitrusberry")
    private val team = six(claw, chomp, roar)
    private val move = ItemMove("lifeorb", to = 1, from = 0)
    private val trial = itemMoveTrial(team, move)

    private fun suggest(vararg ids: String) = ItemAdvice(ids.map { ItemSuggestion(it, 5.0, listOf(Reason("item:$it", "Why $it"))) }, null)

    private fun used(vararg items: Pair<String, Double>) =
        MostUsed(emptyList(), items.map { (id, p) -> data.itemsById.getValue(id) to p }, emptyList(), emptyList(), emptyList(), live = true)

    @Test fun aBlockedItemIsNoReplacement() {
        val u = used("focussash" to 0.4, "assaultvest" to 0.3)
        assertEquals(listOf("assaultvest"), replacementPicks(trial, move, data, suggest("focussash"), u, stones, blocked = setOf("focussash")).map { it.itemId })
    }

    @Test fun aPickOfAnItemAnotherMemberHoldsIsAMove() {
        assertEquals(move, itemMoveFor("lifeorb", team, 1))
        assertNull(itemMoveFor("choicespecs", team, 1)) // nobody holds it: the pick applies as it is
        assertNull(itemMoveFor(null, team, 1)) // "No item"
        assertNull(itemMoveFor("lifeorb", team, 0)) // its own item
        // An empty slot holding an item left over is not a holder.
        assertNull(itemMoveFor("lifeorb", listOf(TeamSlot(item = "lifeorb"), chomp), 1))
    }

    @Test fun theTrialTeamHasTheItemOnTheNewHolderOnly() {
        assertEquals("lifeorb", trial[1].item)
        assertNull(trial[0].item)
        assertEquals(team.drop(2), trial.drop(2))
    }

    @Test fun moveItemIsOneChangeThatUpdatesBothSlots() {
        val calls = mutableListOf<Team>()
        val actions = object : TeamEditorActions {
            override fun onReplaceTeam(team: Team) { calls += team }
            override fun onItem(slot: Int, id: String?) = error("one change, not two item edits")
            override fun onApplySlot(slot: Int, value: TeamSlot) = error("one change, not two slot edits")
        }
        moveItem(actions, Team("t", "Team", team), move, "choicespecs")
        val after = calls.single().slots
        assertEquals("lifeorb", after[1].item)
        assertEquals("choicespecs", after[0].item)
        assertEquals(team.drop(2), after.drop(2)) // nobody else changes
        assertEquals(team[0].moves, after[0].moves) // only the item changes
        assertEquals(team[1].copy(item = "lifeorb"), after[1])
    }

    @Test fun aSavedBuildHoldingATeammatesItemMovesItWithTheWholeSet() {
        val build = chomp.copy(item = "lifeorb", moves = listOf("earthquake", "protect", null, null))
        val m = itemMoveFor(build.item, team, 1, build)!!
        assertEquals(ItemMove("lifeorb", 1, 0, build), m)
        val after = applyItemMove(team, m, "focussash")
        assertEquals(build, after[1])
        assertEquals("focussash", after[0].item)
        // Its own item already: still a move check for the build, none for a plain pick.
        assertNull(itemMoveFor("leftovers", team, 1, chomp))
    }

    @Test fun noReplacementLeavesThePreviousHolderWithoutAnItem() {
        val after = applyItemMove(team, move, null)
        assertNull(after[0].item)
        assertEquals("lifeorb", after[1].item)
        // The moved item is never the replacement too: Item Clause holds whatever the caller passes.
        assertNull(applyItemMove(team, move, "lifeorb")[0].item)
    }

    @Test fun cancelChangesNothing() {
        // Cancel never calls moveItem: the team the dialog was opened on is the team the editor keeps.
        val before = team.toList()
        itemMoveFor("lifeorb", team, 1)
        itemMoveTrial(team, move)
        replacementPicks(trial, move, data, suggest("choicespecs"), null, stones)
        assertEquals(before, team)
    }

    @Test fun picksAreFreeItemsAndNeverTheMovedOneOrAMemberOne() {
        // Leftovers: Garchomp gave it up for Life Orb, so it is free now. Sitrus Berry: Incineroar holds it.
        val picks = replacementPicks(trial, move, data, suggest("lifeorb", "sitrusberry", "choicespecs", "leftovers"), null, stones)
        assertEquals(listOf("choicespecs", "leftovers"), picks.map { it.itemId })
        assertEquals("Why choicespecs", picks[0].reason)
        assertFalse(picks[0].fromUsage)
    }

    @Test fun anItemTheAdviceMarksTakenIsSkipped() {
        val advice = ItemAdvice(listOf(ItemSuggestion("choicescarf", 9.0, emptyList(), takenBySlot = 2), ItemSuggestion("focussash", 4.0, listOf(Reason("k", "Survives one hit")))), null)
        assertEquals(listOf("focussash"), replacementPicks(trial, move, data, advice, null, stones).map { it.itemId })
    }

    @Test fun anItemChampionsLacksOrTheDataLacksIsSkipped() {
        val missing = data.notInChampionsItems.firstOrNull { it in data.itemsById }
        val ids = listOfNotNull(missing, "notanitem", "focussash").toTypedArray()
        assertEquals(listOf("focussash"), replacementPicks(trial, move, data, suggest(*ids), null, stones).map { it.itemId })
    }

    @Test fun megaStonesFollowTheSpeciesAndOneStonePerTeam() {
        val zard = mon("charizard", "heatwave", "airslash", "protect", item = "lifeorb")
        val zardTeam = six(zard, chomp, roar)
        val zardTrial = itemMoveTrial(zardTeam, move)
        // Another species' stone never; its own stone yes.
        assertEquals(listOf("charizarditex"), replacementPicks(zardTrial, move, data, suggest("venusaurite", "charizarditex"), null, stones).map { it.itemId })
        // With a teammate on a stone already, no second one.
        val withStone = itemMoveTrial(six(zard, chomp, roar, mon("venusaur", "gigadrain", item = "venusaurite")), move)
        assertEquals(listOf("focussash"), replacementPicks(withStone, move, data, suggest("charizarditex", "focussash"), null, stones).map { it.itemId })
    }

    @Test fun mostUsedFillsInAfterTheAdviceAndSaysWhy() {
        val u = used("lifeorb" to 0.6, "choicespecs" to 0.2, "sitrusberry" to 0.1, "focussash" to 0.05)
        // No advice (no brain): most used free items, the moved one and Incineroar's left out.
        val picks = replacementPicks(trial, move, data, null, u, stones)
        assertEquals(listOf("choicespecs", "focussash"), picks.map { it.itemId })
        assertEquals("On 20% of its sets", picks[0].reason)
        assertEquals("On 5% of its sets", picks[1].reason)
        assertTrue(picks.all { it.fromUsage })
        // The advice leads; a most used pick it also lists keeps the usage line.
        val both = replacementPicks(trial, move, data, suggest("focussash", "assaultvest"), u, stones)
        assertEquals(listOf("focussash", "assaultvest", "choicespecs"), both.map { it.itemId })
        assertTrue(both[0].fromUsage)
        assertEquals("Why assaultvest", both[1].reason)
    }

    @Test fun theTopUsedItemSaysItsShare() {
        val other = ItemMove("sitrusberry", to = 1, from = 2)
        val picks = replacementPicks(itemMoveTrial(team, other), other, data, null, used("lumberry" to 0.4, "sitrusberry" to 0.3), stones)
        assertEquals("On 40% of its sets", picks.single().reason)
    }

    @Test fun nothingFreeMeansNoItem() {
        assertTrue(replacementPicks(trial, move, data, null, null, stones).isEmpty())
        assertTrue(replacementPicks(trial, move, data, suggest("lifeorb", "sitrusberry"), used("lifeorb" to 1.0), stones).isEmpty())
    }

    @Test fun atMostFourPicks() {
        val picks = replacementPicks(trial, move, data, suggest("choicespecs", "focussash", "assaultvest", "expertbelt", "wiseglasses"), null, stones)
        assertEquals(REPLACEMENT_PICKS, picks.size)
    }

    @Test fun theItemAdvisorsPicksOnTheTrialTeamAreFreeAndKnowTrickRoom() {
        val rhyperior = mon("rhyperior", "earthquake", "rockslide", "highhorsepower", "icepunch", item = "lifeorb")
        // A Choice item is only suggested where players run it: every Pokémon of this test has two teams that do.
        val base = BrainFixtures.brain()
        val brain = app.pokihelp.core.domain.brain.DefaultTeamBrain(base.context.copy(played = listOf(rhyperior, chomp, roar).flatMap { s -> List(2) { s.copy(item = "choicescarf") } }))
        val setter = mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", item = "focussash")
        val fast = six(rhyperior, chomp, roar)
        val tr = six(rhyperior, chomp, roar, setter)
        fun picks(slots: List<TeamSlot>): List<String> {
            val t = itemMoveTrial(slots, move)
            return replacementPicks(t, move, data, brain.itemsFor(t, 0, 40), null, stones, limit = 40).map { it.itemId }
        }
        val plain = picks(fast)
        val room = picks(tr)
        assertTrue(plain.isNotEmpty())
        // Never the moved item, nor an item a member holds after the move.
        listOf(plain, room).forEach { assertTrue(it.none { id -> id == "lifeorb" || id == "sitrusberry" }) }
        assertTrue("focussash" !in room) // Hatterene holds it
        // A slow Trick Room member never gets Choice Scarf; without a setter it can.
        assertTrue("choicescarf" in plain)
        assertTrue("choicescarf" !in room)
    }
}
