package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.brainMetaTeams
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.meta.usableMetaTeam
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFactory
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Part
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.TAILWIND_FAST
import app.pokihelp.core.domain.brain.TeamScorer
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.brain.partMax
import app.pokihelp.core.domain.brain.speedPlan
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * "Fits my team" 2.0 (spec 2026-12-24) on the owner's Trick Room team: Farigiraf (Trick Room), slot 2 empty, Clawitzer, Meganium,
 * Incineroar and Mega Slowbro. The sets are common ones (Farigiraf's and Incineroar's are the ladder's top moves).
 */
class FitsMyTeamTest {
    private val data = RealData.data
    private val file = parseTournamentFile(File("src/test/resources/meta/real_tournaments_2026-12-21.json").readText())
    private val brain = BrainFactory.create(BrainContext(data, true, emptyList(), brainMetaTeams(file, null).first.filter { usableMetaTeam(it, data) }))
    private val shares = usageShares(parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()).doubles)

    private val owner = listOf(
        TeamSlot("farigiraf", "armortail", "sitrusberry", sp = Stats(32, 0, 2, 0, 32, 0), moves = listOf("trickroom", "helpinghand", "psychic", "protect")),
        TeamSlot(),
        TeamSlot("clawitzer", "megalauncher", "lifeorb", sp = Stats(32, 0, 2, 32, 0, 0), moves = listOf("waterpulse", "aurasphere", "darkpulse", "protect")),
        TeamSlot("meganium", "overgrow", "leftovers", sp = Stats(32, 0, 2, 32, 0, 0), moves = listOf("gigadrain", "dazzlinggleam", "helpinghand", "protect")),
        TeamSlot("incineroar", "intimidate", "chopleberry", sp = Stats(32, 32, 0, 0, 2, 0), moves = listOf("fakeout", "partingshot", "flareblitz", "darkestlariat")),
        TeamSlot("slowbro", "owntempo", "slowbronite", sp = Stats(32, 0, 2, 32, 0, 0), moves = listOf("scald", "psychic", "slackoff", "protect")),
    )

    private val others: List<Member> = owner.mapNotNull { memberFacts(data, it) }
    private val scorer = TeamScorer(data, true, emptyList())
    private fun mon(id: String, ability: String?, vararg moves: String) = memberFacts(data, TeamSlot(id, ability, moves = moves.toList()))!!

    @Test fun ownerTeamSetsAreLegal() {
        owner.filter { it.speciesId != null }.forEach { s -> assertEquals(s.speciesId, s.moves.size, memberFacts(data, s)!!.moves.size) }
    }

    @Test fun ownerTeamTopTenAndTiming() {
        fitNumbers(brain, owner.without(1), 1, usage = shares) {} // warm up
        val times = (1..3).map { val t0 = System.nanoTime(); fitNumbers(brain, owner.without(1), 1, usage = shares) {}; (System.nanoTime() - t0) / 1_000_000 }
        val fits = fitNumbers(brain, owner.without(1), 1, usage = shares) {}
        println("TIMING fitNumbers owner team ms=$times median=${times.sorted()[1]}")
        fits.entries.take(10).forEachIndexed { i, (id, n) -> println("TOP ${i + 1} $id ${n.value} ${n.notes.map { it.text }}") }
    }

    @Test fun theOwnersTeamIsATrickRoomTeamWithFourStackedTypes() {
        assertEquals(SpeedPlan.TRICK_ROOM, speedPlan(others)) // Farigiraf sets it; Farigiraf, Clawitzer, Incineroar and Slowbro are slow
        // Electric and Grass hit Clawitzer and Mega Slowbro; Bug hits Farigiraf, Meganium and Mega Slowbro; Dark hits Farigiraf and Mega Slowbro.
        assertEquals(listOf("Electric", "Grass", "Bug", "Dark"), stackedTypes(others).map { ALL_TYPES[it] })
    }

    @Test fun underTrickRoomSlowFitsFastWarnsAndIcyWindEarnsNothing() {
        fun fit(m: Member) = speedFit(m, others, SpeedPlan.TRICK_ROOM, scorer, 12.0)
        val torkoal = fit(mon("torkoal", "drought", "heatwave")) // base Speed 20
        assertEquals(3.0, torkoal.points, 1e-9)
        assertEquals(listOf("Slow: moves first under Trick Room"), torkoal.good.map { it.text })
        assertNull(torkoal.warn)
        val tatsugiri = fit(mon("tatsugiri", "commander", "icywind", "dracometeor")) // 82: neutral, and Icy Wind helps the foe here
        assertEquals(0.0, tatsugiri.points, 0.0)
        assertTrue(tatsugiri.good.isEmpty())
        assertNull(tatsugiri.warn)
        val garchomp = fit(mon("garchomp", "roughskin", "earthquake")) // 102
        assertEquals(0.0, garchomp.points, 0.0)
        assertEquals(Reason("speed:toofast", "Too fast for Trick Room", -3.0, Tone.WARN), garchomp.warn)
        val talonflame = fit(mon("talonflame", "galewings", "tailwind")) // fast and Tailwind: nothing for this team
        assertEquals(0.0, talonflame.points, 0.0)
        assertEquals("Too fast for Trick Room", talonflame.warn?.text)
        val hatterene = fit(mon("hatterene", "magicbounce", "trickroom")) // 29 and a second setter: the backup brings the part to full
        assertEquals(6.0, hatterene.points, 1e-9)
        assertEquals(listOf("Backup Trick Room", "Slow: moves first under Trick Room"), hatterene.good.map { it.text })
    }

    @Test fun underTailwindFastFitsAndTrickRoomClashes() {
        val team = listOf(mon("whimsicott", "prankster", "tailwind"), mon("garchomp", "roughskin", "earthquake"), mon("kingambit", "defiant", "ironhead"))
        assertEquals(SpeedPlan.TAILWIND, speedPlan(team))
        fun fit(m: Member) = speedFit(m, team, SpeedPlan.TAILWIND, scorer, 12.0)
        val dragapult = fit(mon("dragapult", "clearbody", "dragondarts"))
        assertEquals(3.0, dragapult.points, 1e-9)
        assertEquals(listOf("Fast: makes the most of Tailwind"), dragapult.good.map { it.text })
        val talonflame = fit(mon("talonflame", "galewings", "tailwind")) // Prankster Tailwind is 1.2, so the backup only tops it up
        assertEquals(12.0 * (1.0 - 0.75 * 1.2) + 3.0, talonflame.points, 1e-9)
        assertEquals(listOf("Backup Tailwind", "Fast: makes the most of Tailwind"), talonflame.good.map { it.text })
        val hatterene = fit(mon("hatterene", "magicbounce", "trickroom"))
        assertEquals(0.0, hatterene.points, 0.0)
        assertEquals("Trick Room clashes with Tailwind", hatterene.warn?.text)
        assertEquals(Tone.WARN, hatterene.warn?.tone)
    }

    @Test fun aSwitchInNamesTheTypesItTakesAndWhoItHelps() {
        // Heatran resists Bug (3 weak) and Grass (2 weak) 4×: 0.75 answers each, per member weak.
        val (credit, line) = switchIn(mon("heatran", "flashfire", "heatwave"), others)
        assertEquals(SWITCH_IN_POINTS * (0.75 * 3 + 0.75 * 2), credit, 1e-9)
        assertEquals("Takes Bug and Grass for 4 of your team", line?.text) // Farigiraf, Meganium, Slowbro (Bug); Clawitzer (Grass)
        assertEquals(Tone.GOOD, line?.tone)
        // An ability immunity counts: Sap Sipper makes Azumarill immune to Grass. Bug and Dark it resists (Fairy).
        val azumarill = mon("azumarill", "sapsipper", "liquidation")
        assertEquals("Takes Grass and Bug for 4 of your team", switchIn(azumarill, others).second?.text)
        assertEquals(SWITCH_IN_POINTS * (1.0 * 2 + 0.5 * 3 + 0.5 * 2), switchIn(azumarill, others).first, 1e-9)
        // It is weak to Electric like 2 of them: a warning with the count, it included.
        assertEquals(Reason("cost:Electric", "Also weak to Electric (3 of 6)", -THIRD_WEAK_COST, Tone.WARN), costOf(azumarill, others))
        assertEquals("Also weak to Bug (4 of 6)", costOf(mon("rillaboom", "grassysurge", "woodhammer"), others)?.text)
        // Nothing stacked taken, nothing earned.
        assertEquals(0.0 to null, switchIn(mon("snorlax", "thickfat", "bodyslam"), others).let { (c, r) -> c to r?.text }) // Normal: neutral to all four
    }

    @Test fun gapsAreNamedAndASameTypeMoveCountsMore() {
        // Nothing on the owner's team hits Electric, Flying or Fairy super-effectively.
        val covMax = 14.0
        val chomp = gapHits(mon("garchomp", "roughskin", "earthquake", "rockslide"), others, data, covMax)
        assertEquals("Hits Electric and Flying, your two gaps", chomp.reason?.text) // the same-type move's gap first
        assertEquals(GAP_POINTS * (STAB_GAP + COVERAGE_GAP), chomp.points, 1e-9)
        assertEquals(2 * covMax / 18 * 0.5, chomp.gradeShare, 1e-9) // what the grade gave: neutral to super-effective, half a type each
        val slide = gapHits(mon("garchomp", "roughskin", "rockslide"), others, data, covMax)
        assertEquals("Hits Flying, your gap", slide.reason?.text)
        assertEquals(GAP_POINTS * COVERAGE_GAP, slide.points, 1e-9)
        val raichu = gapHits(mon("raichu", "lightningrod", "thunderbolt"), others, data, covMax)
        assertEquals("Hits Flying, your gap", raichu.reason?.text)
        assertTrue(raichu.points > slide.points) // a same-type Thunderbolt beats a coverage Rock Slide
        assertEquals("Hits Electric, Flying and 1 more of your gaps", gapHits(mon("garchomp", "roughskin", "earthquake", "rockslide", "ironhead"), others, data, covMax).reason?.text)
        assertNull(gapHits(mon("incineroar", "intimidate", "flareblitz"), others, data, covMax).reason)
        assertNull(gapHits(mon("garchomp", "roughskin", "rockslide"), emptyList(), data, covMax).reason) // no team moves yet: no gaps to name
    }

    @Test fun aRowShowsOneReasonAndTheWhyPopUpTheRest() {
        val good1 = Reason("a", "A", 3.0, Tone.GOOD)
        val good2 = Reason("b", "B", 2.0, Tone.GOOD)
        val warn = Reason("w", "W", -5.0, Tone.WARN)
        assertEquals(good1, rowReason(listOf(good1, good2, warn)))
        assertEquals(warn, rowReason(listOf(warn))) // a row that only costs says what
        assertNull(rowReason(emptyList()))
        assertEquals(listOf("W", "B"), whyLines(listOf(good1, good2, warn))) // the fall first, then what the row had no room for
        assertEquals("1 more form", formsLabel(1))
        assertEquals("2 more forms", formsLabel(2))
        // Every row of the owner's list has at most two good notes and one warning, last.
        fitNumbers(brain, owner.without(1), 1, usage = shares) {}.forEach { (id, n) ->
            val warns = n.notes.count { it.tone == Tone.WARN || it.tone == Tone.BAD }
            assertTrue(id, n.notes.size - warns <= 2 && warns <= 1)
            if (warns == 1) assertTrue(id, n.notes.last().tone == Tone.WARN || n.notes.last().tone == Tone.BAD)
        }
    }

    @Test fun neighboursGiveDifferentReasonsAndEveryCostIsMarked() {
        fun good(text: String) = Reason("k", text, 1.0, Tone.GOOD)
        val warn = Reason("w", "Third weak to Ice", -2.0, Tone.WARN)
        val rows = rowReasons(listOf("a" to listOf(good("Hits Fairy"), good("Fake Out")), "b" to listOf(good("Hits Fairy"), good("Slows foes"), warn), "c" to listOf(good("Hits Fairy")), "d" to listOf(warn), "e" to emptyList()))
        assertEquals(RowReason("Hits Fairy", null), rows["a"])
        assertEquals(RowReason("Slows foes", "Third weak to Ice"), rows["b"])
        assertEquals(RowReason("Hits Fairy", null), rows["c"]) // nothing else to say: the same words again
        assertEquals(RowReason("Third weak to Ice", "Third weak to Ice"), rows["d"])
        assertEquals(RowReason(null, null), rows["e"])
        // The pop-up then says the reason the row left out, not the one it shows.
        assertEquals(listOf("Third weak to Ice", "Hits Fairy"), whyLines(listOf(good("Hits Fairy"), good("Slows foes"), warn), "Slows foes"))
    }

    @Test fun formsThatReadTheSameFoldIntoTheBestOne() {
        fun row(id: String, gain: Double, text: String, mega: Boolean = false) =
            FitRow(data.speciesById.getValue(id), gain, gain, listOf(Reason("k", text, 1.0, Tone.GOOD)), mega = mega)
        val folds = foldForms(listOf(row("tatsugiridroopy", 4.7, "A"), row("tatsugiri", 4.7, "A"), row("tatsugiristretchy", 4.5, "A"), row("rotomwash", 5.0, "B"), row("rotomheat", 5.0, "C")))
        assertEquals(mapOf("tatsugiri" to listOf("tatsugiridroopy", "tatsugiristretchy")), folds.forms)
        assertEquals(mapOf("tatsugiridroopy" to "tatsugiri", "tatsugiristretchy" to "tatsugiri"), folds.into)
        // A Mega build never folds with a base form; other reasons never fold.
        assertTrue(foldForms(listOf(row("tatsugiri", 5.0, "A"), row("tatsugiridroopy", 4.0, "A", mega = true))).into.isEmpty())
        assertTrue(foldForms(listOf(row("tatsugiri", 5.0, "A"), row("tatsugiridroopy", 5.0, "B"))).into.isEmpty())
        // The list hides a folded form while its row is shown, and shows it when only it is left (a filter).
        val roster = app.pokihelp.feature.teams.teamRoster(data)
        val numbers = linkedMapOf("tatsugiri" to PickNumber("+4.7", forms = listOf("tatsugiridroopy")), "tatsugiridroopy" to PickNumber("+4.7", foldedInto = "tatsugiri"))
        val none = app.pokihelp.core.domain.ParsedQuery("", emptyList())
        val ids = pickRows(roster, numbers, none, emptySet(), null).map { it.id }
        assertEquals("tatsugiri", ids.first())
        assertFalse("tatsugiridroopy" in ids)
        assertEquals(listOf("tatsugiridroopy"), pickRows(roster, numbers, none, emptySet(), setOf("tatsugiridroopy")).map { it.id })
    }

    /**
     * The owner's expectation (spec): Icy Wind users lose their speed-control credit; slow Pokémon that take the team's stacked types
     * or hit its gaps rise; no fast Tailwind Pokémon in the top 10; Tatsugiri once, with "+2 forms"; every "+N" adds up from its parts.
     */
    @Test fun theOwnersTopTenReadsTheTeam() {
        val fits = fitNumbers(brain, owner.without(1), 1, usage = shares) {}
        val fill = brain.fillGaps(owner, limit = Int.MAX_VALUE).let { it.owned + it.notOwned }.associateBy { it.candidate.speciesId }
        fun member(id: String) = memberFacts(data, fill.getValue(id).candidate.slot)!!
        // No speed-control line under Trick Room but the plan's own ("Icy Wind: your first spread move" is a spread move, and stays).
        // A fast pick the brain gives an Iron Ball (owner 2026-12-25) says so.
        val speedLines = fits.values.flatMap { it.notes }.filter { it.key.startsWith("speed") }.map { it.text }.toSet()
        val planLines = setOf("Slow: moves first under Trick Room", "Too fast for Trick Room", "Backup Trick Room", "Iron Ball halves its Speed for Trick Room")
        assertTrue(speedLines.toString(), speedLines.all { it in planLines })
        // Icy Wind users: Tatsugiri (82) gets no Speed control points; Spiritomb (35) only the slow fit.
        assertTrue(fits.getValue("tatsugiri").parts.none { it.part == Part.SPEED_CONTROL })
        assertEquals(partMax(Part.SPEED_CONTROL, true, true) / 4, fits.getValue("spiritomb").parts.first { it.part == Part.SPEED_CONTROL }.points, 1e-9)
        val ten = fits.filterValues { it.foldedInto == null }.keys.take(10)
        val members = ten.map(::member)
        assertTrue(ten.toString(), members.none { Role.TAILWIND in it.roles && it.form.baseStats.spe >= TAILWIND_FAST })
        // 2026-12-27 accuracy in duels: foes' misses make Sneasler and Garchomp beat a little more, and one slow pick drops to 11th.
        assertTrue(ten.toString(), members.count { it.form.baseStats.spe <= SLOW_BASE_SPEED } >= 5)
        assertTrue(ten.toString(), ten.count { id -> fits.getValue(id).notes.any { it.key.startsWith("weak:") || it.key.startsWith("gap:") } } >= 8)
        // Tatsugiri, -Droopy and -Stretchy read the same: one row, "+2 forms".
        val tatsugiri = fits.filterKeys { data.speciesById.getValue(it).baseSpecies == "tatsugiri" }
        assertEquals(1, tatsugiri.count { it.value.foldedInto == null })
        assertEquals(2, tatsugiri.values.first { it.foldedInto == null }.forms.size)
        // The breakdown adds up to the points shown.
        fits.forEach { (id, n) -> assertEquals(id, shownPoints(n.parts.sumOf { it.points }), n.value.replace('−', '-').removePrefix("+").toDouble(), 1e-9) }
    }
}

/** Slot [i] free: what the other five need. */
internal fun List<app.pokihelp.core.data.TeamSlot>.without(i: Int) = mapIndexed { j, s -> if (j == i) app.pokihelp.core.data.TeamSlot() else s }
