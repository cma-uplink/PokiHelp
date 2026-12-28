package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The guided build (guided spec G1) on the worked check: a Mega Camerupt anchor (Water ×4, Ground ×2) must be offered real Water and
 * Ground switch-ins (Pelipper, Dragonite, a bulky Grass type) and/or a redirector in step 3, and a Trick Room setter in step 4, every
 * reason in battle terms. Prints each step for the report.
 */
class GuidedBuildTest {
    private val b = MetaBrainFixture.brain
    private val g by lazy { GuidedBuild(b) }
    private val anchorSlot by lazy { g.anchorSlot("cameruptmega")!! }
    private val anchor by lazy { b.member(anchorSlot)!! }
    private fun team(vararg more: TeamSlot) = (listOf(anchorSlot) + more + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

    private fun print(label: String, picks: List<GuidedPick>) {
        println("  $label:")
        picks.forEach { p -> println("    ${p.candidate.slot.speciesId} [${p.candidate.slot.ability}, ${p.candidate.slot.item}] gain ${"%+.1f".format(p.gain)} key ${p.key}"); p.reasons.forEach { println("      - ${it.text}") } }
    }

    @Test fun cameruptAnchorReadsAsAPlayerWould() {
        println("Anchor: ${anchorSlot.speciesId} ${anchorSlot.item} ${anchorSlot.ability} ${anchorSlot.moves} plan ${guidedPlan(anchor)}")
        assertEquals("cameruptite", anchorSlot.item)
        assertEquals(SpeedPlan.TRICK_ROOM, guidedPlan(anchor))
        val cover = g.cover(anchor)
        guidedCoverLines(cover).forEach { println("  cover: ${it.text}") }
        assertTrue(cover.attacks.map { it.first }.containsAll(listOf("Fire", "Ground")))
        val spots = g.weakSpots(anchor)
        guidedWeakLines(spots, b.threats.size).forEach { println("  weak: ${it.text}") }
        // Water ×4 is the weakness most top foes carry (Basculegion's Wave Crash, Pelipper's Weather Ball in its own rain).
        assertEquals(spots.map { it.type to it.hits.size }.toString(), "Water", spots.first().type)
        spots.flatMap { it.hits }.forEach { h -> assertTrue("${h.attack.id} live for ${h.threat.member.id}", liveMove(b, h.threat.member, h.attack.id)) }

        val switchIns = g.picks(team(), GuidedLane.SWITCH_IN)
        val pulls = g.picks(team(), GuidedLane.PULL_AWAY)
        print("Switch in", switchIns)
        print("Pull it away", pulls)
        val modes = g.picks(team(), GuidedLane.SPEED)
        print("Speed mode", modes)
        // Rain beside Camerupt (coordinator 2026-12-27, redesign's weatherClash): never offered outside the switch-in lane; there at
        // most one, last, with the cost as its own line ("Drizzle: rain halves Camerupt's Heat Wave and powers Water moves into it").
        val peli = MetaBrainFixture.usualSets["pelipper"]?.let(b::member)
        if (peli != null) println("  pelipper (${peli.ability}) clash: ${weatherClash(b, listOf(anchorSlot, peli.slot), anchor)}, roles ${peli.roles}")
        fun clashes(p: GuidedPick) = weatherClash(b, listOf(anchorSlot, p.candidate.slot), anchor)
        (pulls + modes).forEach { assertTrue("${it.candidate.slot.speciesId} rain/sun against Camerupt", !clashes(it)) }
        switchIns.dropLast(1).forEach { assertTrue("${it.candidate.slot.speciesId} weather ranks last", !clashes(it)) }
        switchIns.filter(::clashes).forEach { p -> assertTrue(p.reasons.toString(), p.reasons.any { it.key == "guided:weather" && it.tone == Tone.WARN && it.text.contains("halves Mega Camerupt's Heat Wave") }) }
        val support = g.picks(team(), GuidedLane.SUPPORT)
        print("Support", support)
        support.forEach { assertTrue("${it.candidate.slot.speciesId} rain/sun against Camerupt", !clashes(it)) }
        assertTrue("switch-ins offered", switchIns.isNotEmpty())
        // Every switch-in safely takes a Water or Ground attack that 2HKOs Camerupt, from the calc.
        switchIns.forEach { p -> assertTrue(p.reasons.toString(), p.reasons.any { it.text.startsWith("Switches into ") }) }
        val ids = (switchIns + pulls).map { it.candidate.slot.speciesId }
        val real = setOf("pelipper", "dragonite", "rillaboom", "sinistcha", "venusaur", "milotic", "amoonguss", "indeedeef", "gastrodon", "politoed")
        assertTrue("real Water+Ground answers: $ids", ids.any { it in real })
        (switchIns + pulls).flatMap { it.reasons }.forEach { assertTrue(it.text, !isChecklistReason(it.text)) }

        assertTrue("a Trick Room setter", modes.isNotEmpty() && modes.all { p -> b.member(p.candidate.slot)!!.roles.contains(Role.TRICK_ROOM) })
    }

    /** Owner 2026-12-27: step 3 offered a Jolly Gyarados first beside Camerupt; a pick that can fit Trick Room comes with its slow set. */
    @Test fun stepThreeFollowsTheAnchorsTrickRoom() {
        for (lane in listOf(GuidedLane.SWITCH_IN, GuidedLane.PULL_AWAY, GuidedLane.FILL)) {
            val picks = g.picks(team(), lane)
            println("  $lane:")
            picks.forEach { p -> val s = p.candidate.slot; println("    ${s.speciesId} ${s.nature} spe ${s.sp.spe} ${s.item} ${s.moves.filterNotNull()} key ${p.key}"); p.reasons.forEach { println("      - ${it.text}") } }
            val misfit = picks.map { guidedSpeedMisfit(b.member(it.candidate.slot)!!, SpeedPlan.TRICK_ROOM) }
            assertTrue("$lane top pick fits Trick Room", misfit.firstOrNull() != true)
            assertEquals("$lane: fitting picks first", misfit.sortedBy { it }, misfit)
            picks.zip(misfit).filter { it.second }.forEach { (p, _) -> assertTrue(p.reasons.toString(), p.reasons.any { it.key == "guided:speed" && it.text == "Fast: for after Trick Room ends" }) }
            // A mid-speed pick comes as its Trick Room set: a −Speed nature and 0 Speed points.
            picks.map { it.candidate.slot }.filter { s -> b.member(s)!!.let { it.planSpeed in (SLOW_BASE_SPEED + 1) until TRICK_ROOM_TOO_FAST && Role.TRICK_ROOM !in it.roles && !it.scarf } }
                .forEach { s -> assertTrue("${s.speciesId} ${s.nature} ${s.sp.spe}", s.nature.minus == app.pokihelp.core.domain.Stat.SPE && s.sp.spe == 0) }
        }
    }

    @Test fun stepFiveNamesWhatTheTeamLacksAndAutoFillsTheRest() {
        val mode = g.picks(team(), GuidedLane.SPEED).first().candidate.slot
        val sw = g.picks(team(mode), GuidedLane.SWITCH_IN).first().candidate.slot
        val two = team(mode, sw)
        val needs = g.needs(two)
        guidedNeedLines(b.data, needs).forEach { println("  need: ${it.text}") }
        print("Fill", g.picks(two, GuidedLane.FILL))
        val full = g.autoRest(two)
        assertNotNull(full)
        full!!
        println("  auto: ${full.map { it.speciesId }} ${b.score(full).grade} ${"%.1f".format(b.score(full).total)}")
        assertEquals(TEAM_SIZE, full.count { it.speciesId != null })
        assertEquals(two.take(3).map { it.speciesId }, full.take(3).map { it.speciesId })
        assertTrue("no rain or sun against Camerupt: ${full.map { it.ability }}", !weatherClash(b, full, anchor))
    }
}
