package app.pokihelp.feature.teams.page

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.DamageResult
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.MoveDamage
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.Hit
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

/** The reworked Damage tab's logic: every attack sorted, the KO colour, the summary sentence, the "+" foe and the condition chips. */
class DamageTabLogicTest {
    private val data = RealData.data
    private fun slot(id: String, ability: String, nature: Nature, sp: Stats, vararg moves: String, item: String? = null) =
        TeamSlot(id, ability, item, nature, sp, List(4) { moves.getOrNull(it) })
    private val fast = Stats(2, 32, 0, 0, 0, 32)
    private val sneasler = slot("sneasler", "unburden", Nature.ADAMANT, fast, "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb")
    private val garchomp = slot("garchomp", "roughskin", Nature.ADAMANT, fast, "dragonclaw", "earthquake", "protect", "rockslide")
    private val flyer = slot("corviknight", "pressure", Nature.IMPISH, Stats(32, 0, 32, 0, 2, 0), "bravebird", "bodypress")

    private fun part(mine: TeamSlot, foe: TeamSlot, c: Conditions = Conditions(), pair: DamagePair = DamagePair(conditions = c), foes: Foes = Foes.Team("Rival", listOf(foe))) =
        damagePart(AnalysisInput(data, emptySet(), listOf(mine), true, null, foes, pair)) {}

    @Test fun everyAttackShowsMostDamageFirstAndStatusMovesAreSkipped() {
        val d = part(garchomp, sneasler).duel!!
        assertEquals(listOf("earthquake", "rockslide", "dragonclaw").toSet(), d.deals.map { it.hit.move.id }.toSet()) // Protect skipped
        assertEquals(d.deals.map { it.hit.damage.max }.sortedDescending(), d.deals.map { it.hit.damage.max })
        assertEquals(listOf("closecombat", "direclaw", "fakeout").toSet(), d.takes.map { it.hit.move.id }.toSet())
        assertEquals(d.takes.map { it.hit.damage.max }.sortedDescending(), d.takes.map { it.hit.damage.max })
        // Into a Flying type Earthquake does nothing: it goes last whatever its number.
        val air = part(garchomp, flyer).duel!!
        assertEquals("earthquake", air.deals.last().hit.move.id)
        assertEquals(0.0, air.deals.last().hit.damage.effectiveness, 0.0)
        // Spread moves say so; a tap opens that very attack with both sets.
        assertTrue(d.deals.single { it.hit.move.id == "earthquake" }.spread)
        assertFalse(d.deals.single { it.hit.move.id == "dragonclaw" }.spread)
        d.deals.forEach { assertEquals(it.hit.move.id, it.calc!!.attacker.moveId); assertEquals("sneasler", it.calc.defender.speciesId) }
        d.takes.forEach { assertEquals("sneasler", it.calc!!.attacker.speciesId) }
    }

    private fun hit(uses: Int?, effectiveness: Double = 1.0, ko: KoResult? = null) =
        Hit(data.movesById.getValue("earthquake"), MoveDamage(listOf(DamageResult(List(16) { 60 }, 100, effectiveness))), ko, uses)

    @Test fun theBarColourFollowsTheLikelyKo() {
        assertEquals(KoBand.OHKO, koBand(hit(1)))
        assertEquals(KoBand.TWO_HKO, koBand(hit(2)))
        assertEquals(KoBand.THREE_PLUS, koBand(hit(3)))
        assertEquals(KoBand.THREE_PLUS, koBand(hit(null))) // no likely KO within the look-ahead
        assertNull(koBand(hit(null, effectiveness = 0.0))) // does nothing: no bar
        assertEquals("Guaranteed 2HKO", koWords(hit(2, ko = KoResult(2, 1.0))))
        assertEquals("73.4% chance to OHKO", koWords(hit(1, ko = KoResult(1, 0.734))))
        assertTrue(koWords(hit(null)).startsWith("Not a KO within"))
        assertFalse(koWords(hit(1, ko = KoResult(1, 0.5))).contains("win"))
        assertEquals(0.576f to 0.682f, barFill(57.6, 68.2))
        assertEquals(0.9f to 1f, barFill(90.0, 130.0)) // past 100% fills the bar
    }

    @Test fun aRowSaysHowManyHitsAndWhatMattersMost() {
        fun line(fewest: Int, most: Int, sure: Boolean = true, spread: Boolean = false) = DamageLine(hit(2), fewest, most, 0, null, spread = spread, sure = sure)
        assertEquals("1 hit", hitsWords(line(1, 1)))
        assertEquals("2 hits", hitsWords(line(2, 2)))
        assertEquals("4 or 5 hits", hitsWords(line(4, 5)))
        assertEquals("3 to 5 hits", hitsWords(line(3, 5)))
        assertEquals("4+ hits", hitsWords(line(4, 5, sure = false)))
        assertEquals("spread ×0.75", rowNote(line(2, 2, spread = true)))
        assertEquals("", rowNote(line(2, 2)))
        // Knock Off names its bonus only while the target holds an item it can lose.
        val knock = slot("krookodile", "intimidate", Nature.ADAMANT, fast, "knockoff")
        assertEquals("item ×1.5", rowNote(part(knock, sneasler).duel!!.deals.single()))
        assertEquals("", rowNote(part(knock, garchomp).duel!!.deals.single()))
        // Five of a weak attack are not surely enough; five of 24.8% and up are.
        val weak = part(slot("incineroar", "intimidate", Nature.CALM, Stats(32, 0, 0, 0, 32, 2), "fakeout"), flyer).duel!!.deals.single()
        assertFalse(weak.sure)
        assertTrue(part(garchomp, sneasler).duel!!.deals.first().sure)
    }

    @Test fun theFoeRowShowsWhatFitsAndKeepsThePickedOne() {
        val foes = damagePart(AnalysisInput(data, emptySet(), listOf(garchomp), true, null, Foes.Top(listOf("garchomp", "incineroar", "sneasler", "corviknight", "rillaboom")))) {}.list
        assertEquals(5, foes.size)
        assertEquals(foes, foesShown(foes, null, places = 6, more = true)) // room for all and the "+"
        assertEquals(foes.take(3), foesShown(foes, foes[1].key, places = 4, more = true))
        assertEquals(foes.take(2) + foes[4], foesShown(foes, foes[4].key, places = 4, more = true)) // the picked one takes the last place
        assertEquals(foes, foesShown(foes, null, places = 5, more = false))
    }

    @Test fun theFoeLineNamesItemNatureAndPoints() {
        val foe = part(garchomp, sneasler).foe!!
        assertEquals("White Herb · Adamant · 32 Atk 32 Spe", foeSetLine(data, foe)) // the leftover 2 HP stays on its own page
        assertEquals("Your changes · White Herb · Adamant · 32 Atk 32 Spe", foeSetLine(data, foe.copy(edited = true)))
        assertEquals("2 HP · 32 Atk · 32 Spe", spRowText(sneasler.sp))
        assertEquals("None", spRowText(Stats(0, 0, 0, 0, 0, 0)))
    }

    @Test fun aWeatherChipTurnsOnAndOff() {
        assertEquals("sun", pickedOrOff("sun", "none", "none", brought = false))
        assertNull(pickedOrOff("sun", "sun", "none", brought = false)) // back to what the abilities set: nothing
        assertEquals("none", pickedOrOff("sun", "sun", "none", brought = true)) // an ability would bring it back, so it is off by hand
    }

    @Test fun theSummaryNamesTheSetAndWhoMovesFirst() {
        assertEquals("most common set (Floettite, Flower Veil, Modest)", setPhrase(SetOrigin.USAGE, listOf("Floettite", "Flower Veil", "Modest")))
        assertEquals("hard-hitting build", setPhrase(SetOrigin.BUILD, emptyList()))
        val p = part(garchomp, sneasler)
        val d = p.duel!!
        assertEquals("Sneasler moves first, 172 vs 154", speedPhrase(d, d.mineCause, d.foeCause))
        assertEquals(
            "Sneasler · its team's set (White Herb, Unburden, Adamant) · Sneasler moves first, 172 vs 154",
            damageSummary("Sneasler", setPhrase(setOrigin(p.foe!!, inTeam = true), setParts(data, p.foe)), speedPhrase(d, d.mineCause, d.foeCause)),
        )
        // Trick Room turns the order round, in the duel itself and in the calc it opens.
        val tr = part(garchomp, sneasler, Conditions(trickRoom = true)).duel!!
        assertEquals(Order.FIRST, tr.verdict.order)
        assertTrue(tr.calc!!.trickRoom)
        assertEquals("Garchomp moves first, 154 vs 172 (Trick Room)", speedPhrase(tr, tr.mineCause, tr.foeCause))
        // Priority that turns the Speed order round names the move.
        val turned = d.copy(verdict = d.verdict.copy(order = Order.FIRST))
        assertEquals("Garchomp moves first with ${d.verdict.mine!!.move.name} (priority)", speedPhrase(turned))
        // Iron Ball halves Garchomp's Speed and is named.
        val ball = part(garchomp.copy(item = "ironball"), sneasler).duel!!
        assertEquals("Sneasler moves first, 172 vs 77 (Iron Ball)", speedPhrase(ball, ball.mineCause, ball.foeCause))
        val mirror = part(sneasler, sneasler).duel!!
        assertEquals("speed tie at 172", speedPhrase(mirror))
    }

    @Test fun theVerdictIsOneLineWithItsMark() {
        assertEquals(StatusTone.GOOD to "Garchomp KOs in 1 turn, Sneasler needs 2", verdictLine(part(garchomp, sneasler).duel!!))
        assertEquals(StatusTone.WARN, verdictLine(part(sneasler, sneasler).duel!!).first)
        val lost = verdictLine(part(sneasler, garchomp).duel!!)
        assertEquals(StatusTone.BAD, lost.first)
        assertTrue(lost.second, lost.second.startsWith("Garchomp KOs"))
    }

    @Test fun theCaptionSaysWhereTheSetsComeFrom() {
        assertEquals("Battle data · 25 Dec", sourceCaption(Foes.Top(listOf("garchomp"), "Battle data", updated = "2026-12-25")).substringBeforeLast(" 2026"))
        assertEquals("Sample sets, not real usage", sourceCaption(Foes.Top(listOf("garchomp"))))
        assertEquals("Sets from Rival", sourceCaption(Foes.Team("Rival", emptyList())))
        val usage = parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()).doubles!!
        assertEquals("Smogon · ${monthText(usage.month)}", sourceCaption(Foes.Top(listOf("garchomp"), "Smogon", usage)))
    }

    @Test fun thePlusPicksAnyPokemonBesideATeamOrTheTopList() {
        // Beside a team, whose six are keyed by slot, a species id still finds that Pokémon; it leads the Against row.
        val team = part(garchomp, sneasler, pair = DamagePair(foe = "corviknight"))
        assertEquals("corviknight", team.foe!!.species.id)
        assertEquals("corviknight", againstRow(team).first().key)
        assertEquals(2, againstRow(team).size)
        assertEquals("corviknight", pickedFoeKey(team, team.pair))
        // From the top list: one it doesn't hold also leads the row; one it holds stays in its place.
        val top = Foes.Top(listOf("garchomp", "incineroar"))
        val picked = part(garchomp, sneasler, pair = DamagePair(foe = "corviknight"), foes = top)
        assertEquals(listOf("corviknight", "garchomp", "incineroar"), againstRow(picked).map { it.key })
        val held = part(garchomp, sneasler, pair = DamagePair(foe = "incineroar"), foes = top)
        assertEquals(listOf("garchomp", "incineroar"), againstRow(held).map { it.key })
        assertEquals("incineroar", pickedFoeKey(held, held.pair))
        assertNull(anyFoe(data, Foes.Team("Rival", listOf(sneasler)), "3")) // a slot key is never a species
    }

    @Test fun thePickedMemberFollowsTheAskedSlotWhileItHoldsAPokemon() {
        val input = AnalysisInput(data, emptySet(), listOf(garchomp, sneasler), true, null, Foes.Team("Rival", listOf(flyer)), DamagePair(mine = 1))
        val p = damagePart(input) {}
        assertEquals(1, pickedMember(p, p.pair))
        assertEquals(0, pickedMember(p, DamagePair(mine = 0)))
        assertEquals(1, pickedMember(p, DamagePair(mine = 5))) // an empty slot: the one worked out
    }

    @Test fun eachConditionChipChangesTheNumbers() {
        fun eq(c: Conditions) = part(garchomp, sneasler, c).duel!!.deals.single { it.hit.move.id == "earthquake" }.hit.damage.max
        val plain = eq(Conditions())
        assertTrue(eq(Conditions(crit = true)) > plain)
        assertTrue(eq(Conditions(helpingHand = true)) > plain)
        assertTrue(eq(Conditions(reflect = true)) < plain)
        assertEquals(plain, eq(Conditions(lightScreen = true))) // a physical attack goes through Light Screen
        fun takes(c: Conditions) = part(garchomp, sneasler, c).duel!!.field
        assertTrue(takes(Conditions(reflect = true, lightScreen = true)).let { it.reflect && it.lightScreen })
    }
}
