package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.feature.teams.threatOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** The team page's priority blockers (owner 2026-12-26): a teammate's Armor Tail, your Psychic Terrain, and what the tabs say. */
class PriorityBlockFeaturesTest {
    private val data = RealData.data
    private fun species(id: String) = data.speciesById.getValue(id)
    private fun slot(id: String, ability: String, nature: Nature, sp: Stats, vararg moves: String, item: String? = null) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })
    private val fast = Stats(2, 32, 0, 0, 0, 32)
    private val special = Stats(2, 0, 0, 32, 0, 32)
    private val bulky = Stats(32, 0, 32, 0, 2, 0)
    private val garchomp = slot("garchomp", "roughskin", Nature.JOLLY, fast, "dragonclaw")
    private val gengar = slot("gengar", "cursedbody", Nature.TIMID, special, "focusblast", "shadowball")
    private val farigiraf = slot("farigiraf", "armortail", Nature.RELAXED, bulky, "trickroom", "psychic")
    /** Sucker Punch is its only attack, so a block leaves it nothing. */
    private val kingambit = slot("kingambit", "defiant", Nature.ADAMANT, fast, "suckerpunch")
    private val myGuard = TurnOne(Weather.NONE, Terrain.NONE, emptyList(), emptyList(), listOf(Guard(species("farigiraf"), "armortail", "Armor Tail", mine = true)))

    @Test fun turnOneListsGuardsAndNamesThePartnerOfEachOther() {
        val t = turnOneFor(data, listOf(garchomp, farigiraf), listOf(kingambit))
        assertEquals(listOf("farigiraf"), t.guards.map { it.species.id })
        assertTrue(t.guards.single().mine)
        assertEquals("farigiraf", t.guardFor("garchomp", mine = true)?.species?.id)
        assertNull(t.guardFor("farigiraf", mine = true)) // its own ability already counts in the calc
        assertNull(t.guardFor("kingambit", mine = false)) // not on their side
        assertEquals(TurnOne.NONE, turnOneFor(data, listOf(garchomp), listOf(kingambit)))
    }

    @Test fun aTeammatesArmorTailStopsTheFoesPriorityInDoublesOnly() {
        val (me, foe) = threatOf(data, garchomp)!! to threatOf(data, kingambit)!!
        assertEquals("suckerpunch", judge(data, me, foe, Field(doubles = true)).bout.theirs?.moveId)
        assertNull(judge(data, me, foe, Field(doubles = true), myGuard).bout.theirs) // blocked: nothing left to hit with
        assertEquals("suckerpunch", judge(data, me, foe, Field(doubles = false), myGuard).bout.theirs?.moveId) // Singles: no partner
    }

    @Test fun damageTabCountsYourGuardAndSaysSo() {
        val d = damagePart(AnalysisInput(data, emptySet(), listOf(garchomp, farigiraf), true, null, Foes.Team("Rival", listOf(kingambit)))) {}.duel!!
        val punch = d.takes.single { it.hit.move.id == "suckerpunch" }
        assertEquals(0.0, punch.hit.damage.effectiveness, 0.0)
        assertEquals("Armor Tail (ally)", punch.blocked)
        assertEquals(listOf("Blocked by Armor Tail (ally)"), lineNotes(punch))
        assertEquals("Your Farigiraf's Armor Tail blocks Sucker Punch.", d.guards)
        assertNull(d.theirsTurns)
        // Alone, Garchomp takes the hit as before.
        val alone = damagePart(AnalysisInput(data, emptySet(), listOf(garchomp), true, null, Foes.Team("Rival", listOf(kingambit)))) {}.duel!!
        assertTrue(alone.takes.single().hit.damage.max > 0)
        assertNull(alone.guards)
    }

    @Test fun damageTabCountsTheirGuardAndTheCalcShowsItAsTheDefendersAllyChip() {
        val mine = slot("kingambit", "defiant", Nature.ADAMANT, fast, "suckerpunch", "ironhead")
        val d = damagePart(AnalysisInput(data, emptySet(), listOf(mine), true, null, Foes.Team("Rival", listOf(garchomp, farigiraf)))) {}.duel!!
        assertEquals("Armor Tail (ally)", d.deals.single { it.hit.move.id == "suckerpunch" }.blocked)
        assertEquals("Their Farigiraf's Armor Tail blocks Sucker Punch.", d.guards)
        val calc = d.calc!!
        assertEquals("ironhead", calc.attacker.moveId)
        assertTrue("armortail" in calc.field.fieldAbilities) // the guard is a visible chip there
        assertNull(calc.defender.allyAbility)
        assertNull(calc.attacker.allyAbility)
    }

    @Test fun threatsCountTheSafeSideAndAddALineForTheGuard() {
        val part = threatsPart(AnalysisInput(data, emptySet(), listOf(gengar, farigiraf), true, null, Foes.Team("Rival", listOf(kingambit)))) {}
        val row = part.rows.single()
        assertEquals(0, row.answers) // Sucker Punch first knocks Gengar out; a partner's Armor Tail is never assumed for the count
        assertEquals("Gengar wins with your Farigiraf's Armor Tail", row.turnNote)
    }

    @Test fun speedTabPriorityNoteNamesTerrainAndGuardsOnBothSides() {
        assertEquals("", priorityNote(TurnOne.NONE, Terrain.NONE))
        assertEquals(" Psychic Terrain: priority moves don't hit grounded Pokémon.", priorityNote(TurnOne.NONE, Terrain.PSYCHIC))
        val theirs = Guard(species("farigiraf"), "armortail", "Armor Tail", mine = false)
        assertEquals(
            " Your Farigiraf's Armor Tail: foe priority moves fail on your side. Their Farigiraf's Armor Tail: your priority moves fail on their side.",
            priorityNote(myGuard.copy(guards = myGuard.guards + theirs), Terrain.NONE),
        )
    }

    @Test fun summaryPriorityJobCreditsGuardsAndWarnsAboutYourPsychicTerrain() {
        fun jobs(vararg s: TeamSlot) = teamJobs(data, s.toList(), true).associateBy { it.kind }
        val guarded = jobs(garchomp, farigiraf).getValue(JobKind.PRIORITY)
        assertEquals(JobStatus.PARTLY, guarded.status)
        assertEquals(listOf(JobLine("Armor Tail blocks foe priority", listOf("Farigiraf"))), guarded.who)
        val indeedee = slot("indeedeef", "psychicsurge", Nature.BOLD, bulky, "followme", "psychic")
        val incineroar = slot("incineroar", "intimidate", Nature.CAREFUL, bulky, "fakeout", "flareblitz")
        val punch = jobs(kingambit, indeedee, incineroar)
        val priority = punch.getValue(JobKind.PRIORITY)
        assertEquals(JobStatus.DONE, priority.status)
        assertTrue(priority.who.any { it.how == "Psychic Surge stops priority on grounded Pokémon" })
        assertEquals("Your Psychic Terrain also stops yours on grounded foes.", priority.note)
        assertEquals("Your Psychic Terrain stops it on grounded foes.", punch.getValue(JobKind.FAKE_OUT).note)
        assertFalse(jobs(kingambit, incineroar).getValue(JobKind.PRIORITY).who.any { "Psychic" in it.how })
    }
}
