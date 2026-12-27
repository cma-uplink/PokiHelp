package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Best 6 uses the picks' fit (owner 2026-12-25): the speed mode the anchor sets, Iron Ball, Cloud Nine and weather fights. The usage
 * brain reads the bundled usage file, as the app does; the plain brain (no usage) checks the search finds a setter when its builds
 * carry none. Tests pin direction, not exact picks.
 */
class BestSixFitTest {
    private val usage = BrainFixtures.usageBrain()
    private val plain = BrainFixtures.brain()

    private fun best(brain: DefaultTeamBrain, anchor: String?, must: Set<String> = emptySet()) =
        brain.bestSix(BestSixOptions(anchor = anchor, mustInclude = must, budgetMs = 20_000))

    private fun fits(brain: DefaultTeamBrain, team: BestTeam): List<PickFit> {
        val ms = brain.membersOf(team.slots)
        return ms.indices.map { i -> pickFit(data, ms.filterIndexed { j, _ -> j != i }, ms[i]) }
    }

    private fun describe(brain: DefaultTeamBrain, team: BestTeam) = brain.membersOf(team.slots).zip(fits(brain, team))
        .joinToString { (m, f) -> "${m.id}@${m.slot.item}(${m.form.baseStats.spe}) ${f.notes.map { it.text }}" }

    /** A Trick Room team: someone sets it, and a fast member holds an Iron Ball or is the fast option of a dual team. */
    private fun assertTrickRoomCoherent(brain: DefaultTeamBrain, team: BestTeam) {
        val ms = brain.membersOf(team.slots)
        val fit = fits(brain, team)
        val why = describe(brain, team)
        assertTrue(why, ms.any { Role.TRICK_ROOM in it.roles })
        // A fast setter is fine (2026-12-26): Trick Room moves last at -7 priority whatever the setter's Speed (Gengar, Porygon-Z).
        ms.indices.filter { ms[it].form.baseStats.spe >= TRICK_ROOM_TOO_FAST }.forEach { i ->
            assertTrue(why, ms[i].ironBall || Role.TRICK_ROOM in ms[i].roles || fit[i].notes.any { it.key == "fit:backup" })
        }
        assertTrue(why, fit.none { it.clashes })
    }

    @Test fun trickRoomAnchorsBuildTrickRoomTeams() {
        for (id in listOf("farigiraf", "hatterene", "torkoal")) assertTrickRoomCoherent(usage, best(usage, id))
        // No pool build sets Trick Room here: the search makes setters for a slow anchor.
        for (id in listOf("torkoal", "hatterene")) assertTrickRoomCoherent(plain, best(plain, id))
    }

    @Test fun aFastMustHaveOnATrickRoomTeamIsExplained() {
        for ((anchor, must) in listOf("hatterene" to "garchomp", "torkoal" to "salamence", "hatterene" to "gholdengo")) {
            assertTrickRoomCoherent(usage, best(usage, anchor, setOf(must)))
        }
    }

    @Test fun tailwindAnchorsBuildFastTeams() {
        for (id in listOf("whimsicott", "talonflame", "salamence")) {
            val team = best(usage, id)
            val ms = usage.membersOf(team.slots)
            val why = describe(usage, team)
            assertTrue(why, Role.TAILWIND in ms[0].roles || ms.any { Role.TAILWIND in it.roles })
            assertTrue(why, pickPlan(ms).fastMode)
            // A slow member only as a second mode: it sets Trick Room itself.
            assertTrue(why, ms.none { it.slow && Role.TRICK_ROOM !in it.roles })
            assertTrue(why, fits(usage, team).none { it.clashes })
        }
    }

    @Test fun rainAnchorsKeepTheirRain() {
        for (brain in listOf(usage, plain)) for (id in listOf("politoed", "pelipper")) {
            val team = best(brain, id)
            val ms = brain.membersOf(team.slots)
            val why = describe(brain, team)
            assertTrue(why, ms.none { it.ability in WEATHER_NEGATE })
            assertTrue(why, ms.all { m -> m.sets.keys.none { it.weather && it != FieldKind.RAIN } })
        }
    }

    @Test fun noWeatherFightOrCloudNineInAnyTestedBest6() {
        val weatherKeys = setOf("fit:negate", "fit:negated", "fit:weather")
        for (brain in listOf(usage, plain)) for (id in listOf(null, "farigiraf", "torkoal", "whimsicott", "politoed", "garchomp")) {
            val team = best(brain, id)
            assertTrue(describe(brain, team), fits(brain, team).none { f -> f.notes.any { it.key in weatherKeys } })
        }
    }

    // Garchomp is fast: its Best 6 is a fast team, not a Trick Room one it would move last in (usage: it was Trick Room before).
    @Test fun garchompAnchorStillGetsASensibleFastTeam() {
        for (brain in listOf(usage, plain)) {
            val team = best(brain, "garchomp")
            val ms = brain.membersOf(team.slots)
            val why = describe(brain, team)
            assertEquals("garchomp", team.slots[0].speciesId)
            assertTrue(why, pickPlan(ms.drop(1)) != SpeedPlan.TRICK_ROOM)
            assertTrue(why, fits(brain, team).none { it.clashes })
            assertTrue(why, ms.drop(1).any { it.takesFrom("Ice") <= 0.5 })
        }
    }

    @Test fun theSpeedModeLineShowsWhereTheFitDecided() {
        val team = best(usage, "torkoal")
        val lines = team.members.flatMap { p -> p.reasons.filter { it.key.startsWith("fit:") } }
        assertTrue(team.members.toString(), lines.any { it.text == "Slow: moves first under Trick Room" })
        team.members.forEach { p ->
            assertTrue(p.reasons.size in 1..3)
            assertTrue(p.reasons.toString(), p.reasons.count { it.key.startsWith("fit:") } <= 1)
        }
        // A fit line never warns: it says why a member is there.
        assertTrue(lines.all { it.tone == Tone.GOOD || it.tone == Tone.INFO })
    }

    @Test fun anIronBallHolderSaysWhy() {
        val team = best(usage, "hatterene", setOf("gholdengo"))
        val held = team.slots.indices.filter { team.slots[it].item == IRON_BALL }
        // 2026-12-26: redirection counts inside Turn-1 support, so the search no longer has to keep a fast redirector; any holder says why.
        assertTrue(describe(usage, team), held.size <= 1)
        held.forEach { i ->
            val m = usage.member(team.slots[i])!!
            assertTrue(m.form.baseStats.spe >= TRICK_ROOM_TOO_FAST && !m.isMega)
            val texts = team.members[i].reasons.map { it.text }
            assertTrue(texts.toString(), "Iron Ball halves its Speed for Trick Room" in texts)
            if (m.airborne) assertTrue(texts.toString(), "Iron Ball grounds it: Ground moves now hit" in texts)
        }
    }

    @Test fun ironBallOnlyReplacesAnItemNoSetReliesOn() {
        val search = BestSix(usage)
        val core = listOf(
            mon("hatterene", "trickroom", "dazzlinggleam", "psychic", "protect", item = "lifeorb", ability = "magicbounce"),
            mon("farigiraf", "trickroom", "psychic", "protect", "helpinghand", item = "sitrusberry"),
            mon("torkoal", "eruption", "heatwave", "protect", item = "charcoal", ability = "drought"),
            mon("registeel", "bodypress", "ironhead", "protect", item = "leftovers"),
            mon("goodrahisui", "dracometeor", "flashcannon", "protect", item = "assaultvest"),
        )
        for (item in IRON_BALL_KEEPS) {
            val slots = core + mon("talonflame", "bravebird", "flareblitz", "protect", "uturn", item = item)
            assertNull(item, search.ironBall(slots, emptySet()))
        }
        // Paldean Tauros, not Talonflame: grounded, Talonflame turns weak to Ground and its grade drops past the slack.
        val fixed = core + mon("taurospaldeacombat", "closecombat", "rockslide", "protect", "bulkup", item = "blackbelt", ability = "intimidate")
        assertNull(search.ironBall(fixed, setOf(5))) // a saved build's item stays
        assertEquals(5, search.ironBall(fixed, emptySet())) // a plain power item gives way
        assertNull(search.ironBall(core + mon("talonflame", "bravebird", "flareblitz", "protect", "uturn", item = "sharpbeak"), emptySet()))
        // With Tailwind on the team it is a dual team: the fast member is the fast option, no Iron Ball.
        val dual = core.take(4) + mon("whimsicott", "tailwind", "moonblast", "protect", item = "focussash", ability = "prankster") + fixed[5]
        assertNull(search.ironBall(dual, emptySet()))
    }

    // The search's fast path reads the plan from team counts and keeps a weather-neutral member's rank per plan; both must match pickFit.
    @Test fun planCountsAndNeutralRanksMatchPickFit() {
        val pool = listOf(
            mon("hatterene", "trickroom", "psychic"), mon("whimsicott", "tailwind", "moonblast", ability = "prankster"),
            mon("garchomp", "earthquake"), mon("salamence", "dragonclaw"), mon("talonflame", "bravebird"), mon("torkoal", "eruption", ability = "drought"),
            mon("politoed", "hydropump", ability = "drizzle"), mon("rayquaza".takeIf { it in data.speciesById } ?: "dragonite", "dragonclaw"),
            mon("kingambit", "kowtowcleave"), mon("rillaboom", "fakeout", "grassyglide"), mon("sinistcha", "trickroom", "matchagotcha"),
            mon("salamence", "dragonclaw", item = IRON_BALL), mon("garchomp", "earthquake", item = "choicescarf"), mon("drampa", "dracometeor", ability = "cloudnine"),
        ).map { usage.member(it)!! }
        val random = java.util.Random(7)
        repeat(300) {
            val team = pool.shuffled(random).take(2 + random.nextInt(5)).distinctBy { it.species.num }
            val counts = PlanCounts.of(team)
            team.indices.forEach { i ->
                val others = team.filterIndexed { j, _ -> j != i }
                val plan = pickPlan(others)
                assertEquals(plan, (counts - team[i]).plan)
                val full = pickFit(data, others, team[i], plan).rank
                assertEquals(full, speedFitRank(plan, team[i]) + weatherFitRank(data, others, team[i]), 1e-9)
                if (team[i].weatherNeutral) assertEquals(full, pickFit(data, emptyList(), team[i], plan).rank, 1e-9)
            }
        }
        assertTrue(pool.none { it.id == "drampa" } || !pool.first { it.id == "drampa" }.weatherNeutral)
        assertTrue(!pool.first { it.id == "torkoal" }.weatherNeutral && pool.first { it.id == "garchomp" }.weatherNeutral)
    }
}
