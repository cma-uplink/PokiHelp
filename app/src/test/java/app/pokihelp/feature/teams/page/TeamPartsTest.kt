package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.CheckStatus
import app.pokihelp.core.domain.brain.battleAbility
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.core.domain.brain.TeamBrain
import app.pokihelp.core.domain.brain.TeamScore
import app.pokihelp.feature.teams.DEFAULT_BUILD_NOTE
import app.pokihelp.feature.teams.ThreatLevel
import app.pokihelp.feature.teams.prefillBuild
import app.pokihelp.feature.teams.snorlaxSlot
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
        assertEquals(1, by.getValue("Ice").resist) // Weavile x0.5, Snorlax x1
        assertEquals(0, by.getValue("Ice").weak)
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

    /**
     * Earthquake by hand. Jolly Garchomp, 32 SP Attack: 182 Attack. Snorlax, Hardy, no SP: 235 HP, 85 Defense.
     * 22 x 100 x 182 / 85 = 4710, / 50 = 94, + 2 = 96. Lowest roll 96 x 0.85 = 81, same-type x 1.5 = 121; highest 96 x 1.5 = 144.
     * Two lowest rolls make 242, over 235 HP: always a KO in 2. Snorlax only has Protect, so Garchomp wins.
     */
    @Test fun damageAndThreatsMatchTheNumbersByHand() {
        val chomp = TeamSlot("garchomp", "roughskin", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), moves = listOf("earthquake", null, null, null))
        val lax = TeamSlot("snorlax", "immunity", moves = listOf("protect", null, null, null))
        val input = input(slots = teamOf(chomp).slots, foes = Foes.Team("Rival", teamOf(lax).slots))
        val duel = damagePart(input) {}.duel!!
        val hit = duel.deals.single().hit
        assertEquals("earthquake", hit.move.id)
        assertEquals(121.0 / 235 * 100, hit.damage.minPercent, 0.05)
        assertEquals(144.0 / 235 * 100, hit.damage.maxPercent, 0.05)
        assertEquals(2, hit.uses)
        assertEquals(2 to 2, duel.deals.single().let { it.fewest to it.most })
        assertTrue(duel.takes.isEmpty())
        assertEquals(169 to 50, duel.mySpeed to duel.foeSpeed)
        assertEquals("Garchomp wins: likely KO in 2 turns, Snorlax has none in 5.", duelSentence(duel))
        assertEquals("One answer", threatLabel(threatsPart(input) {}.rows.single()))
    }

    /** Review I7: an open ability choice is no ability, for Defense and for the jobs; with one ability there is no choice. */
    @Test fun anAbilityNobodyChoseCountsAsNone() {
        val politoed = TeamSlot("politoed")
        fun water(slot: TeamSlot) = defensePart(input(slots = teamOf(slot).slots)).types.first { it.type == "Water" }
        assertEquals(0, water(politoed).immune)
        assertEquals(1, water(politoed.copy(ability = "waterabsorb")).immune)
        val gyarados = TeamSlot("gyarados")
        assertNull(battleAbility(gyarados, data.speciesById.getValue("gyarados")))
        val brain = BrainFactory.create(BrainContext(data, true, emptyList(), emptyList()))
        fun intimidate(slot: TeamSlot) = brain.checklist(teamOf(slot).slots).first { it.kind == CheckKind.INTIMIDATE }.status
        assertEquals(CheckStatus.PARTIAL, intimidate(gyarados)) // "Gyarados can have Intimidate"
        assertEquals(CheckStatus.DONE, intimidate(gyarados.copy(ability = "intimidate")))
        val only = data.species.first { it.status == "legal" && !it.isMega && abilityIds(it).size == 1 }
        assertEquals(only.abilities.slot0, battleAbility(TeamSlot(only.id), only))
    }

    /** The calc can't leave an ability out, so the page names the one it counts. */
    @Test fun damageNamesTheAbilityItHasToAssume() {
        val slots = teamOf(TeamSlot("dragonite"), weavileSlot.copy(ability = "pressure")).slots
        assertEquals(listOf("Dragonite has no ability yet. Damage counts Multiscale."), damagePart(input(slots = slots)) {}.assumed)
        assertEquals(emptyList<String>(), assumedAbilities(data, teamOf(TeamSlot("gyarados")).slots)) // the finder doesn't assume its Intimidate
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
        assertEquals("Most used set: Smogon, ${monthText(usage.month)}", damage.setNote)
        assertEquals("Most used set: Sample", damagePart(input(foes = foes.copy(label = null)).copy(doubles = true)) {}.setNote)
        assertEquals(foe.threat.moves.toSet(), damage.duel!!.takes.map { it.hit.move.id }.toSet())
        assertEquals(DEFAULT_BUILD_NOTE, damagePart(input()) {}.setNote)
        assertNull(damagePart(input(foes = Foes.Team("Rival", teamOf(weavileSlot).slots))) {}.setNote)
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
