package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.LiveBrainFixture
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.SlotUsageLookup
import app.pokihelp.core.domain.brain.applyChanges
import app.pokihelp.core.domain.brain.inOldPlaces
import app.pokihelp.core.domain.brain.jobBreak
import app.pokihelp.core.domain.brain.setProblems
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * The check before every release (owner 2027-01-02): "Improve this team" on real tournament teams offers nothing a player would call wrong.
 * The shares are read here straight from the sources, not through the rules under test.
 */
class RealTeamsTest {
    private val screens = setOf("reflect", "lightscreen", "auroraveil")
    private val screensHeld = { s: TeamSlot -> s.item == "lightclay" && s.moves.any { it in screens } }

    /** The highest share of [s]'s battle form that runs [move]; null when no source says enough. */
    private fun share(b: DefaultTeamBrain, s: TeamSlot, move: String): Double? {
        val form = battleSpecies(data, s)!!.id
        val file = b.context.usageFor as SlotUsageLookup
        val lists = listOfNotNull(file(form) ?: file(s.speciesId!!), file.fromFile(form) ?: file.fromFile(s.speciesId!!)).map { u -> u.moves.associate { it.first.id to it.second } }.filter { move in it || it.size >= 8 && it.values.min() < 0.05 }
        val sets = b.context.played.filter { it.speciesId == s.speciesId && battleSpecies(data, it)?.id == form }
        val played = if (sets.size >= 4) sets.count { move in it.moves }.toDouble() / sets.size else null
        return (lists.map { it[move] ?: 0.0 } + listOfNotNull(played)).maxOrNull()
    }

    private fun usualItems(b: DefaultTeamBrain, s: TeamSlot): Set<String> {
        val form = battleSpecies(data, s)!!.id
        val file = b.context.usageFor as SlotUsageLookup
        val sets = b.context.played.filter { it.speciesId == s.speciesId && battleSpecies(data, it)?.id == form }
        return listOfNotNull(file(form), file.fromFile(form)).flatMap { u -> u.items.filter { it.second >= 0.05 }.map { it.first.id } }.toSet() +
            sets.mapNotNull { it.item }.filter { i -> sets.count { it.item == i }.let { it >= 2 && it >= 0.05 * sets.size } }
    }

    private fun wrong(b: DefaultTeamBrain, from: List<TeamSlot>, to: List<TeamSlot>): List<String> = from.indices.filter { from[it] != to[it] }.flatMap { i ->
        val was = from[i]
        val now = to[i]
        val same = was.speciesId == now.speciesId
        val ids = to.map { it.speciesId }
        buildList {
            for (m in now.moves.filterNotNull()) if ((!same || m !in was.moves) && share(b, now, m)?.let { it < 0.05 } == true) add("${now.speciesId}: nobody runs $m")
            if (same) for (m in was.moves.filterNotNull()) if (m !in now.moves && share(b, was, m)?.let { it >= 0.75 } == true) add("${now.speciesId}: the staple $m goes")
            if (same && screensHeld(was) && !screensHeld(now) && now.moves.any { it in screens }) add("${now.speciesId}: Light Clay goes")
            if (same && was.item != now.item && now.item !in usualItems(b, now) && was.item in usualItems(b, now)) add("${now.speciesId}: nobody holds ${now.item}")
            if (!same && from.any { it.speciesId == now.speciesId }) add("${now.speciesId} leaves one place and joins another")
            if (("dondozo" in ids) != to.any { it.ability == "commander" }) add("half a Commander pair")
        }
    }

    private fun check(b: DefaultTeamBrain, teams: List<List<TeamSlot>>) {
        val bad = ArrayList<String>()
        for ((k, t) in teams.withIndex()) for (task in listOf(BuilderTask.BETTER, BuilderTask.TUNE, BuilderTask.META)) {
            val o = builderImprove(b, BuilderRequest(task, t), topSets = { b.allThreats.take(it) }, choose = { _, _, _ -> BuilderChoice("", null, emptyList()) })
            val end = applyChanges(t, o.changes)
            val tag = "team ${k + 1} ${t.map { it.speciesId }} $task"
            bad += wrong(b, t, end).map { "$tag: $it" }
            for (m in o.more) {
                bad += wrong(b, end, applyChanges(end, listOf(m))).map { "$tag, more: $it" }
                if (m.gain < 1.0) bad += "$tag, more: ${m.who} ${m.to} adds ${m.gain}"
                if (end[m.slot].speciesId != t[m.slot].speciesId) bad += "$tag, more: a row about ${end[m.slot].speciesId}, who is not on the team yet"
            }
            if (task != BuilderTask.META) for (c in o.changes) if (c.gain < 1.0 && setProblems(data, t[c.slot]).isEmpty()) bad += "$tag: ${c.who} ${c.to} adds ${c.gain}"
            if (o.changes.isEmpty() && o.verdict.isNullOrBlank()) bad += "$tag: no changes and no word why"
        }
        assertEquals("", bad.joinToString("\n"))
    }

    private fun teams(b: DefaultTeamBrain) = b.context.library.map { it.slots }.filter { t -> t.size == 6 && t.all { it.speciesId != null && it.moves.size == 4 } }
    /** [n] teams spread over the library, from number [from] on. */
    private fun some(b: DefaultTeamBrain, from: Int, n: Int) = teams(b).let { all -> List(n) { all[(from + it * (all.size / n)) % all.size] } }

    @Test fun nothingWrongOnRealTeams() = MetaBrainFixture.brain.let { check(it, some(it, 2, 8)) }

    @Test fun nothingWrongOnCommanderTeams() = MetaBrainFixture.brain.let { b -> check(b, teams(b).filter { t -> t.any { it.speciesId == "dondozo" } }.take(4)) }

    /** The same on the live ladder's numbers, where that sample is kept (not in the public repo). */
    @Test fun nothingWrongOnTheLiveLadder() {
        assumeTrue(LiveBrainFixture.present)
        LiveBrainFixture.newBrain().let { check(it, some(it, 5, 8)) }
    }

    @Test fun dondozoAndTatsugiriStayTogetherAndCount() {
        val b = MetaBrainFixture.brain
        val t = teams(b).first { t -> t.any { it.speciesId == "dondozo" } }
        val whale = t.indexOfFirst { it.speciesId == "dondozo" }
        val fish = t.indexOfFirst { it.ability == "commander" }
        val garchomp = MetaBrainFixture.usualSets.getValue("garchomp")
        assertNotNull(jobBreak(t, whale, garchomp, b::member))
        assertNotNull(jobBreak(t, fish, garchomp, b::member))
        val lone = t.toMutableList().also { it[fish] = garchomp }
        assertNull("without its partner it is free to go", jobBreak(lone, whale, MetaBrainFixture.usualSets.getValue("incineroar"), b::member)?.takeIf { "together" in it })
        fun threats(s: List<TeamSlot>) = b.score(s).parts.first { it.part == Part.THREATS }.points
        val dry = t.toMutableList().also { it[fish] = it[fish].copy(ability = "stormdrain") }
        assertTrue("Commander counts: ${threats(t)} against ${threats(dry)}", threats(t) > threats(dry))
    }

    @Test fun whoStaysKeepsTheirPlace() {
        fun s(id: String, item: String? = null) = TeamSlot(id, null, item, Nature.SERIOUS, Stats.ZERO, emptyList())
        val start = listOf(s("froslass"), s("latias"), s("sneasler"), s("heatran"))
        val end = listOf(s("froslass"), s("sneasler", "whiteherb"), s("basculegion"), s("heatran"))
        assertEquals(listOf("froslass", "basculegion", "sneasler", "heatran"), inOldPlaces(start, end).map { it.speciesId })
        assertEquals("whiteherb", inOldPlaces(start, end)[2].item)
        assertEquals(start, inOldPlaces(start, start))
    }
}
