package app.pokihelp.feature.calc

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.HitRange
import app.pokihelp.core.domain.damage.SPECIAL_MOVES
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.KoResult
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.core.domain.damage.calcDamage
import app.pokihelp.core.domain.damage.badgeText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CalcLogicTest {
    private val data = RealData.data
    private val eq = data.movesById.getValue("earthquake")
    private fun species(id: String) = data.speciesById.getValue(id)

    @Test fun opensOnTheHandoffExample() {
        val s = buildState(defaultInputs(data), data)
        assertEquals(listOf(94, 94, 96, 96, 96, 101, 101, 101, 101, 104, 104, 104, 109, 109, 109, 112), s.result.rolls)
        assertEquals(202, s.result.defenderHp)
        assertEquals(200, s.attacker.stats.atk)
        assertEquals(156, s.defender.stats.def)
        assertEquals(Verdict("7.8% chance to 2HKO", VerdictKind.CHANCE), s.verdict)
        assertEquals("Incineroar always survives one hit. Two hits KO 7.8% of the time, counting Sitrus Berry.", s.sentence)
        assertTrue(s.sitrus)
        assertEquals("Life Orb", s.attacker.itemName)
        assertEquals("earthquake", s.move.id)
        assertTrue(s.canSwap)
        assertEquals(66, s.maxSpTotal)
    }

    @Test fun intimidateIsAnAttackDropOnlyWhenOn() {
        val i = defaultInputs(data)
        assertEquals(mapOf(Stat.ATK to -1), attackerBattler(data, i.attacker, eq, opponentIntimidate = true).boosts)
        assertEquals(emptyMap<Stat, Int>(), attackerBattler(data, i.attacker, eq, opponentIntimidate = false).boosts)
        val off = buildState(i.copy(defender = i.defender.copy(intimidate = false)), data)
        val expected = calcDamage(
            attackerBattler(data, i.attacker, eq, false), defenderBattler(data, i.defender), eq, Field(), data.typeChart,
        )
        assertEquals(expected.rolls, off.result.rolls)
        assertTrue(off.result.max > 112)
    }

    @Test fun boostGoesToTheMovesAttackStat() {
        val i = defaultInputs(data)
        val draco = data.movesById.getValue("dracometeor")
        assertEquals(mapOf(Stat.SPA to 1, Stat.ATK to -1), attackerBattler(data, i.attacker.copy(boost = 1), draco, true).boosts)
        assertEquals(mapOf(Stat.ATK to 1), attackerBattler(data, i.attacker.copy(boost = 2), eq, true).boosts)
        assertEquals(mapOf(Stat.ATK to -6), attackerBattler(data, i.attacker.copy(boost = -6), eq, true).boosts)
    }

    @Test fun fieldAndFormatReachTheEngine() {
        val i = defaultInputs(data)
        for (field in listOf(Field(doubles = false, reflect = true), Field(doubles = true, reflect = true), Field(doubles = false))) {
            val expected = calcDamage(
                attackerBattler(data, i.attacker, eq, true), defenderBattler(data, i.defender), eq, field, data.typeChart,
            )
            assertEquals(field.toString(), expected.rolls, buildState(i.copy(field = field), data).result.rolls)
        }
    }

    @Test fun flyingTypesAreNotGrounded() {
        val side = Side("corviknight", Nature.HARDY, Stats.ZERO, null, null)
        assertFalse(defenderBattler(data, side).grounded)
        assertTrue(defenderBattler(data, side.copy(speciesId = "incineroar")).grounded)
    }

    @Test fun immunityReadsAsNoEffect() {
        val i = defaultInputs(data)
        val s = buildState(i.copy(defender = withSpecies(i.defender, species("corviknight"), data)), data)
        assertEquals(Verdict("No effect", VerdictKind.SURVIVES), s.verdict)
        assertEquals("Corviknight is immune to Earthquake.", s.sentence)
        assertTrue(s.itemStrip.all { it.verdict == "No effect" })
    }

    @Test fun rosterKeepsMegasAndDropsBattleOnlyAndUpcoming() {
        val ids = calcRoster(data).map { it.id }.toSet()
        assertTrue("garchompmega" in ids)
        assertTrue("ditto" in ids)
        for (id in listOf("aegislashblade", "mimikyubusted", "castformsunny", "palafinhero", "morpekohangry", "darkraimega"))
            assertFalse(id, id in ids)
        val attackers = attackerRoster(data, calcRoster(data)).map { it.id }
        assertFalse("ditto" in attackers) // Transform only: no damaging move
        assertEquals(listOf("ditto"), calcRoster(data).filter { it.id !in attackers }.map { it.id })
    }

    @Test fun moveListMarksCounterStyleMovesUnsupported() {
        val opts = moveOptions(data, species("incineroar"))
        assertTrue(opts.none { it.move.category == "Status" })
        assertEquals(true, opts.first { it.move.id == "lowkick" }.supported) // weight moves are supported now
        assertEquals(true, opts.first { it.move.id == "heatcrash" }.supported)
        assertEquals(true, opts.first { it.move.id == "flareblitz" }.supported)
        // Damage that depends on what the target did (Counter) or on stockpiles (Spit Up) is still out.
        // Left to the player: the calc asks what it needs, and nothing that picks moves by itself takes them.
        moveOptions(data, species("charizard")).first { it.move.id == "counter" }.let { assertFalse(it.supported); assertTrue(it.usable) }
        moveOptions(data, species("arbok")).first { it.move.id == "spitup" }.let { assertFalse(it.supported); assertTrue(it.usable) }
        // supported moves come first
        assertEquals(opts.sortedBy { !it.supported }, opts)
    }

    @Test fun defaultMoveIsTheStrongestStabOfTheBetterAttackingCategory() {
        assertEquals("outrage", defaultMoveId(data, species("garchomp"))) // Atk 130 > SpA 80: physical, not Draco Meteor
        assertEquals("outrage", defaultMoveId(data, species("garchompmega")))
        assertEquals("flareblitz", defaultMoveId(data, species("incineroar"))) // Atk 115 > SpA 80: not Blast Burn
        assertEquals("sludgewave", defaultMoveId(data, species("gengar"))) // SpA 130 > Atk 65: special
        assertNull(defaultMoveId(data, species("ditto")))
    }

    @Test fun aSpeciesWithOnlySpecialMovesFallsBackToTheStrongestOne() {
        // Data can change over the air: such a species would otherwise drop out of the attacker roster.
        val onlySpecial = species("umbreon").copy(learnset = listOf("foulplay", "bodypress", "protect"))
        assertEquals("foulplay", defaultMoveId(data, onlySpecial)) // STAB first, as for any other move
        assertEquals("bodypress", defaultMoveId(data, onlySpecial.copy(learnset = listOf("bodypress", "protect"))))
    }

    @Test fun pickingSpeciesSetsMoveIntimidateAndMegaStone() {
        val i = defaultInputs(data)
        val mega = withSpecies(i.attacker, species("garchompmega"), data)
        assertEquals("garchompite", mega.item)
        assertEquals("outrage", mega.moveId)
        // Owner, 0.43: a Mega's item swaps are its stones and its base form's items (picking one makes the base form again).
        val strip = buildState(i.copy(attacker = mega), data).itemStrip.map { it.id }
        assertEquals(listOf(null, "lifeorb", "choiceband", "expertbelt", "garchompite", "garchompitez"), strip)
        assertNull(withSpecies(mega, species("garchomp"), data).item) // the stone does not carry over
        assertEquals("lifeorb", withSpecies(i.attacker, species("rillaboom"), data).item)
        assertTrue(withSpecies(i.attacker, species("incineroar"), data).intimidate)
        assertFalse(withSpecies(i.defender, species("garchomp"), data).intimidate)
    }

    @Test fun pickingSpeciesResetsNatureAndSpButKeepsItem() {
        val i = defaultInputs(data) // Adamant 2/32/0/0/0/32, Life Orb
        val out = withSpecies(i.attacker, species("rillaboom"), data)
        assertEquals(Nature.SERIOUS, out.nature)
        assertEquals(Stats.ZERO, out.sp)
        assertEquals("lifeorb", out.item)
        assertTrue(withSpecies(i.attacker, species("incineroar"), data).intimidate)
    }

    @Test fun itemStripReusesTheEngine() {
        val i = defaultInputs(data)
        val s = buildState(i, data)
        // Its own Mega Stones end the list (owner, 0.43): the Mega's hit.
        assertEquals(listOf(null, "lifeorb", "choiceband", "expertbelt", "garchompite", "garchompitez"), s.itemStrip.map { it.id })
        assertEquals(listOf("No item", "Life Orb", "Choice Band", "Expert Belt", "Garchompite", "Garchompite Z"), s.itemStrip.map { it.name })
        val megaHit = damageOf(data, i, withItem(data, i.attacker, "garchompite")!!)
        assertEquals(megaHit.maxPercent, s.itemStrip[4].maxPercent, 0.0)
        val noItem = calcDamage(
            attackerBattler(data, i.attacker.copy(item = null), eq, true), defenderBattler(data, i.defender), eq, Field(), data.typeChart,
        )
        assertEquals(noItem.minPercent, s.itemStrip[0].minPercent, 0.0)
        assertEquals(noItem.maxPercent, s.itemStrip[0].maxPercent, 0.0)
        assertEquals(94 * 100.0 / 202, s.itemStrip[1].minPercent, 1e-9)
        assertEquals("7.8% to 2HKO", s.itemStrip[1].verdict)
        val special = buildState(i.copy(attacker = i.attacker.copy(moveId = "dracometeor")), data)
        assertEquals("choicespecs", special.itemStrip[2].id)
    }

    @Test fun swapExchangesSidesUnlessTheDefenderCannotAttack() {
        val i = defaultInputs(data)
        val swapped = swapSides(i, data)
        assertEquals("incineroar", swapped.attacker.speciesId)
        assertEquals("garchomp", swapped.defender.speciesId)
        assertEquals(i.field, swapped.field)
        buildState(swapped, data) // builds without throwing
        val ditto = i.copy(defender = withSpecies(i.defender, species("ditto"), data))
        assertFalse(buildState(ditto, data).canSwap)
        assertEquals(ditto, swapSides(ditto, data))
        assertNull(swapSides(i.copy(compare = i.attacker), data).compare) // A was pinned against the old defender
    }

    @Test fun spRespectsPerStatAndTotalCaps() {
        val full = Stats(2, 32, 0, 0, 0, 32)
        assertEquals(full, withSp(full, Stat.DEF, 20, 32, 66))
        assertEquals(full, withSp(full, Stat.ATK, 40, 32, 66))
        assertEquals(Stats(2, 32, 0, 0, 0, 10), withSp(full, Stat.SPE, 10, 32, 66))
        assertEquals(0, withSp(Stats.ZERO, Stat.HP, -5, 32, 66).hp)
        assertEquals(2, withSp(Stats(32, 0, 32, 0, 0, 0), Stat.SPD, 5, 32, 66).spd)
    }

    @Test fun verdictsAndSentences() {
        assertEquals(Verdict("Survives 5+ hits", VerdictKind.SURVIVES), verdictOf(null, false))
        assertEquals(Verdict("Guaranteed OHKO", VerdictKind.OHKO), verdictOf(KoResult(1, 1.0), false))
        assertEquals(Verdict("Guaranteed 2HKO", VerdictKind.GUARANTEED), verdictOf(KoResult(2, 1.0), false))
        assertEquals(Verdict("No effect", VerdictKind.SURVIVES), verdictOf(null, true))
        assertEquals("7.8% to 2HKO", shortVerdict(KoResult(2, 20.0 / 256), false))
        assertEquals("Guaranteed 2HKO", shortVerdict(KoResult(2, 1.0), false))

        assertEquals("One hit always KOs Incineroar.", koSentence("Incineroar", "Earthquake", KoResult(1, 1.0), false, true))
        assertEquals("One hit KOs Incineroar 87.5% of the time.", koSentence("Incineroar", "Earthquake", KoResult(1, 0.875), false, false))
        assertEquals(
            "Incineroar always survives two hits. Three hits always KO.",
            koSentence("Incineroar", "Earthquake", KoResult(3, 1.0), false, false),
        )
        assertEquals("Incineroar survives five hits.", koSentence("Incineroar", "Earthquake", null, false, false))
        assertEquals("Incineroar is immune to Earthquake.", koSentence("Incineroar", "Earthquake", null, true, false))
    }

    @Test fun alliesDoNothingInSingles() {
        val i = defaultInputs(data)
        val plain = buildState(i.copy(field = Field(doubles = false)), data).result
        val ally = buildState(i.copy(field = Field(doubles = false, helpingHand = true, friendGuard = true)), data).result
        assertEquals(plain, ally)
        assertTrue(buildState(i.copy(field = Field(doubles = true, helpingHand = true)), data).result.max > buildState(i, data).result.max)
        assertEquals("Singles", fieldSummary(Field(doubles = false, helpingHand = true, friendGuard = true), false))
    }

    @Test fun everySpecialMoveIsSupportedButNeverTheDefault() {
        val umbreon = species("umbreon")
        assertEquals(true, moveOptions(data, umbreon).first { it.move.id == "foulplay" }.supported)
        assertNotEquals("foulplay", defaultMoveId(data, umbreon))
        assertEquals("Not supported yet", moveLine(data.movesById.getValue("counter"), supported = false))
        for (id in SPECIAL_MOVES.filter { it in data.movesById }) {
            val learner = data.species.firstOrNull { id in it.learnset } ?: continue
            assertTrue(id, moveOptions(data, learner).first { it.move.id == id }.supported)
            assertFalse(id, defaultMoveId(data, learner)?.let { it in SPECIAL_MOVES } == true)
        }
        // Counter and its kind stay unsupported.
        assertFalse(moveOptions(data, species("machamp")).first { it.move.id == "counter" }.supported)
    }

    @Test fun defaultsSurviveMissingOtaIds() {
        val gone = setOf("garchomp", "incineroar")
        val slim = data.copy(species = data.species.filter { it.id !in gone }, moves = data.moves.filter { it.id != "earthquake" })
        val i = defaultInputs(slim)
        assertNotNull(i.attacker.moveId)
        assertTrue(i.attacker.speciesId !in gone)
        buildState(i, slim) // builds without throwing
        assertEquals(spokenFor(), spSpoken(Stats(2, 32, 0, 0, 0, 32)))
    }

    private fun spokenFor() = "HP 2, Atk 32, Def 0, SpA 0, SpD 0, Spe 32"

    @Test fun badgeTextOnTheHandoffExample() {
        val s = buildState(defaultInputs(data), data)
        assertEquals("7.8% 2HKO", badgeText(s.ko))
        assertEquals("OHKO", badgeText(KoResult(1, 1.0)))
        assertEquals("2HKO", badgeText(KoResult(2, 1.0)))
        assertEquals("Safe", badgeText(null))
    }

    @Test fun bodyPressIgnoresIntimidateAndUsesTheStepper() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("corviknight"), data).copy(moveId = "bodypress"))
        val base = buildState(i, data)
        assertEquals(base.result.rolls, buildState(i.copy(defender = i.defender.copy(intimidate = !i.defender.intimidate)), data).result.rolls)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(boost = 2)), data).result.max > base.result.max)
    }

    @Test fun bodyPressFollowsDefSpNotAtkSpAndKeepsChoiceBand() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("corviknight"), data).copy(moveId = "bodypress", item = null, sp = Stats.ZERO))
        val base = buildState(i, data).result
        assertEquals(base.rolls, buildState(i.copy(attacker = i.attacker.copy(sp = Stats(0, 32, 0, 0, 0, 0))), data).result.rolls)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(sp = Stats(0, 0, 32, 0, 0, 0))), data).result.max > base.max)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(item = "choiceband")), data).result.max > base.max)
    }

    @Test fun foulPlayStepperIsTheTargetsAttackStage() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("umbreon"), data).copy(moveId = "foulplay"))
        val base = buildState(i, data)
        // Umbreon's own Attack SP don't matter; the stepper (the target's Attack stage) does.
        assertEquals(base.result.rolls, buildState(i.copy(attacker = i.attacker.copy(sp = Stats(0, 32, 0, 0, 0, 0))), data).result.rolls)
        assertTrue(buildState(i.copy(attacker = i.attacker.copy(boost = 1)), data).result.max > base.result.max)
    }

    @Test fun multiHitUsesTheHitCount() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = d.attacker.copy(moveId = "scaleshot"))
        val s = buildState(i, data)
        assertEquals(HitRange(2, 5, 3), s.hitRange)
        assertTrue(s.hitsRandom) // no count set: Showdown's 35/35/15/15
        val three = buildState(i.copy(attacker = i.attacker.copy(hits = 3)), data)
        assertEquals(3, three.hits)
        assertEquals(3, three.result.hits.size)
        val five = buildState(i.copy(attacker = i.attacker.copy(hits = 5)), data)
        assertEquals(5, five.hits)
        assertTrue(five.result.max > three.result.max)
        assertEquals(five.result.max, s.result.max) // the odds range tops out at five hits
        assertNull(buildState(d, data).hitRange)
        assertEquals(1, buildState(d, data).hits)
    }

    @Test fun weatherBallShowsItsResolvedTypeAndPower() {
        val d = defaultInputs(data)
        val i = d.copy(attacker = withSpecies(d.attacker, species("pelipper"), data).copy(moveId = "weatherball"), field = Field(weather = Weather.RAIN))
        val s = buildState(i, data)
        assertEquals("weatherball", s.move.id)
        assertEquals("Water", s.move.type)
        assertEquals(100, s.move.power)
        assertEquals("Normal", buildState(i.copy(field = Field()), data).move.type)
    }

    @Test fun damageOfIsTheResultCardsPath() {
        val d = defaultInputs(data)
        assertEquals(buildState(d, data).result, damageOf(data, d))
        assertEquals(buildState(d, data).ko, koOf(damageOf(data, d), sitrus = true))
    }

    @Test fun speedLineReadsTurnOrder() {
        assertEquals("Garchomp first · 169 vs 80", speedLine("Garchomp", 169, "Incineroar", 80, 0, false, false))
        assertEquals("Incineroar first · 80 vs 169 · Trick Room", speedLine("Garchomp", 169, "Incineroar", 80, 0, false, true))
        assertEquals("Garchomp first · 160 vs 100", speedLine("Garchomp", 80, "Incineroar", 100, 0, true, false))
        assertEquals("Speed tie at 100", speedLine("Garchomp", 100, "Incineroar", 100, 0, false, false))
        assertEquals("Garchomp first · priority", speedLine("Garchomp", 50, "Incineroar", 100, 1, false, true))
        assertEquals("Garchomp last · negative priority", speedLine("Garchomp", 200, "Incineroar", 100, -3, false, false))
    }

    @Test fun stateCarriesTheSpeedLine() {
        // Garchomp 32 Spe SP, Adamant (neutral Spe): 154. Incineroar 0 Spe SP, Impish: 80.
        assertEquals("Garchomp first · 154 vs 80", buildState(defaultInputs(data), data).speedLine)
        assertEquals("Incineroar first · 80 vs 154 · Trick Room", buildState(defaultInputs(data).copy(trickRoom = true), data).speedLine)
    }

    @Test fun sentencesUseTheDisplayName() {
        val d = defaultInputs(data)
        val s = buildState(d.copy(defender = d.defender.copy(speciesId = "charizardmegay")), data)
        assertTrue(s.sentence, "Mega Charizard Y" in s.sentence && "Charizard-Mega-Y" !in s.sentence)
        assertTrue(s.speedLine, "Charizard-Mega-Y" !in s.speedLine)
    }

    @Test fun compareShowsThePinnedAttackerAndTheLiveOneAgainstTheSameDefender() {
        val d = defaultInputs(data)
        val alone = buildState(d, data)
        assertNull(compareView(data, d))
        val i = d.copy(compare = d.attacker, attacker = d.attacker.copy(moveId = "dragonclaw"))
        val s = buildState(i, data)
        val v = compareView(data, i)!!
        for ((c, r) in listOf(v.a to alone, v.b to s)) {
            assertEquals(formatRange(r.result.minPercent, r.result.maxPercent), c.range)
            assertEquals(badgeText(r.ko), c.badge)
            assertEquals(r.verdict.kind, c.kind)
        }
        assertEquals(listOf("Earthquake", "Dragon Claw"), listOf(v.a, v.b).map { it.move.name })
    }

    /** The calc's item sheet passes no Mega types, so a Mega Stone here would draw as the bag. */
    @Test fun calcItemsHoldNoMegaStone() {
        val stones = data.species.mapNotNull { it.megaItem }.toSet()
        val items = buildState(defaultInputs(data), data).items.map { it.id }
        assertEquals(emptyList<String>(), items.filter { it in stones })
        assertEquals(data.items.count { it.id !in stones }, items.size) // every other item: Knock Off cares about any item
        assertEquals(items.sortedBy { id -> data.itemsById.getValue(id).name }, items)
        assertTrue(isCalcItem(data, null))
        assertFalse(isCalcItem(data, stones.first()))
    }
}
