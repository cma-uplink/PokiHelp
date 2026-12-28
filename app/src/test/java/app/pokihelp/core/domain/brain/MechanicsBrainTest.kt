package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.damage.FakeOutStop
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Item 1 (2026-12-26): the planner, duels, match notes and builds respect Fake Out, Sucker Punch, powder, guards and the field war. */
class MechanicsBrainTest {
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun notes(bring: List<TeamSlot>, theirs: List<TeamSlot>) = matchNotes(data, bring.map(::m), theirs.map(::m), 20).map { it.text }

    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", ability = "intimidate")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", ability = "roughskin")
    private val kingambit = mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", ability = "defiant")
    private val farigiraf = mon("farigiraf", "trickroom", "hypervoice", "psychic", "protect", ability = "armortail")
    private val gengar = mon("gengar", "shadowball", "sludgebomb", "protect", ability = "cursedbody")
    private val dragonite = mon("dragonite", "extremespeed", "dragonclaw", "earthquake", "protect", ability = "innerfocus")
    private val indeedee = mon("indeedeef", "followme", "helpinghand", "psychic", "protect", ability = "psychicsurge")
    private val gholdengo = mon("gholdengo", "makeitrain", "shadowball", "nastyplot", "protect", ability = "goodasgold")

    @Test fun fakeOutWorthCountsOnlyFoesItMakesFlinch() {
        val mine = listOf(m(incineroar), m(garchomp))
        assertEquals(1.0, fakeOutWorth(mine, listOf(m(garchomp), m(kingambit))), 1e-9)
        // Ghost, Inner Focus and Armor Tail: nothing flinches.
        assertEquals(0.0, fakeOutWorth(mine, listOf(m(gengar), m(dragonite), m(farigiraf))), 1e-9)
        assertEquals(FakeOutStop.GHOST, fakeOutStopOn(m(incineroar), m(gengar)))
        assertEquals(FakeOutStop.NO_FLINCH, fakeOutStopOn(m(incineroar), m(dragonite)))
        assertEquals(FakeOutStop.NO_FLINCH, fakeOutStopOn(m(incineroar), m(garchomp.copy(item = "covertcloak"))))
        // Their own Psychic Surge is up as Indeedee comes in: Fake Out fails on it, and on its grounded partner (side stop).
        assertEquals(FakeOutStop.PRIORITY_BLOCK, fakeOutStopOn(m(incineroar), m(indeedee)))
        assertEquals("indeedeef", fakeOutSideStop(m(incineroar), listOf(m(garchomp), m(indeedee)))?.id)
        // A partner blocker halves the worth of the rest: it may lead beside them.
        assertEquals(0.5 / 2, fakeOutWorth(mine, listOf(m(garchomp), m(farigiraf))), 1e-9)
        assertEquals("farigiraf", fakeOutSideStop(m(incineroar), listOf(m(garchomp), m(farigiraf)))?.id)
        assertEquals(0.0, fakeOutWorth(listOf(m(garchomp)), listOf(m(kingambit))), 1e-9)
    }

    @Test fun thePlannerNeverCallsFakeOutPressureIntoFoesItCantFlinch() {
        val team = six(incineroar, garchomp, kingambit, gholdengo)
        val blocked = listOf(gengar, dragonite, farigiraf, mon("gengar", "shadowball", "sludgebomb", ability = "cursedbody"))
        val plan = brain().bringFour(team, blocked)
        // Coach wording (2026-12-27): the lead names "Fake Out" as a turn-1 job only when it makes one of them flinch; no bring line
        // or cost line calls on it either.
        assertTrue(plan.reasons.joinToString { it.text }, plan.reasons.none { "Fake Out" in it.text })
        // Into foes it flinches, an Incineroar lead says so (leads by their jobs: with top teams the pair that plays best leads).
        val jobs = brain(withMeta = false)
        val open = jobs.bringFour(team, listOf(garchomp, kingambit, mon("tyranitar", "rockslide", "crunch", ability = "sandstream")))
        val lead = open.reasons.first { it.key.startsWith("lead:") }.text
        assertTrue(lead, "Incineroar" in lead && "Fake Out" in lead)
        // Beside Farigiraf the line says when it holds.
        val side = jobs.bringFour(team, listOf(garchomp, farigiraf)).reasons.first { it.key.startsWith("lead:") }.text
        assertTrue(side, "Incineroar" in side && "Fake Out fails beside their Farigiraf" in side)
        // Into the blocking team Incineroar may still lead for Intimidate, never for Fake Out.
        val blockedLead = plan.reasons.first { it.key.startsWith("lead:") }.text
        assertFalse(blockedLead, "Fake Out" in blockedLead)
    }

    @Test fun duelsCountSuckerPunchOnlyIntoAttackersAndFakeOutOnlyAsAOneUseKo() {
        val ambit = m(mon("kingambit", "suckerpunch", ability = "defiant"))
        // Into Indeedee (one attack, three support moves) Sucker Punch is no answer at all.
        assertNull(bestDuelHit(data, ambit, m(indeedee), doubles = true))
        assertEquals("suckerpunch", bestDuelHit(data, ambit, m(garchomp), doubles = true)?.moveId)
        // A setup Pokémon (Nasty Plot) may not attack either.
        assertNull(bestDuelHit(data, ambit, m(gholdengo.copy(moves = listOf("makeitrain", "shadowball", "nastyplot", "protect"))), doubles = true)?.takeIf { it.moveId == "suckerpunch" })
        val roar = m(mon("incineroar", "fakeout", ability = "intimidate"))
        assertNull(bestDuelHit(data, roar, m(garchomp), doubles = true)) // Fake Out needs many uses: it only works once
    }

    @Test fun matchNotesForGuardsStatusPowderAndRedirection() {
        val pelipper = mon("pelipper", "wideguard", "hurricane", "scald", "protect", ability = "drizzle")
        assertTrue(notes(listOf(garchomp), listOf(pelipper)).contains("Their Pelipper's Wide Guard blocks your Earthquake and Rock Slide for a turn"))
        val machamp = mon("machamp", "quickguard", "closecombat", "knockoff", "protect", ability = "guts")
        assertTrue(notes(listOf(incineroar, kingambit), listOf(machamp)).contains("Their Machamp's Quick Guard blocks your Fake Out and Sucker Punch for a turn"))
        val whimsi = mon("whimsicott", "taunt", "encore", "moonblast", "tailwind", ability = "prankster")
        assertTrue(notes(listOf(whimsi), listOf(gholdengo)).contains("Their Gholdengo's Good as Gold blocks your Taunt and Encore"))
        val venusaur = mon("venusaur", "sleeppowder", "gigadrain", "sludgebomb", "protect", ability = "chlorophyll")
        val rilla = mon("rillaboom", "fakeout", "woodhammer", "grassyglide", "uturn", ability = "grassysurge")
        assertTrue(notes(listOf(venusaur), listOf(rilla)).contains("Your Sleep Powder can't touch their Rillaboom (Grass type)"))
        val vivillon = mon("vivillon", "ragepowder", "hurricane", "bugbuzz", "protect", ability = "compoundeyes")
        val archaludon = mon("archaludon", "flashcannon", "dracometeor", "electroshot", "protect", ability = "stalwart")
        assertTrue(notes(listOf(vivillon), listOf(rilla)).contains("Your Vivillon's Rage Powder can't pull their Rillaboom (Grass type)"))
        val follow = mon("indeedeef", "followme", "psychic", "helpinghand", "protect", ability = "psychicsurge")
        assertTrue(notes(listOf(follow), listOf(archaludon)).contains("Your Indeedee-F's Follow Me can't pull their Archaludon (Stalwart)"))
        // Follow Me is no powder move: Grass types follow it.
        assertFalse(notes(listOf(follow), listOf(rilla)).any { "can't pull" in it })
    }

    @Test fun aGhostTrickRoomSetterIsNoFakeOutTarget() {
        val ghost = mon("sinistcha", "trickroom", "matchagotcha", "ragepowder", "protect", ability = "hospitality")
        val t = notes(listOf(incineroar, garchomp), listOf(ghost))
        assertFalse(t.toString(), t.any { "Fake Out it with" in it })
        assertTrue(t.toString(), "Their Sinistcha sets Trick Room: hit it hard on turn 1" in t)
    }

    @Test fun aMegaWeatherSetterWinsTheWeatherWarAsTheCalcSays() {
        val zard = mon("charizard", "heatwave", "solarbeam", "airslash", "protect", item = "charizarditey", ability = "blaze")
        val toed = mon("politoed", "scald", "icywind", "helpinghand", "protect", ability = "drizzle")
        // Politoed is slower, but the Mega Charizard Y's Drought goes when it Mega Evolves, after both are out.
        assertTrue(notes(listOf(zard), listOf(toed)).toString(), notes(listOf(zard), listOf(toed)).contains("Weather war: your Charizard Mega Evolves after both are out, so your sun stays if both lead"))
        val torkoal = mon("torkoal", "eruption", "heatwave", "earthpower", "protect", ability = "drought")
        assertTrue(notes(listOf(torkoal), listOf(toed)).contains("Weather war: your Torkoal is slower, so your sun stays if both lead"))
    }

    @Test fun buildsSayWhatAStatusOrRedirectMoveCantTouch() {
        val threats = listOf(m(gholdengo), m(mon("rillaboom", "woodhammer", "grassyglide", ability = "grassysurge")), m(mon("archaludon", "flashcannon", "dracometeor", ability = "stalwart")))
        val adv = BuildAdvisor(data, doubles = true, threats = threats, threatTag = "Top 20")
        val whimsi = data.speciesById.getValue("whimsicott")
        val taunt = adv.utility(data.movesById.getValue("taunt"), emptyList(), whimsi, "prankster", adv.needs(emptyList()), false, false)
        assertTrue(taunt.reasons.toString(), taunt.reasons.any { it.text == "Gholdengo's Good as Gold blocks it (Top 20)" && it.tone == Tone.WARN })
        val viv = data.speciesById.getValue("vivillon")
        val powder = adv.utility(data.movesById.getValue("sleeppowder"), emptyList(), viv, "compoundeyes", adv.needs(emptyList()), false, false)
        assertTrue(powder.reasons.toString(), powder.reasons.any { it.text.startsWith("Does nothing to Rillaboom (Top 20)") })
        val rage = adv.utility(data.movesById.getValue("ragepowder"), emptyList(), viv, "compoundeyes", adv.needs(emptyList()), false, false)
        assertTrue(rage.reasons.toString(), rage.reasons.any { it.text == "Rillaboom and Archaludon can't be pulled by it (Top 20)" })
        val sucker = adv.damageUtility(data.movesById.getValue("suckerpunch"), emptyList(), data.speciesById.getValue("kingambit"), "defiant", adv.needs(emptyList()), slower = true)
        assertTrue(sucker.reasons.any { it.text == "Fails if the foe uses a status move or Protect" })
    }
}
