package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.ImproveOwnerTeamTest.Companion.ownerTeam
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The meta-led score parts (owner 2026-12-26): weights, the conditional parts, benchmarks and the pairing data. */
class MetaScoringTest {
    private val brain = MetaBrainFixture.brain
    private fun part(slots: List<app.pokihelp.core.data.TeamSlot>, p: Part, b: DefaultTeamBrain = brain) = b.score(slots).parts.first { it.part == p }

    @Test fun eachColumnSumsTo100() {
        for (doubles in listOf(true, false)) for (threats in listOf(true, false)) for (teams in listOf(true, false)) {
            val sum = Part.entries.sumOf { partMax(it, doubles, threats, teams) }
            assertEquals("doubles=$doubles threats=$threats teams=$teams", 100.0, sum, 1e-9)
        }
        assertEquals(0.0, partMax(Part.META_TEAMS, true, hasThreats = true, hasTeams = false), 0.0)
        assertTrue("the meta parts lead a Doubles score", listOf(Part.THREATS, Part.META_TEAMS, Part.PAIR_PLAY, Part.DISRUPTION, Part.INTIMIDATE, Part.FAKE_OUT, Part.TYPE_BALANCE).sumOf { partMax(it, true, true) } >= 60.0)
    }

    @Test fun threatWeightsFollowRankOnlyAndFallSmoothly() {
        assertEquals(1.0, threatWeight(0), 1e-9)
        assertEquals(0.5, threatWeight(12), 1e-9)
        assertEquals(0.25, threatWeight(24), 1e-9)
        assertTrue((1 until 50).all { threatWeight(it) < threatWeight(it - 1) })
        // With the Top 50, the rare #41-50 together weigh about a tenth of the #1-10, and the top 20 still hold most of the weight.
        val top10 = (0 until 10).sumOf(::threatWeight)
        val rare = (40 until 50).sumOf(::threatWeight)
        assertTrue("ranks 41-50 $rare vs 1-10 $top10", rare < top10 * 0.15)
        assertTrue((0 until 20).sumOf(::threatWeight) > (0 until 50).sumOf(::threatWeight) * 0.7)
    }

    @Test fun noWeatherIsNoPenaltyForATeamThatNeedsNone() {
        val field = part(ownerTeam, Part.FIELD)
        assertEquals(field.max, field.points, 1e-9)
        assertTrue(field.reasons.any { it.text == "No weather or terrain: none needed" })
        // Chlorophyll with nobody setting sun does cost.
        val venusaur = ownerTeam.toMutableList().also { it[5] = mon("venusaur", "gigadrain", "sludgebomb", "protect", "sleeppowder", ability = "chlorophyll") }
        assertTrue(part(venusaur, Part.FIELD).points < field.max)
    }

    @Test fun disruptionCountsAgainstTheMetasSettersAndFakeOutIsATool() {
        val none = ownerTeam.toMutableList().also { it[2] = it[2].copy(moves = listOf("spiritbreak", "partingshot", "reflect", "lightscreen"))
            it[3] = it[3].copy(moves = listOf("psychic", "helpinghand", "hypervoice", "protect"))
        }
        val d0 = part(none, Part.DISRUPTION)
        assertEquals(0.0, d0.points, 1e-9)
        assertTrue(d0.reasons.single().text, d0.reasons.single().text.startsWith("No Taunt, Encore, Haze or Fake Out vs "))
        val fakeOut = none.toMutableList().also { it[2] = ownerTeam[2] } // Grimmsnarl's
        val one = part(fakeOut, Part.DISRUPTION)
        assertTrue(one.points > d0.points)
        // A slow team's own Trick Room ends theirs (0.66.0).
        assertTrue(part(ownerTeam, Part.DISRUPTION).points > one.points)
        // Farigiraf's Imprison blocks Trick Room: it knows Trick Room itself.
        val two = fakeOut.toMutableList().also { it[3] = it[3].copy(moves = listOf("trickroom", "imprison", "psychic", "protect")) }
        assertTrue(part(two, Part.DISRUPTION).points > one.points)
    }

    /** 2026-12-26 effect table: a move claims only its own effect. Haze clears boosts, never Tailwind; Imprison needs Trick Room of its own. */
    @Test fun disruptionMovesClaimOnlyTheirOwnEffect() {
        val b = MetaBrainFixture.brain
        val haze = b.member(BrainFixtures.mon("primarina", "moonblast", "hypervoice", "protect", "haze"))!!
        assertEquals(setOf(StopEffect.BOOSTS), stopEffects(haze))
        val imprisonAlone = b.member(BrainFixtures.mon("hatterene", "imprison", "psychic", "dazzlinggleam", "protect"))!!
        assertTrue(stopEffects(imprisonAlone).isEmpty())
        val withHaze = ownerTeam.toMutableList().also { it[5] = it[5].copy(moves = listOf("moonblast", "hypervoice", "protect", "haze")) }
        val line = part(withHaze, Part.DISRUPTION).reasons.first().text
        // Each tool names only what its own move stops: Haze never stops Tailwind or Trick Room, Fake Out never a boost.
        for (part in line.substringAfter(": ").substringBefore(";").split(", ")) {
            val what = part.substringAfter(" vs ", "")
            if ("'s Haze vs" in part) assertFalse(line, "Tailwind" in what || "Trick Room" in what)
            if ("'s Fake Out vs" in part) assertFalse(line, listOf("Calm Mind", "Dance", "Nasty Plot", "Swords").any { it in what })
        }
    }

    @Test fun aSetterWithoutCoverLosesTurnOneSupportArmorTailIsHalf() {
        val noFake = ownerTeam.toMutableList().also { it[2] = it[2].copy(moves = listOf("spiritbreak", "partingshot", "reflect", "lightscreen")) }
        val half = part(noFake, Part.FAKE_OUT)
        assertEquals(half.max / 2, half.points, 1e-9) // Farigiraf's Armor Tail
        val full = part(ownerTeam, Part.FAKE_OUT) // Grimmsnarl's Fake Out covers Trick Room
        assertEquals(full.max, full.points, 1e-9)
        assertTrue(full.reasons.single().text, "covers Farigiraf's Trick Room" in full.reasons.single().text)
    }

    @Test fun intimidateCostsOnlyWhenPhysicalThreatsAreThinlyAnswered() {
        val p = part(ownerTeam, Part.INTIMIDATE)
        val line = p.reasons.single()
        if (p.points < p.max) assertTrue(line.text, line.text.startsWith("No Intimidate: few good answers to "))
        else assertTrue(line.text, line.key == "intimidate:fine")
    }

    @Test fun theOwnersTeamHasATrickRoomWindow() {
        val win = part(ownerTeam, Part.WIN_CONDITION)
        assertEquals(win.max, win.points, 1e-9)
        assertTrue(win.reasons.single().text, win.reasons.single().text.startsWith("Trick Room window: Farigiraf sets it for "))
        assertEquals(Archetype.TRICK_ROOM, archetypeOf(BrainFixtures.data, ownerTeam))
    }

    @Test fun topTeamsBringTheirBestFour() {
        val teams = part(ownerTeam, Part.META_TEAMS)
        assertTrue(brain.metaTeamRefs.isNotEmpty())
        teams.reasons.filter { it.points < 0 }.forEach { assertTrue(it.text, it.text.startsWith("Bring ") && " vs " in it.text) }
    }

    /**
     * Meta-proof (coordinator 2026-12-27): the Top teams part plays every member of the top tournament teams with its own set, also the
     * ones outside the user's Top N, so a team tuned to the Top 10 still has to beat the teams that won events.
     */
    @Test fun topTeamsPartPlaysMembersOutsideTheTopN() {
        val top10 = MetaBrainFixture.brainAt(10)
        val proof = top10.metaProof!!
        assertTrue(proof.foes.any { f -> top10.threats.none { it.id == f.id } })
        assertEquals(top10.context.metaTeams.size, top10.metaTeamRefs.size)
        top10.metaTeamRefs.forEach { ref -> assertTrue(ref.name, ref.members.size >= 5) }
        val v = top10.scorer.metaProofValue(top10.membersOf(ownerTeam))
        assertEquals(part(ownerTeam, Part.META_TEAMS, top10).let { it.points / it.max }, v, 1e-9)
    }

    @Test fun oneDefensePointIsNoBenchmarkButSpeedLinesAre() {
        val meganium = ownerTeam[0]
        assertTrue(benchmarks(brain, meganium, meganium.copy(sp = Stats(2, 0, 2, 32, 0, 30)), trickRoom = false).isEmpty())
        val heatran = ownerTeam[4]
        val fast = heatran.copy(sp = Stats(0, 0, 2, 32, 0, 32))
        val lines = benchmarks(brain, heatran, fast, trickRoom = false, limit = 5)
        assertTrue(lines.toString(), lines.any { it.startsWith("Outspeeds ") })
    }

    @Test fun koWords() {
        assertEquals("OHKO", koWord(1))
        assertEquals("3HKO", koWord(3))
        assertEquals("no KO", koWord(null))
    }

    @Test fun tournamentNamesShortenForReasonLines() {
        assertEquals("2nd · Friday Fight Night 84", shortTeamName("2nd · Friday Fight Night 84! \$50 Prize & Team Report M-D"))
        assertEquals("3rd · Maddo's Cup #14", shortTeamName("3rd · Maddo's Cup #14 | 100€ for the Winner | Reg M-D"))
        assertEquals("Sun", shortTeamName("Sun"))
        assertEquals("4th · VGC Trainer School", shortTeamName("4th · VGC Trainer School; Winter Series Finals")) // no mark left at the cut
    }

    @Test fun smogonTeammatesBecomeRanksWithMegasAsTheirTeamSpecies() {
        val mates = brain.context.usageFor("farigiraf")!!.teammates
        assertEquals("incineroar", mates.first())
        assertTrue(mates.toString(), "charizard" in mates && "charizardmegay" !in mates)
    }

    @Test fun pairedPartnersComeFromTeammateRanksAndTournamentTeams() {
        val paired = pairedPartners(brain, ownerTeam, 5, 4)
        paired.forEach { println("${it.slot.speciesId} ${it.points} | ${it.source}") }
        assertTrue(paired.isNotEmpty())
        assertTrue(paired.all { "teammates #" in it.source || "top tournament teams" in it.source })
        assertTrue("never a team member", paired.none { p -> ownerTeam.any { it.speciesId == p.slot.speciesId } })
        // Item Clause and one Mega: no item a teammate holds, no second Mega Stone.
        val held = ownerTeam.filterIndexed { i, _ -> i != 5 }.mapNotNull { it.item }
        assertTrue(paired.none { it.slot.item in held || it.slot.item in brain.megaStones })
    }
}
