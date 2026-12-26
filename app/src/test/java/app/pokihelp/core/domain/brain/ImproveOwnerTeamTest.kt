package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BestUsage
import app.pokihelp.core.data.meta.brainThreats
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/**
 * The owner's Reg M-D team (2026-12-26: "stuck at 76", and the sheet offered nothing). The brain is built the way the app builds it
 * with live usage: the bundled usage file stands in for the live ranks and sets, so threats and the swap pool are usage-based.
 * Each run logs the score parts, the changes with their gains, the options and what holds the team back.
 */
class ImproveOwnerTeamTest {
    private fun log(label: String, r: Improvement) {
        println("$label: ${"%.2f".format(r.before)} -> ${"%.2f".format(r.after)} timedOut=${r.timedOut}")
        r.changes.forEach { println("  change ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) | ${it.reason}") }
        r.options.forEach { println("  option ${it.kind} ${it.who}: ${it.from} -> ${it.to} (${"%+.2f".format(it.gain)}) | ${it.reason}") }
        println("  ${heldBackLine(r.heldBack, r.changes.isEmpty())}")
    }

    private fun parts(label: String, s: TeamScore) {
        println("$label ${"%.2f".format(s.total)}")
        s.parts.forEach { p -> println("  ${p.part} ${"%.2f".format(p.points)}/${p.max}  ${p.reasons.filter { it.points < 0 }.joinToString(" | ") { it.text }}") }
    }

    /**
     * The bug as the owner met it: a cold brain (first open). Before the fix the first swap search alone (about 3.3 s on a desktop JVM,
     * building and duelling the whole roster) outlasted the 3 s budget, so the sheet said "already tuned" with no change at all.
     */
    @Test fun aColdBrainStillImprovesTheOwnersTeam() {
        val brain = ownerBrain()
        parts("start", brain.score(ownerTeam))
        val t0 = System.nanoTime()
        val r = improveTeam(brain, ownerTeam, emptySet(), null) {}
        println("cold run ${(System.nanoTime() - t0) / 1_000_000} ms")
        log("cold", r)
        assertTrue("the sheet must never be empty for a full team", r.changes.isNotEmpty() || r.options.isNotEmpty())
        assertTrue("${r.after}", r.after > 76.0)
        val end = applyChanges(ownerTeam, r.changes)
        assertEquals(r.after, brain.score(end).total, 1e-6)
        parts("end", brain.score(end))
    }

    /** Run again on the improved team, then on that: each run either finds more or says what holds the team back, with options. */
    @Test fun atThePlateauItOffersOptionsAndSaysWhy() {
        val brain = ownerBrain()
        var team = ownerTeam
        repeat(3) { n ->
            val r = improveTeam(brain, team, emptySet(), null) {}
            log("run ${n + 1}", r)
            assertTrue("run ${n + 1}: never empty", r.changes.isNotEmpty() || r.options.isNotEmpty())
            if (r.changes.isEmpty()) {
                assertNotNull(heldBackLine(r.heldBack, true))
                assertTrue(r.options.all { it.reason.isNotBlank() && it.gain >= -OPTION_SLACK - 1e-9 })
            }
            team = applyChanges(team, r.changes)
        }
    }

    /** The owner keeps their six: with every member locked but one, the answer is still set and item tweaks or options, never nothing. */
    @Test fun keepingTheirPokemonStillGetsSomething() {
        val brain = ownerBrain()
        val r = improveTeam(brain, ownerTeam, setOf(0, 1, 3, 4, 5), null) {}
        log("only Grimmsnarl open", r)
        assertTrue(r.changes.isNotEmpty() || r.options.isNotEmpty())
        assertTrue((r.changes + r.options).all { it.slot == 2 })
    }

    companion object {
        fun ownerBrain(): DefaultTeamBrain {
            val file = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
            val sample = SampleRepository { File("src/main/assets/sample/$it").readText() }
            val best = BestUsage(file.doubles, BATTLE_DATA_NAME, "2026-12-22")
            val threats = brainThreats(true, best, null, sample.metaSample(), data, file.doubles)
            val usage = UsageInputs(file, null, null)
            return DefaultTeamBrain(BrainContext(data, true, emptyList(), BrainFixtures.meta, threats, SlotUsageLookup(usage, true, data)))
        }

        /** The owner's six with their usual live sets; Clawitzer and Heatran have no usage row, so they get common sets. */
        val ownerTeam: List<TeamSlot> = listOf(
            mon("meganium", "solarbeam", "weatherball", "protect", "dazzlinggleam", item = "meganiumite", nature = Nature.MODEST, sp = Stats(2, 0, 0, 32, 0, 32), ability = "overgrow"),
            mon("clawitzer", "waterpulse", "aurasphere", "darkpulse", "protect", item = "choicespecs", nature = Nature.MODEST, sp = Stats(32, 0, 2, 32, 0, 0), ability = "megalauncher"),
            mon("grimmsnarl", "lightscreen", "reflect", "partingshot", "spiritbreak", item = "lightclay", nature = Nature.CAREFUL, sp = Stats(32, 0, 19, 0, 15, 0), ability = "prankster"),
            mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", item = "sitrusberry", nature = Nature.CALM, sp = Stats(31, 0, 15, 0, 20, 0), ability = "armortail"),
            mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", item = "airballoon", nature = Nature.MODEST, sp = Stats(32, 0, 2, 32, 0, 0), ability = "flashfire"),
            mon("rhyperior", "rockslide", "icepunch", "protect", "highhorsepower", item = "lifeorb", nature = Nature.BRAVE, sp = Stats(32, 32, 0, 0, 2, 0), ability = "solidrock"),
        )
    }
}
