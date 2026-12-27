package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.battle.topTournamentTeams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Team coach (wave 2) on the owner's Reg M-D team (Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran, Primarina) and the 27-0
 * ladder team as the foe: every surface's words, printed for the report, and the facts a player would check first.
 */
class TeamCoachTest {
    private val brain = MetaBrainFixture.brain
    private val owner = ImproveOwnerTeamTest.ownerTeam
    private val foe = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
        .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }

    @Test fun gamePlanForTheOwnersTeam() {
        val p = gamePlan(brain, owner)!!
        println("GAME PLAN | style: ${p.style}\n  win: ${p.winCondition}")
        p.winDetail.forEach { println("    ▾ $it") }
        p.leads.forEach { println("  lead: ${it.names} — ${it.why}") }
        p.back?.let { println("  back: ${it.names} — ${it.why}") }
        assertEquals("Trick Room", p.style)
        assertTrue(p.winCondition, p.winCondition.startsWith("Trick Room from Farigiraf"))
        assertTrue("a lead sets Trick Room", p.leads.any { 3 in it.slots })
        // Farigiraf's Armor Tail already blocks their Fake Out, so a Trick Room lead may pair it with an attacker instead of Grimmsnarl;
        // every lead still sets Trick Room, and two leads never read the same.
        assertTrue("every lead sets Trick Room: ${p.leads.map { it.names }}", p.leads.all { 3 in it.slots })
        assertEquals("two leads read differently", p.leads.size, p.leads.map { it.why.substringBefore(" · ") }.distinct().size)
        assertNotNull(p.back)
    }

    @Test fun bringFourAgainstThe27And0Team() {
        val plan = brain.bringFour(owner, foe) {}
        plan.reasons.forEach { println("BRING 4 | ${it.text}") }
        assertTrue("Farigiraf comes on a Trick Room plan", 3 in plan.bring)
        assertTrue("the plan is read under Trick Room", plan.trickRoom)
        val stay = plan.reasons.filter { it.text.startsWith("Leave ") }
        assertEquals(2, stay.size)
    }

    @Test fun setCheckOnTheOwnersTeam() {
        val flags = teamSetCheck(brain, owner)
        flags.forEach { f -> println("SET CHECK | ${owner[f.slot].speciesId}: ${f.text}\n    fix: ${f.fixText}\n    gain: ${f.gain}\n    ${f.cost.joinToString(" / ")}") }
        val claw = flags.firstOrNull { it.slot == 1 && it.kind == SetFlagKind.ITEM_CLASH }
        assertNotNull("Choice Specs with Protect is flagged", claw)
        assertTrue(claw!!.text, "Protect" in claw.text && "Choice Specs" in claw.text)
        assertFalse("Grimmsnarl's Fake Out is its job, never rare", flags.any { it.slot == 2 && it.kind == SetFlagKind.RARE_MOVE })
        assertTrue("every fix says what it costs", flags.filter { it.fix != null }.all { f -> f.cost.isNotEmpty() && f.cost.all { it.startsWith("Loses:") } })
    }

    @Test fun makeSpreadOnTheOwnersTeam() {
        for (i in owner.indices) {
            val goals = spreadGoals(brain, owner, i)
            println("SPREAD GOALS | ${owner[i].speciesId}: " + goals.joinToString(" | ") { "${it.label} (${it.now})" })
            val pick = SpreadKinds.map { k -> goals.firstOrNull { k.isInstance(it.goal) } }.filterNotNull().map { it.goal }
            if (pick.isEmpty()) continue
            val made = makeSpread(brain, owner, i, pick)!!
            println("  MADE ${made.sp} | ${made.rest}")
            made.results.forEach { println("    ${if (it.met) "✓" else "✗"} ${it.text}") }
        }
    }

    @Test fun provenCoresPerStyle() {
        val teams = coachTeams()
        println("CORES from ${teams.size} tournament teams")
        for (style in TeamStyle.entries) {
            val cores = provenCores(data, teams, style)
            println("  ${style.label}: " + cores.joinToString(" | ") { c -> "${c.ids.joinToString(" + ")} ${c.count}/${c.of}${if (c.megas.isNotEmpty()) " mega ${c.megas}" else ""}" })
        }
    }

    @Test fun duelsAreFoughtInTheWeatherTheirAbilitiesSet() {
        fun m(id: String, vararg moves: String, item: String? = null, ability: String? = null) =
            memberFacts(data, BrainFixtures.mon(id, *moves, item = item, ability = ability))!!
        val zardY = m("charizard", "heatwave", "solarbeam", item = "charizarditey")
        val claw = m("clawitzer", "waterpulse", "darkpulse", ability = "megalauncher")
        val tar = m("tyranitar", "rockslide", ability = "sandstream")
        assertEquals(Weather.SUN, duelWeather(claw, zardY))
        assertEquals(Weather.SUN, duelWeather(zardY, claw))
        // Both set one: the slower setter's ability goes last and stays.
        assertEquals(Weather.SAND, duelWeather(tar, zardY))
        assertEquals(Weather.NONE, duelWeather(m("altaria", "dracometeor", ability = "cloudnine"), zardY))
        // Water Pulse is halved in Mega Charizard Y's sun: the hit is weaker than with no weather.
        val inSun = bestDuelHit(data, claw, zardY, doubles = true)!!
        assertNotNull(inSun)
        val water = data.movesById.getValue("waterpulse")
        val sunHit = calcMoveDamage(claw.attacker, zardY.defender, water, Field(doubles = true, weather = Weather.SUN), data.typeChart).maxPercent
        val dryHit = calcMoveDamage(claw.attacker, zardY.defender, water, Field(doubles = true), data.typeChart).maxPercent
        assertTrue("sun $sunHit vs none $dryHit", sunHit < dryHit * 0.6)
    }

    @Test fun metaShiftNoteNamesTheRiser() {
        val now = shiftSnapshot(brain, owner, "2026-12-27")
        // Sneasler was #9 a day ago and the team scored 3 more: the note names it and its duels.
        val sneasler = brain.threats.first { it.id == "sneasler" }
        val prev = now.copy(day = "2026-12-26", total = now.total + 3.0, ranks = now.ranks + ("sneasler" to 9))
        val note = metaShiftNote(brain, owner, prev, now)
        println("META SHIFT | ${note?.let { shiftHead(it) { d -> d } + ": " + it.cause }}")
        assertNotNull(note)
        assertEquals("sneasler", note!!.threatId)
        val ms = brain.membersOf(owner)
        val k = brain.threats.indexOf(sneasler)
        val beat = ms.count { it.cellsOn(ms, true, true)[k] <= 0.0 }
        assertTrue(note.cause, "beats $beat of your 6" in note.cause)
        assertNull("an edited team starts over", metaShiftNote(brain, owner, prev.copy(key = "other"), now))
        assertNull("a small move is noise", metaShiftNote(brain, owner, prev.copy(total = now.total + 0.5), now))
    }

    companion object {
        val SpreadKinds = listOf(SpreadGoal.Survive::class, SpreadGoal.Outspeed::class, SpreadGoal.Ko::class)

        /** Every usable team of the bundled tournament file, as the New team cores read them. */
        fun isMegaSlot(s: app.pokihelp.core.data.TeamSlot) = app.pokihelp.feature.teams.battleSpecies(data, s)?.isMega == true

        fun coachTeams(): List<MetaTeam> = topTournamentTeams(MetaBrainFixture.tournaments, data, n = Int.MAX_VALUE).map { it.team }
    }
}
