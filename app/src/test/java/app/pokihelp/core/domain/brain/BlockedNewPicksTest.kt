package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.BlockKind.ITEM
import app.pokihelp.core.data.BlockKind.MOVE
import app.pokihelp.core.data.BlockKind.POKEMON
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** "Don't suggest" in what 0.49.0 added: the matchup fix, the three teams, "Play it as" and "Why not this one?". Each blocks its own first answer. */
class BlockedNewPicksTest {
    private val plain = MetaBrainFixture.brain

    private fun with(blocks: Collection<Block>) = DefaultTeamBrain(plain.context.copy(blocks = blocks.toSet()), MetaBrainFixture.duels)
    private fun tournament(n: Int) = plain.context.metaTeams.filter { t -> t.slots.count { it.speciesId != null } == TEAM_SIZE }[n].slots

    /** What [next] brings that [was] did not have, as blocks: the Pokémon alone for a swap. */
    private fun brought(was: TeamSlot, next: TeamSlot): List<Block> =
        if (next.speciesId != was.speciesId) listOf(Block(POKEMON, next.speciesId!!))
        else (next.moves - was.moves.toSet()).filterNotNull().map { Block(MOVE, it) } + listOfNotNull(next.item?.takeIf { it != was.item }?.let { Block(ITEM, it) })

    @Test fun aMatchupFixBringsNothingBlocked() {
        val kinds = HashSet<BlockKind>()
        for (team in listOf(OptimizeFixtures.ownerTeam, tournament(0), tournament(7), tournament(11))) for (m in worstMatchups(plain, team).filter { it.trouble > 0 }.take(4)) {
            val blocks = ArrayList<Block>()
            // Each answer is blocked in turn, so the search goes through its moves, its items and its swaps.
            repeat(5) {
                val b = with(blocks)
                val c = fixFor(b, team, m)?.change ?: return@repeat
                val next = applyChanges(team, listOf(c))[c.slot]
                assertFalse("${m.foe.name}, $blocks: $next", b.bans.adds(team[c.slot], next))
                val new = brought(team[c.slot], next)
                kinds += new.map { it.kind }
                blocks += new
            }
        }
        assertTrue("fixes of more than one kind: $kinds", kinds.size > 1)
    }

    @Test fun foesKeepTheirBlockedSets() {
        val foes = plain.threats
        val b = with(foes.take(8).flatMap { f -> listOf(Block(POKEMON, f.id)) + f.foeSets.mapNotNull { it.member.slot.item }.map { Block(ITEM, it) } + f.moveIds.map { Block(MOVE, it) } })
        assertEquals(foes.map { f -> f.slot to f.foeSets.map { it.member.slot to it.share } }, b.threats.map { f -> f.slot to f.foeSets.map { it.member.slot to it.share } })
    }

    @Test fun noneOfTheThreeTeamsHoldsABlockedOne() {
        // Time enough on a busy machine for the second core: with none there is nothing to check.
        val o = BestSixOptions(ownedOnly = false, anchor = "dragapult", budgetMs = 30_000)
        val first = plain.bestSix(o)
        val all = listOf(first) + first.alternatives
        val b = with(
            all.flatMap { t -> t.slots.drop(1).take(2) }.map { Block(POKEMON, it.speciesId!!) } + Block(MOVE, "protect") +
                all.mapNotNull { t -> t.slots.map { it.item }.firstOrNull { it != null && it !in plain.megaStones } }.map { Block(ITEM, it) },
        )
        val next = b.bestSix(o)
        println("BLOCKED three: " + (listOf(next) + next.alternatives).map { t -> "${t.kind} ${t.slots.map { it.speciesId }}" })
        assertTrue("a second core to look at", next.alternatives.isNotEmpty())
        for (t in listOf(next) + next.alternatives) for (s in t.slots) {
            assertFalse("${t.kind}: $s", b.bans.adds(TeamSlot(), s))
            assertEquals("${t.kind} ${s.speciesId}", emptyList<String>(), setProblems(data, s, speedPlan(b.membersOf(t.slots))))
        }
    }

    @Test fun playItAsUsesNoBlockedMoveOrItem() {
        for (id in listOf("kingambit", "dragapult", "pelipper", "cameruptmega")) for (role in AnchorRole.entries - AnchorRole.AUTO) {
            val was = anchorRoleSet(plain, id, role)!!
            val stone = was.item in plain.megaStones
            for (block in was.moves.filterNotNull().map { Block(MOVE, it) } + listOfNotNull(was.item?.takeIf { !stone }?.let { Block(ITEM, it) })) {
                val b = with(listOf(block, Block(POKEMON, was.speciesId!!)))
                val now = anchorRoleSet(b, id, role)!!
                assertEquals("$id $role without ${block.id}: $now", now, b.bans.strip(now))
                assertEquals("$id $role without ${block.id}: $now", 4, now.moves.filterNotNull().toSet().size)
                assertEquals("$id $role without ${block.id}: $now", emptyList<String>(), setProblems(data, now))
            }
        }
    }

    @Test fun whyNotTakesABlockedPokemonButGivesItACleanSet() {
        val team = OptimizeFixtures.ownerTeam
        val asked = listOf("incineroar", "dragapult", "sylveon", "garchomp").first { id -> team.none { it.speciesId == id } }
        val was = whyNot(plain, team, asked, null, emptySet())
        val set = was.slots!![was.replaced!!]
        val blocks = listOf(Block(POKEMON, asked), Block(MOVE, set.moves.filterNotNull().first()), Block(MOVE, set.moves.filterNotNull().last())) + listOfNotNull(set.item?.let { Block(ITEM, it) })
        val b = with(blocks)
        val now = whyNot(b, team, asked, null, emptySet())
        assertNotNull("the user asked for it: ${now.rule}", now.slots)
        val slot = now.slots!![now.replaced!!]
        assertEquals(asked, slot.speciesId)
        assertEquals("$slot", slot, b.bans.strip(slot))
        assertEquals("the rest stays", team.filterIndexed { i, _ -> i != now.replaced }, now.slots!!.filterIndexed { i, _ -> i != now.replaced })
    }

    @Test fun aReplacedLockingMoveIsNotReplacedByABlockedOne() {
        val team = six(mon("garchomp", "outrage", "earthquake", "rockslide", "protect", item = "lifeorb", ability = "roughskin"))
        // Past the moves players run come the ones it only learns: those may not be blocked either.
        val blocks = ArrayList<Block>()
        repeat(14) {
            val now = with(blocks).sensible(team, 0).moves[0]!!
            assertFalse("$now again", blocks.any { it.id == now })
            if (now == "outrage") return
            blocks += Block(MOVE, now)
        }
    }
}
