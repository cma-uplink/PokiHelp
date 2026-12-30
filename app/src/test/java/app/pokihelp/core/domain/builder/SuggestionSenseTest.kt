package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.duel
import app.pokihelp.core.domain.brain.ownWeatherOn
import app.pokihelp.core.domain.brain.pickFit
import app.pokihelp.core.domain.brain.teamSetsOwnWeather
import app.pokihelp.core.domain.builder.ChoiceFixtures.all
import app.pokihelp.core.domain.builder.ChoiceFixtures.brain
import app.pokihelp.core.domain.builder.ChoiceFixtures.choose
import app.pokihelp.core.domain.builder.ChoiceFixtures.pinsir
import app.pokihelp.core.domain.builder.ChoiceFixtures.request
import app.pokihelp.core.domain.damage.Weather
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** The owner's report of 2026-12-30: Archaludon without rain and Scrafty without its Mega were offered beside Mega Pinsir. */
class SuggestionSenseTest {
    private val archaludon = mon("archaludon", "electroshot", "protect", "dragonpulse", "flashcannon", item = "leftovers", ability = "stamina")
    private val politoed = MetaBrainFixture.usualTeam("politoed").single()

    @Test fun nobodyMadeForAWeatherComesWithoutIt() {
        for (c in listOf(choose(request(pinsir)), choose(request(pinsir, problem = BuilderProblem.Type("Rock"))), choose(request(pinsir, problem = BuilderProblem.Type("Fire"))))) for (p in c.all()) {
            val ms = brain.membersOf(p.slots)
            val m = brain.member(p.set)!!
            assertTrue("${p.speciesId} is made for ${m.ownWeather}", m.ownWeather == null || teamSetsOwnWeather(m, ms))
        }
    }

    @Test fun aWeakPokemonPlayedOnlyAsItsMegaStaysAway() {
        assertTrue(brain.megaOnly("scrafty"))
        assertTrue("its Mega is on many times as many teams", brain.megaOnly("staraptor"))
        assertFalse(brain.megaOnly("garchomp"))
        assertFalse("it has no Mega", brain.megaOnly("incineroar"))
        val offered = (choose(request(pinsir)).all() + choose(request(pinsir, politoed)).all()).map { it.speciesId }
        assertTrue(offered.toString(), offered.none { it == "scrafty" || it == "staraptor" })
    }

    @Test fun electroShotCostsItsTurnWithoutRain() {
        val m = brain.member(archaludon)!!
        assertEquals(FieldKind.RAIN, m.ownWeather)
        val foe = brain.threats.first { th -> duel(brain.data, m, th, true, teamWeather = Weather.RAIN, charging = true).mine?.moveId == "electroshot" }
        val rain = duel(brain.data, m, foe, true, teamWeather = Weather.RAIN, charging = true).mine!!.uses!!
        val dry = duel(brain.data, m, foe, true, teamWeather = Weather.NONE, charging = true).mine
        assertTrue("$rain in rain, ${dry?.uses} without", dry?.moveId != "electroshot" || (dry.uses ?: 99) >= 2 * rain)
        assertTrue("rain makes it a better Pokémon", m.weatherCells!!.sum() > m.cells.sum())
        // A Power Herb skips the charge, and rain on the team brings the full strength back.
        assertEquals(null, brain.member(archaludon.copy(item = "powerherb"))!!.ownWeather)
        assertEquals(Weather.RAIN, ownWeatherOn(m, brain.membersOf(listOf(archaludon, politoed))))
    }

    @Test fun theFitSaysWhichWeatherIsMissing() {
        val m = brain.member(archaludon)!!
        val dry = pickFit(brain.data, listOf(brain.member(pinsir)!!), m)
        assertTrue(dry.clashes)
        assertTrue(dry.notes.toString(), dry.notes.any { "rain" in it.text })
        assertFalse(pickFit(brain.data, brain.membersOf(listOf(pinsir, politoed)), m).notes.any { "Made for" in it.text })
    }

    @Test fun archaludonAsTheMainPokemonIsOfferedRain() {
        val c = choose(request(archaludon).copy(main = "archaludon"))
        val rain = c.all().filter { FIELD_SETTER_ABILITIES[it.set.ability] == FieldKind.RAIN }
        assertTrue(c.all().map { it.speciesId }.toString(), rain.isNotEmpty())
        assertTrue(rain.first().good.toString(), rain.first().good.any { "Electro Shot needs no charge turn" in it.text })
    }

    @Test fun finishedTeamsBringTheWeatherTheirPokemonNeed() {
        for (id in listOf("pinsirmega", "archaludon")) {
            val main = GuidedBuild(brain).anchorSlot(id)!!
            val r = BuilderRequest(BuilderTask.AROUND, listOf(main) + List(5) { TeamSlot() }, id, limit = ChangeLimit.ANY)
            val teams = builderFinish(brain, r).teams
            assertTrue(teams.isNotEmpty())
            for (t in teams) {
                val ms = brain.membersOf(t.slots)
                for (m in ms) assertTrue("$id: ${m.name} in ${ms.map { it.name }}", m.ownWeather == null || teamSetsOwnWeather(m, ms))
                assertTrue("$id: ${ms.map { it.name }}", ms.none { !it.isMega && it.species.baseStats.total < 500 && brain.megaOnly(it.id) })
            }
        }
    }
}
