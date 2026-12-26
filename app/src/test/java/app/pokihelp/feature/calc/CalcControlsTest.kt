package app.pokihelp.feature.calc



import app.pokihelp.RealData

import app.pokihelp.core.data.Stats

import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MoveDamage

import app.pokihelp.core.domain.damage.Terrain

import app.pokihelp.core.domain.damage.Weather

import app.pokihelp.core.designsystem.components.mergeHelp
import org.junit.Assert.assertEquals

import org.junit.Assert.assertFalse

import org.junit.Assert.assertTrue

import org.junit.Test



class CalcControlsTest {

    private val data = RealData.data

    private val roster = calcRoster(data)



    @Test fun rosterFilterRanksPrefixFirstAndKeepsMegas() {

        val ids = filterRoster(roster, "garch").map { it.id }

        assertEquals("garchomp", ids.first())

        assertTrue("garchompmega" in ids)

        assertEquals(roster, filterRoster(roster, "  "))

        assertFalse(filterRoster(roster, "aegislash").any { it.id == "aegislashblade" })

        assertEquals("mrmime", filterRoster(roster, "mr mime").first().id) // punctuation-insensitive: "Mr. Mime"

    }



    @Test fun moveLines() {

        assertEquals("100 BP · spread", moveLine(data.movesById.getValue("earthquake")))

        assertEquals("120 BP", moveLine(data.movesById.getValue("flareblitz")))

        assertEquals("Not supported yet", moveLine(data.movesById.getValue("lowkick")))

        // Singles has no spread penalty, so the tag would mislead there.
        assertEquals("100 BP", moveLine(data.movesById.getValue("earthquake"), doubles = false))
    }



    @Test fun spreadLineDropsZerosAndEndsInTheStat() {

        assertEquals("HP 2 · Atk 32 · Spe 32 → Atk 200", spreadLine(Stats(2, 32, 0, 0, 0, 32), "Atk 200"))
        assertEquals("No SP → HP 155 · Def 100", spreadLine(Stats.ZERO, "HP 155 · Def 100"))

    }

    @Test fun theOneTargetSwitchSaysWhatItDoes() = assertEquals("Only one target (full damage)", ONE_TARGET_LABEL)

    @Test fun theSideTagsSayWhichCardIsBeingEdited() {
        assertEquals("Editing", sideTagText(selected = true)); assertEquals("Tap to edit", sideTagText(selected = false))
    }



    @Test fun fieldSummaryNamesWhatIsOn() {

        assertEquals("Doubles", fieldSummary(Field(), false))

        assertEquals(

            "Singles · Sun · Grassy Terrain · Reflect · Crit · Tailwind",

            fieldSummary(Field(doubles = false, weather = Weather.SUN, terrain = Terrain.GRASSY, reflect = true, crit = true), true),

        )

        assertEquals("None", enumLabel(Weather.NONE))

        assertEquals("Snow", enumLabel(Weather.SNOW))

    }



    @Test fun fieldSummaryNamesTrickRoom() {

        assertEquals("Doubles · Tailwind · Trick Room", fieldSummary(Field(), tailwind = true, trickRoom = true))

    }

    @Test fun boostLabelFollowsTheStatTheMoveUses() {
        fun label(id: String) = boostLabel(data.movesById.getValue(id))
        assertEquals("Attack boost", label("earthquake"))
        assertEquals("Sp. Atk boost", label("psyshock")) // hits Defense, attacks with Sp. Atk
        assertEquals("Defense boost", label("bodypress"))
        assertEquals("Target's Attack boost", label("foulplay"))
    }

    @Test fun rollGroupsListIdenticalHitsOnce() {
        val a = DamageResult(List(16) { 10 + it / 4 }, 100, 1.0)
        val b = DamageResult(List(16) { 20 + it / 4 }, 100, 1.0)
        assertEquals(listOf(RollGroup(null, a.rolls)), rollGroups(MoveDamage(listOf(a))))
        assertEquals(listOf(RollGroup("Each of 3 hits", a.rolls)), rollGroups(MoveDamage(listOf(a, a, a))))
        assertEquals(listOf(RollGroup("Hit 1", a.rolls), RollGroup("Hit 2", b.rolls)), rollGroups(MoveDamage(listOf(a, b))))
    }

    @Test fun tripleAxelListsEachHitOnItsOwn() {
        val d = defaultInputs(data)
        val learner = attackerRoster(data, roster).first { "tripleaxel" in it.learnset }
        val s = buildState(d.copy(attacker = withSpecies(d.attacker, learner, data).copy(moveId = "tripleaxel")), data)
        assertEquals(listOf("Hit 1", "Hit 2", "Hit 3"), rollGroups(s.result).map { it.label })
    }

    @Test fun footnoteNamesWhatIsStillNotModelled() {
        val footnote = CALC_FOOTNOTE_LINES.joinToString(" ")
        assertFalse("special rules" in footnote.lowercase()) // the 23 special moves are supported now
        // Abilities, items, HP, accuracy and weight are counted now; only stages and a few odd moves are left.
        for (gone in listOf("full HP", "Intimidate", "Levitate", "Air Balloon", "weight")) assertFalse(gone, gone in footnote)
        assertTrue("stat stages" in footnote)
        assertTrue("Counter" in footnote)
        assertTrue("Choice Scarf" in SPEED_FOOTNOTE && "not Speed stages" in SPEED_FOOTNOTE)
    }

    @Test fun footnoteIsTheDamageTabsSecondHelpTopic() {
        assertEquals(FOOTNOTE_TITLE, CALC_FOOTNOTE_HELP.title)
        assertEquals(CALC_FOOTNOTE_LINES, CALC_FOOTNOTE_HELP.lines)
        assertTrue(CALC_FOOTNOTE_HELP.example.isNotBlank())
        // Merged under the top bar's "?" after the tool's own topic (order 0): its title heads its lines, at the end.
        val merged = mergeHelp(listOf(helpFor(CalcTool.DAMAGE), CALC_FOOTNOTE_HELP))!!
        assertEquals(DAMAGE_HELP.title, merged.title)
        assertEquals(listOf(FOOTNOTE_TITLE) + CALC_FOOTNOTE_LINES, merged.lines.takeLast(CALC_FOOTNOTE_LINES.size + 1))
    }

    @Test fun toolsAndReverseChoicesReadPlainly() {
        // "Reverse", not "Reverse calc": the three tabs that stay on this screen must fit beside "?" on a phone (review: "Sa…").
        assertEquals(listOf("Damage", "Reverse", "Saved"), CalcTool.entries.map { it.label })
        assertEquals(listOf(ReverseGoal.SURVIVE to 1, ReverseGoal.SURVIVE to 2, ReverseGoal.KO to 1, ReverseGoal.KO to 2), REVERSE_QUESTIONS)
    }
}
