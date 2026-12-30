package app.pokihelp.core.data.meta

import app.pokihelp.RealData
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The bundled meta files decode, have no problems and only use ids in champions.json (PT1's real files must pass too). */
class MetaAssetsTest {
    private val data = RealData.data
    private val usage = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val tours = parseTournamentFile(File("src/main/assets/meta/tournaments.json").readText())
    private val regs = parseRegulationFile(File("src/main/assets/meta/regulations.json").readText())
    /** A species or item in the data, or one a regulation removed: the old usage file names it until the next refresh. */
    private fun species(id: String) = id in data.speciesById || regs.recordedName(id) != null
    private fun item(id: String) = id in data.itemsById || regs.recordedName(id) != null

    @Test fun filesDecodeWithoutProblems() {
        assertEquals(emptyList<String>(), usageProblems(usage))
        assertEquals(emptyList<String>(), tournamentProblems(tours))
    }

    @Test fun everyUsageIdIsInTheData() {
        listOfNotNull(usage.doubles, usage.singles).flatMap { it.pokemon }.forEach { m ->
            assertTrue(m.id, species(m.id))
            m.base?.let { assertTrue(it, species(it)) }
            m.items.filter { it.id.isNotEmpty() }.forEach { assertTrue(it.id, item(it.id)) }
            m.abilities.forEach { assertTrue(it.id, it.id in data.abilitiesById) }
            m.moves.filter { it.id.isNotEmpty() }.forEach { assertTrue(it.id, it.id in data.movesById) }
            m.teammates.forEach { assertTrue(it.id, species(it.id)) }
        }
    }

    @Test fun everyOverallUsageIdIsInTheData() {
        listOfNotNull(usage.doubles, usage.singles).forEach { f ->
            assertTrue(f.itemUsage.isNotEmpty() && f.abilityUsage.isNotEmpty() && f.moveUsage.isNotEmpty())
            f.itemUsage.forEach { assertTrue(it.id, item(it.id)) }
            f.abilityUsage.forEach { assertTrue(it.id, it.id in data.abilitiesById) }
            f.moveUsage.forEach { assertTrue(it.id, it.id in data.movesById) }
        }
    }

    @Test fun regulationsDecodeAndTheNewestListIsInTheData() {
        val f = parseRegulationFile(File("src/main/assets/meta/regulations.json").readText())
        assertEquals(emptyList<String>(), regulationProblems(f))
        assertEquals(data.regulation, f.regulations.last().name)
        f.regulations.last().legal.let { l ->
            l.species.forEach { assertTrue(it, it in data.speciesById) }
            l.items.forEach { assertTrue(it, it in data.itemsById) }
        }
        // Older lists may hold ids a later regulation removed from the data: those come with their recorded name.
        f.regulations.forEach { r ->
            r.legal.species.forEach { assertTrue(it, it in data.speciesById || it in f.names) }
            r.legal.items.forEach { assertTrue(it, it in data.itemsById || it in f.names) }
        }
    }

    @Test fun codesDecode() {
        val f = parseCodeFile(File("src/main/assets/meta/codes.json").readText())
        assertEquals(emptyList<String>(), codeProblems(f))
        assertTrue(f.codes.any { it.code == "10M1NTRNR" })
    }

    @Test fun effectsDecodeAndEveryIdIsInTheData() {
        val f = parseEffectFile(File("src/main/assets/meta/effects.json").readText())
        assertEquals(emptyList<String>(), effectProblems(f))
        assertEquals(EffectKind.entries.toSet(), f.effects.map { it.kind }.toSet())
        f.effects.forEach { e ->
            assertTrue(e.id, e.causes != EffectLinks())
            listOf(e.causes, e.blocks).forEach { l ->
                l.moves.forEach { assertTrue(it, it in data.movesById) }
                l.abilities.forEach { assertTrue(it, it in data.abilitiesById) }
                l.items.forEach { assertTrue(it, it in data.itemsById) }
            }
        }
    }

    @Test fun teamListsDecodeAndEveryIdIsATeamSpecies() {
        val f = parseTeamListFile(File("src/main/assets/meta/team-lists.json").readText())
        assertEquals(emptyList<String>(), teamListProblems(f))
        // After a regulation change the file stays behind for a while; the app ignores it then, and it may name removed Pokémon.
        if (f.regulation != data.regulation) return
        val roster = teamRoster(data).map { it.id }.toSet()
        f.species.forEach { assertTrue(it, it in roster) }
    }

    @Test fun everyTournamentSlotIdIsInTheData() {
        tours.tournaments.flatMap { it.teams }.flatMap { it.slots }.forEach { s ->
            s.speciesId?.let { assertTrue(it, it in data.speciesById) }
            s.item?.let { assertTrue(it, it in data.itemsById) }
            s.ability?.let { assertTrue(it, it in data.abilitiesById) }
            s.moves.filterNotNull().forEach { assertTrue(it, it in data.movesById) }
        }
    }

    /** PT0's Sample fixtures, kept as test resources: labelled, version 0 (any real file beats them), every entry resolves. */
    @Test fun sampleFixturesAreLabelledAndEveryEntryResolves() {
        val usage = parseUsageFile(File("src/test/resources/meta/sample_usage.json").readText())
        val tours = parseTournamentFile(File("src/test/resources/meta/sample_tournaments.json").readText())
        assertEquals(SAMPLE_LABEL, usage.label)
        assertEquals(SAMPLE_LABEL, tours.label)
        assertEquals("fixtures must lose to any real file", 0L, usage.version)
        assertEquals("fixtures must lose to any real file", 0L, tours.version)
        val f = usage.doubles!!
        assertEquals(f.pokemon.size, threatSets(f, data, 100).size)
        assertTrue(movers(f).map { it.kind }.containsAll(Mover.entries))
        assertTrue(tours.tournaments.size in 2..3)
    }

    @Test fun bundledFilesAreNewerThanTheSampleFixtures() {
        if (usage.label == SAMPLE_LABEL) return
        assertTrue(usage.version > 0 && tours.version > 0)
    }
}
