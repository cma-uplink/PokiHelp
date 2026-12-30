package app.pokihelp.core.domain.pro.prep

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.feature.dex.goalsStartSet
import app.pokihelp.feature.teams.battleSpecies
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** A same-type attack of a type nothing else covers is never given up (owner 2026-12-30: Mega Pinsir's Lunge for Earthquake). */
class StabTradeTest {
    private val b = MetaBrainFixture.brain
    private val data = b.data

    private fun lone(set: TeamSlot) = List(6) { if (it == 0) set else TeamSlot() }

    private fun types(set: TeamSlot): List<Pair<String, Boolean>> {
        val form = battleSpecies(data, set)!!
        val ability = if (form.isMega) form.abilities.slot0 else set.ability
        return set.moves.mapNotNull { data.movesById[it] }.filter { calcSupports(it) }.map { m -> AbilityEffects.typeAfterAbility(ability, m).let { it to (it in form.types) } }
    }

    @Test fun megaPinsirKeepsItsBugMove() {
        val pinsir = TeamSlot("pinsir", ability = "moxie", item = "pinsirite", nature = Nature.ADAMANT, sp = Stats(1, 32, 0, 0, 1, 32), moves = listOf("return", "feint", "lunge", "protect"))
        assertTrue(styleSet(b, lone(goalsStartSet(b, "sylveon", Stats.ZERO, Nature.SERIOUS)!!), 0, SpreadRole.OFFENSE, keepMoves = false, top = 50)!!
            .slot.moves.let { "hypervoice" in it || "moonblast" in it }) // Hyper Beam alone, with its lost turn, does not cover the type
        for (style in listOf(SpreadRole.OFFENSE, SpreadRole.BALANCED)) {
            val s = styleSet(b, lone(pinsir), 0, style, keepMoves = false, top = 50)!!
            println("$style ${s.before.moves} -> ${s.slot.moves} KOs ${s.before.beaten} -> ${s.after.beaten}, OHKO ${s.before.ohko} -> ${s.after.ohko} ${s.after.moveChanges}")
            assertTrue("$style ${s.slot.moves}", types(s.slot).any { it == "Bug" to true })
        }
    }

    /** Over the top Pokémon with their most used sets: every same-type attack type is still there afterwards. */
    @Test fun noStyleGivesUpTheOnlySameTypeAttack() {
        val ids = b.context.threats!!.usageOrder.take(30)
        assertTrue(ids.size >= 20)
        var changed = 0
        for (id in ids) for (style in SET_STYLES) {
            val set = goalsStartSet(b, id, Stats.ZERO, Nature.SERIOUS) ?: continue
            val s = styleSet(b, lone(set), 0, style, keepMoves = false, top = 50) ?: continue
            val lost = types(set).filter { it.second }.map { it.first }.toSet() - types(s.slot).map { it.first }.toSet()
            if (s.slot.moves != set.moves) changed++
            println("$id $style ${set.moves} -> ${s.slot.moves} KO ${s.before.beaten} -> ${s.after.beaten}")
            assertTrue("$id $style gave up $lost: ${set.moves} -> ${s.slot.moves}", lost.isEmpty())
            assertTrue("$id $style lost its priority: ${set.moves} -> ${s.slot.moves}", set.moves.none { it in PRIORITY } || s.slot.moves.any { it in PRIORITY })
            assertTrue("$id $style lost Wide Guard: ${s.slot.moves}", "wideguard" !in set.moves || "wideguard" in s.slot.moves)
        }
        assertTrue("the styles still pick moves", changed > 0)
    }

    /** A style that costs the team points says the set it has is better; one that costs nothing is offered as it is. */
    @Test fun aStyleThatCostsTheTeamSaysSo() {
        val team = ImproveOwnerTeamTest.ownerTeam
        for (i in team.indices) for (style in SET_STYLES) {
            val j = judgedStyle(b, team, i, style, keepMoves = false, top = 50, judge = true) ?: continue
            println("slot $i $style ${j.score} worse ${j.worse} ${team[i].moves} -> ${j.set.slot.moves}")
            val score = j.score ?: continue
            assertEquals(b.score(team.toMutableList().also { it[i] = j.set.slot }).total, score.second, 1e-6)
            assertEquals(score.second < score.first - 0.05, j.worse)
        }
        assertNull(judgedStyle(b, team, 0, SpreadRole.OFFENSE, keepMoves = false, top = 50, judge = false)!!.score)
    }

    private companion object { val PRIORITY = setOf("suckerpunch", "aquajet", "grassyglide", "extremespeed", "bulletpunch", "iceshard", "machpunch", "shadowsneak", "quickattack", "jetpunch") }
}
