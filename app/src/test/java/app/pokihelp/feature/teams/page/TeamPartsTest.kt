package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.snorlaxSlot
import app.pokihelp.feature.teams.teamDefenders
import app.pokihelp.feature.teams.teamDefense
import app.pokihelp.feature.teams.teamOf
import app.pokihelp.feature.teams.teamRoster
import app.pokihelp.feature.teams.threatOf
import app.pokihelp.feature.teams.weavileSlot
import kotlinx.coroutines.CancellationException
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Weavile (Dark/Ice, Triple Axel and Ice Shard) and Snorlax (Normal, Choice Scarf, only Protect), worked out by hand. */
class TeamPartsTest {
    private val data = RealData.data
    private val slots = teamOf(weavileSlot, snorlaxSlot).slots
    private val ids = teamRoster(data).mapTo(HashSet()) { it.id }
    private fun input(slots: List<TeamSlot> = this.slots, foes: Foes = Foes.Top(listOf("garchomp", "nosuchmon")), pair: DamagePair = DamagePair()) =
        AnalysisInput(data, ids, slots, doubles = false, brain = null, foes = foes, pair = pair)

    @Test fun defenseCountsTheTeam() {
        val by = defensePart(input()).types.associateBy { it.type }
        assertEquals(18, by.size)
        assertEquals(2, by.getValue("Fighting").weak) // x4 Weavile, x2 Snorlax
        assertEquals(1, by.getValue("Rock").weak)
        assertEquals(1, by.getValue("Ghost").resist)
        assertEquals(1, by.getValue("Ghost").immune)
        assertEquals(teamDefense(data.typeChart, teamDefenders(data, slots)), defensePart(input()).types)
    }

    @Test fun offenseCountsWhoHitsHard() {
        val by = offensePart(input()).types.associateBy { it.type }
        assertEquals(setOf("Grass", "Ground", "Flying", "Dragon"), by.values.filter { it.superEffective > 0 }.map { it.type }.toSet())
        assertEquals(0.5, by.getValue("Steel").best, 0.0)
    }

    @Test fun speedHoldsFinalStatsPerFilledSlot() {
        val m = speedPart(input()).members
        assertEquals(listOf(0, 1), m.map { it.slot })
        assertEquals(194, m[0].stats.spe)
        assertEquals(50, m[1].stats.spe)
    }

    @Test fun threatsSkipUnknownIdsAndTakeATeamInstead() {
        val top = threatsPart(input()) {}
        assertEquals(listOf("garchomp"), top.rows.map { it.foe })
        assertEquals(ThreatLevel.WATCH, top.rows.single().level) // only Weavile beats it
        val team = threatsPart(input(foes = Foes.Team("Rival", teamOf(weavileSlot).slots))) {}
        assertEquals(listOf("weavile"), team.rows.map { it.species.id })
        assertEquals("0", team.rows.single().foe) // a team's foe is known by its slot
        assertEquals("Rival", (team.foes as Foes.Team).name)
        val empty = threatsPart(input(slots = teamOf().slots)) {}
        assertTrue(empty.rows.isEmpty())
        assertFalse(empty.hasTeam) // "add Pokémon", not "there is no list"
    }

    /** Review I1: the pair names its foe, so a list in another order, or one without it, still shows that foe. */
    @Test fun thePairKeepsItsFoeWhenTheListChanges() {
        fun foe(ids: List<String>, key: String?) = damagePart(input(foes = Foes.Top(ids), pair = DamagePair(foe = key))) {}.foe?.species?.id
        assertEquals("garchomp", foe(listOf("incineroar", "garchomp"), "garchomp"))
        assertEquals("garchomp", foe(listOf("garchomp", "incineroar"), "garchomp"))
        assertEquals("garchomp", foe(listOf("incineroar"), "garchomp")) // it left the list: still the one that was picked
        assertEquals("incineroar", foe(listOf("incineroar", "garchomp"), null)) // nothing picked: the first
        assertEquals("incineroar", foe(listOf("incineroar"), "nosuchmon"))
        assertNull(foe(emptyList(), null))
        val rival = Foes.Team("Rival", teamOf(weavileSlot, snorlaxSlot).slots)
        assertEquals("snorlax", damagePart(input(foes = rival, pair = DamagePair(foe = "1"))) {}.foe?.species?.id)
    }

    @Test fun damageRowsAreForThePairAndFormatTheyName() {
        val pair = DamagePair(foe = "garchomp")
        val part = damagePart(input(pair = pair)) {}
        assertEquals(pair, part.pair) // the page shows a skeleton while this isn't the pair that was asked for
        assertFalse(part.doubles)
        assertEquals(listOf(0, 1), part.members.map { it.slot })
        assertEquals(0, part.mine!!.slot)
    }

    /** The shipped usage file: Threats and Damage judge a top foe by its real set, as the counter finder does. */
    @Test fun aTopFoeUsesItsMostUsedSet() {
        val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText()).doubles!!
        val foes = Foes.Top(listOf("sneasler"), "Smogon", usage)
        val foe = foeThreats(data, foes).single()
        assertTrue(foe.fromUsage)
        assertEquals(threatOf(data, prefillBuild(data, "sneasler", usage)!!.first), foe.threat)
        assertFalse("focuspunch" in foe.threat.moves) // it can learn it, but nobody runs it
        val damage = damagePart(input(foes = foes).copy(doubles = true)) {}
        assertEquals("Its most used set", damage.setNote)
        assertEquals(foe.threat.moves.toSet(), damage.duel!!.takes.map { it.hit.move.id }.toSet())
        assertEquals(DEFAULT_BUILD_NOTE, damagePart(input()) {}.setNote)
        assertEquals("Its set on this team", damagePart(input(foes = Foes.Team("Rival", teamOf(weavileSlot).slots))) {}.setNote)
    }

    /** A set changed on Damage counts on Threats too, also in a team and for a foe that left the list. */
    @Test fun aChangedSetIsTheFoeEverywhere() {
        val harmless = TeamSlot("garchomp", ability = "roughskin", moves = listOf("protect", null, null, null))
        val foes = Foes.Top(listOf("incineroar", "garchomp"))
        val edited = foes.withEdits(mapOf("garchomp" to harmless))
        assertEquals(foes, edited.withEdits(emptyMap()))
        val foe = foeThreats(data, edited).last()
        assertTrue(foe.edited)
        assertEquals(harmless, foe.slot)
        assertFalse(foeThreats(data, edited).first().edited)
        assertNull(threatsPart(input(foes = edited)) {}.rows.first { it.foe == "garchomp" }.best.theirs)
        assertEquals("Your changes to its set", damagePart(input(foes = edited, pair = DamagePair(foe = "garchomp"))) {}.setNote)
        assertTrue(damagePart(input(foes = Foes.Top(listOf("incineroar"), edits = mapOf("garchomp" to harmless)), pair = DamagePair(foe = "garchomp"))) {}.foe!!.edited)
        val team = Foes.Team("Rival", teamOf(weavileSlot).slots, mapOf("0" to harmless))
        assertEquals("garchomp", foeThreats(data, team).single().species.id)
        assertEquals("garchompmega", foeThreats(data, foes.withEdits(mapOf("garchomp" to harmless.copy(item = "garchompite")))).last().species.id) // the stone makes it the Mega
    }

    @Test fun summaryIsTheBrainsGradeAndChecklistWithTheRuleBreaks() {
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        val part = summaryPart(input().copy(brain = brain, doubles = true)) {}
        assertEquals(brain.score(slots), part.overview?.score)
        assertEquals(brain.checklist(slots), part.overview?.checklist)
        assertEquals(listOf("Weavile has no ability yet.", "Snorlax has no ability yet.", "Slot 3 is empty.", "Slot 4 is empty.", "Slot 5 is empty.", "Slot 6 is empty."), part.warnings.map { it.text })
        assertNull(summaryPart(input()) {}.overview) // no brain: the tab says the grade is unavailable
        val broken = object : TeamBrain by brain { override fun score(slots: List<TeamSlot>): TeamScore = error("engine bug") }
        val partly = summaryPart(input().copy(brain = broken)) {}
        assertNull(partly.overview)
        assertEquals(6, partly.warnings.size) // what is left to do still shows
    }

    @Test fun threatLevelsCountTheWinners() {
        fun rows(vararg s: TeamSlot, ids: List<String> = listOf("garchomp")) = threatsPart(input(slots = teamOf(*s).slots, foes = Foes.Top(ids)).copy(doubles = true)) {}.rows
        assertEquals("One answer", threatLabel(rows(weavileSlot).single()))
        assertEquals(ThreatLevel.DANGER, rows(snorlaxSlot).single().level)
        assertEquals("Handled, 2 answers", threatLabel(rows(weavileSlot, weavileSlot).single()))
        assertEquals(10, rows(weavileSlot, ids = data.species.take(10).map { it.id }).size) // the whole list, however long
    }

    @Test fun threatsStopWhenCancelled() {
        assertThrows(CancellationException::class.java) { threatsPart(input()) { throw CancellationException("newer team") } }
    }
}
