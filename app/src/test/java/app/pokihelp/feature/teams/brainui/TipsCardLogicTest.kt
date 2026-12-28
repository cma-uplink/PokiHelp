package app.pokihelp.feature.teams.brainui

import app.pokihelp.RealData
import app.pokihelp.core.data.meta.BATTLE_DATA_CREDIT
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.data.meta.parseTournamentFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.brain.BrainContext
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MoveSuggestion
import app.pokihelp.core.domain.brain.PopularSet
import app.pokihelp.core.domain.brain.ScoreKind
import app.pokihelp.core.domain.brain.ScorePart
import app.pokihelp.core.domain.brain.SlotUsageLookup
import app.pokihelp.core.domain.brain.UsageInputs
import app.pokihelp.feature.teams.slotUsageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** Plan 2 Task 11: the tips card's logic (spec B 6, B 8, B 14 and the honest-labels rules). */
class TipsCardLogicTest {
    private val data = RealData.data
    private val smogon = parseUsageFile(File("src/main/assets/meta/usage.json").readText())
    private val tours = parseTournamentFile(File("src/test/resources/meta/tournaments-2026-12-21.json").readText())
    private val card = File("src/main/java/app/pokihelp/feature/teams/brainui/SlotTipsCard.kt").readText()

    /** The same lookup set-up as BrainFixtures.usageBrain: the bundled Smogon file, no live sets. */
    private fun usageBrainFor(doubles: Boolean) =
        DefaultTeamBrain(BrainContext(data, doubles, emptyList(), emptyList(), usageFor = SlotUsageLookup(UsageInputs(smogon, null, null), doubles, data)))

    @Test fun useAllNeverChangesAKeptMove() { // plan 1's useAll; this pins every lock mask
        val current = listOf("trickroom", "psychic", "foulplay", "protect")
        val shown = listOf(MoveSuggestion("helpinghand", 40.0, emptyList(), replaceIndex = 0), MoveSuggestion("expandingforce", 30.0, emptyList(), replaceIndex = 2))
        assertEquals(listOf("trickroom", "psychic", "expandingforce", "protect"), useAll(current, shown, keep = setOf(0)))
        for (mask in 0 until 16) {
            val keep = (0..3).filter { mask and (1 shl it) != 0 }.toSet()
            val out = useAll(current, shown, keep); assertEquals(4, out.size); keep.forEach { assertEquals("mask=$mask", current[it], out[it]) }
        }
        assertTrue(Regex("""useAll\([^)]*keep\s*=\s*(slot|now)\.keep""").containsMatchIn(card))
    }

    @Test fun speciesWithoutUsageSaysSo() {
        assertEquals("No usage data for this Pokémon yet", NO_USAGE_TEXT)
        assertTrue("NO_USAGE_TEXT" in card)
        assertNull(usageBrainFor(doubles = true).popularFor(six(mon("clawitzer", "waterpulse")), 0)) // what drives it
    }

    @Test fun theFooterNamesOneUsageSourceAndTheTournamentsApart() {
        val u = slotUsageOf("farigiraf", null, smogon, true, data)!!; val t = tournamentSets("farigiraf", tours, true, data)
        val threats = listOf("Threats: Limitless top 8, 2–21 Dec") // plan 1's advice.sources
        assertEquals(listOf("Threats: Limitless top 8, 2–21 Dec", "Most used: Smogon · Reg M-C · Nov 2026", "Tournaments: Limitless · 2–18 Dec"), tipsSources(threats, u, t))
        assertEquals(listOf("Most used: Smogon · Reg M-C · Nov 2026"), tipsSources(emptyList(), u, null)); assertEquals(threats, tipsSources(threats, null, null))
        val live = u.copy(live = true, source = "$BATTLE_DATA_CREDIT · updated 22 Dec 2026")
        assertEquals(listOf("Most used: Battle Data · updated 22 Dec 2026"), tipsSources(emptyList(), live, null)) // never Smogon and live in one card
    }

    @Test fun sampleLinesGetTheSampleTag() {
        val u = slotUsageOf("farigiraf", null, smogon, true, data)!!; val t = tournamentSets("farigiraf", tours, true, data)!!
        val rows = tipsSourceRows(listOf("Threats: Sample teams, not real usage"), u.copy(source = SAMPLE_LABEL), t.copy(label = SAMPLE_LABEL), threatsSample = true)
        assertEquals(listOf(true, true, true), rows.map { it.sample })
        assertEquals(listOf(false, false, false), tipsSourceRows(listOf("Threats: Limitless top 8, 2–21 Dec"), u, t).map { it.sample })
    }

    @Test fun theChipsAndTheCardNameTheSameSource() { // the sheet's "Most used" line and the card's footer: one label helper
        val chips = app.pokihelp.feature.teams.mostUsedFor(app.pokihelp.core.data.TeamSlot("farigiraf"), smogon, true, data)!!.second
        assertEquals("Most used: $chips", tipsSources(emptyList(), slotUsageOf("farigiraf", null, smogon, true, data), null).single())
    }

    @Test fun yourSetVsPopularLines() {
        val u = slotUsageOf("farigiraf", null, smogon, true, data)!!
        fun m(id: String) = data.movesById.getValue(id)
        val p = PopularSet(u, emptyList(), null, null, null, null, rare = listOf(m("foulplay") to 0.01, m("earthquake") to null), missing = listOf(m("trickroom") to 0.98, m("helpinghand") to 0.62))
        assertEquals("Rare on this Pokémon: Foul Play, Earthquake", rareLine(p))
        assertEquals("Popular, not in your set: Trick Room 98%, Helping Hand 62%", missingLine(p))
        assertNull(rareLine(p.copy(rare = emptyList()))); assertNull(missingLine(p.copy(missing = emptyList())))
        val real = usageBrainFor(true).popularFor(six(mon("farigiraf", "trickroom", "psychic", "helpinghand", "protect")), 0)!!
        assertEquals("Ability: ${real.ability!!.first.name} ${shareText(real.ability!!.second)}", popularFacts(real).first())
        assertTrue(popularSpread(real)!!.startsWith("Spread: ${real.spread!!.first.displayName} · "))
    }

    @Test fun optionPartsReadAsOneLine() =
        assertEquals("STAB · Mega Launcher ×1.5 · On 62% of sets", partsLine(listOf(ScorePart(ScoreKind.STAB, 40.0, "STAB"), ScorePart(ScoreKind.ABILITY, 20.0, "Mega Launcher ×1.5"), ScorePart(ScoreKind.USAGE, 74.4, "On 62% of sets"))))

    @Test fun oneGuessRowCoversTheTips() { // the facts stay untagged; one Guess row above every tip; only a paired live spread has its own tag
        assertEquals(2, Regex("""GuessTag\(\)""").findAll(card).count())
        assertEquals(1, Regex("Tips are the app's reading of this team.").findAll(card).count())
        assertTrue(card.indexOf("PopularBlock(popular)") < card.indexOf("Tips are the app's reading of this team."))
        assertTrue(card.indexOf("Tips are the app's reading of this team.") < card.indexOf("Section(\"Moves\")"))
        assertTrue("Rebuild from scratch" in card && "Back to tips" in card && "ExpandHeader(\"Tips for this slot\"" in card)
    }
}
