package app.pokihelp.core.domain.pro.infer

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.UsageMon
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MyMon
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.fieldFor
import app.pokihelp.core.domain.pro.formOf
import app.pokihelp.core.domain.pro.itemShares
import app.pokihelp.core.domain.pro.mySide
import app.pokihelp.core.domain.pro.mySpeed
import app.pokihelp.core.domain.pro.theirSide
import app.pokihelp.core.domain.pro.theirSpeed
import app.pokihelp.core.domain.pro.topGuess
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.damageOf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs
import kotlin.math.min

class DefaultSetInferenceTest {
    private val data = RealData.data
    private val chomp: UsageMon = mon(
        "garchomp", 1, 0.3,
        items = listOf(Share("lifeorb", 0.4), Share("choicescarf", 0.4), Share("", 0.1)),
        abilities = listOf(Share("roughskin", 0.75), Share("sandveil", 0.25)),
        moves = listOf(Share("earthquake", 0.9), Share("dragonclaw", 0.7), Share("protect", 0.5), Share("rockslide", 0.4)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.6), SpreadShare("Adamant:32/32/2/0/0/0", 0.4)),
    ).copy(otherItems = 0.1)
    private val zard = listOf(
        mon("charizard", 2, 0.2, items = listOf(Share("choicespecs", 1.0)), abilities = listOf(Share("solarpower", 1.0)),
            moves = listOf(Share("heatwave", 1.0)), spreads = listOf(SpreadShare("Timid:2/0/0/32/0/32", 1.0))),
        mon("charizardmegay", 3, 0.15, base = "charizard", items = listOf(Share("charizarditey", 1.0)), abilities = listOf(Share("drought", 1.0)),
            moves = listOf(Share("heatwave", 1.0), Share("solarbeam", 0.8)), spreads = listOf(SpreadShare("Modest:2/0/0/32/0/32", 1.0))),
        mon("charizardmegax", 4, 0.05, base = "charizard", items = listOf(Share("charizarditex", 1.0)), abilities = listOf(Share("toughclaws", 1.0)),
            moves = listOf(Share("flareblitz", 1.0)), spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 1.0))),
    )
    private val av = mon("kingambit", 5, 0.1, items = listOf(Share("assaultvest", 0.5), Share("blackglasses", 0.5)),
        abilities = listOf(Share("defiant", 1.0)), moves = listOf(Share("kowtowcleave", 1.0)), spreads = listOf(SpreadShare("Adamant:32/32/0/0/2/0", 1.0)))
    private val usage = format(chomp, *zard.toTypedArray(), av)
    private val inf = DefaultSetInference(data, usage)
    private val field = FieldState(doubles = true)
    private fun p(b: Belief, keep: (SetGuess) -> Boolean) = b.sets.filter { keep(it.value) }.sumOf { it.p }
    private fun assertSums(b: Belief) = assertEquals(1.0, b.sets.sumOf { it.p }, 1e-9)

    @Test fun priorShapes() {
        val b = inf.prior("garchomp")
        assertSums(b)
        assertFalse(b.noUsage)
        // Items: the three listed plus "Other item" (a null item marked synthetic); shares already sum to 1.
        assertEquals(0.4, p(b) { it.item == "lifeorb" }, 1e-9)
        assertEquals(0.4, p(b) { it.item == "choicescarf" }, 1e-9)
        assertEquals(0.2, b.itemShares().first { it.value == null }.p, 1e-9) // nothing 0.1 + Other 0.1
        assertEquals(0.75, p(b) { it.ability == "roughskin" }, 1e-9)
        // Spreads: 2 listed + 15 synthetic, one of which equals the listed Jolly spread and merges into it.
        val spreads = b.sets.map { it.value.nature to it.value.sp }.distinct()
        assertEquals(16, spreads.size)
        val synth = MIN_OTHER / 15
        assertEquals((0.6 + synth) / (1 + MIN_OTHER), p(b) { it.nature == Nature.JOLLY && it.sp == Stats(2, 32, 0, 0, 0, 32) }, 1e-9)
        // 4 items x 2 abilities x 16 spreads, less the 14 synthetic-only spreads where "nothing" and "Other item" are the same set.
        assertEquals(4 * 2 * 16 - 2 * 14, b.sets.size)
        assertEquals(inf.prior("garchomp"), b) // deterministic
    }

    @Test fun syntheticSpreadsFollowTheRule() {
        val s = syntheticSpreads(data.speciesById.getValue("garchomp"), data.rules)
        assertEquals(15, s.size)
        assertTrue(s.all { it.second.total <= data.rules.maxSpTotal && it.second.atk == 32 })
        assertEquals(Nature.JOLLY to Stats(32, 32, 0, 0, 2, 0), s[0]) // 0 Spe: HP 32, the rest in SpD (Garchomp's weaker defence)
        assertEquals(Nature.BRAVE to Stats(2, 32, 0, 0, 0, 32), s.last())
        val special = syntheticSpreads(data.speciesById.getValue("charizardmegay"), data.rules)
        assertEquals(setOf(Nature.TIMID, Nature.MODEST, Nature.QUIET), special.map { it.first }.toSet())
        assertTrue(special.all { it.second.spa == 32 })
    }

    @Test fun megaFormsAreFoldedIntoThePreviewPrior() {
        val b = inf.prior("charizard")
        assertSums(b)
        assertEquals(0.5, p(b) { it.formId == "charizard" }, 1e-9)
        assertEquals(0.375, p(b) { it.formId == "charizardmegay" }, 1e-9)
        assertEquals(0.125, p(b) { it.formId == "charizardmegax" }, 1e-9)
        assertTrue(b.sets.filter { it.value.formId == "charizardmegay" }.all { it.value.item == "charizarditey" && it.value.ability == "drought" })
        val y = inf.update(b, Observation.MegaEvolved("charizardmegay"))
        assertTrue(y.sets.all { it.value.formId == "charizardmegay" })
        val noMega = inf.update(b, Observation.MegaElsewhere)
        assertTrue(noMega.sets.all { it.value.formId == "charizard" })
        // Before it evolves, a Mega set shows Charizard's own ability.
        assertEquals(p(b) { it.formId != "charizard" } + p(b) { it.ability == "solarpower" }, 1.0, 1e-9)
        val blaze = inf.update(b, Observation.AbilitySeen("solarpower"))
        assertEquals(b.sets.size, blaze.sets.size)
    }

    @Test fun itemObservations() {
        val b = inf.prior("garchomp")
        val scarf = inf.update(b, Observation.ItemSeen("choicescarf"))
        assertTrue(scarf.sets.all { it.value.item == "choicescarf" })
        assertSums(scarf)
        // An item the file does not list: only "Other item" survives (and sets that are both "nothing" and synthetic).
        val other = inf.update(b, Observation.ItemSeen("leftovers"))
        assertTrue(other.sets.all { it.value.item == null && it.value.synthetic })
        val nothing = inf.update(b, Observation.ItemSeen(null))
        assertTrue(nothing.sets.none { it.value.item == null && it.value.synthetic && it.value.sp == Stats(32, 32, 2, 0, 0, 0) && it.value.nature == Nature.ADAMANT })
        assertTrue(nothing.sets.all { it.value.item == null })
        val taken = inf.update(b, Observation.ItemTaken("lifeorb"))
        assertTrue(taken.sets.none { it.value.item == "lifeorb" })
        assertEquals(0.4 / 0.6, p(taken) { it.item == "choicescarf" }, 1e-9)
        val notLocked = inf.update(b, Observation.NotChoiceLocked)
        assertTrue(notLocked.sets.none { it.value.item == "choicescarf" })
        assertEquals(1, notLocked.observations.size)
    }

    @Test fun abilityAndStatusMoveObservations() {
        val sand = inf.update(inf.prior("garchomp"), Observation.AbilitySeen("sandveil"))
        assertTrue(sand.sets.all { it.value.ability == "sandveil" })
        val k = inf.prior("kingambit")
        assertEquals(0.5 / (1 + MIN_OTHER), p(k) { it.item == "assaultvest" }, 1e-9)
        assertTrue(inf.update(k, Observation.MoveSeen("protect")).sets.none { it.value.item == "assaultvest" })
        val same = inf.update(k, Observation.MoveSeen("kowtowcleave")).sets
        assertEquals(k.sets.map { it.value }, same.map { it.value })
        k.sets.zip(same).forEach { (a, b) -> assertEquals(a.p, b.p, 1e-12) }
    }

    @Test fun aWrongTapNeverEmptiesABelief() {
        val b = inf.prior("garchomp")
        val wrong = inf.update(b, Observation.AbilitySeen("levitate"))
        assertEquals(b.sets, wrong.sets)
        assertEquals(0.0, inf.evidence(b, Observation.AbilitySeen("levitate")), 0.0)
        assertTrue(inf.evidence(b, Observation.AbilitySeen("levitate")) < MISFIT)
        assertEquals(1.0, inf.evidence(b, Observation.MegaElsewhere), 1e-9)
        // A hit no set can explain: floors keep every set.
        val me = MyMon(TeamSlot("incineroar", "intimidate", null, Nature.ADAMANT, Stats(0, 32, 0, 0, 0, 0), listOf("flareblitz", null, null, null)), false, 170, 170)
        val hit = inf.update(b, Observation.TookHit(me, "flareblitz", field, false, false, 100.0, 1.0, TheirSpeedState()))
        assertEquals(b.sets.size, hit.sets.size)
        assertSums(hit)
    }

    private val two = Belief(
        "garchomp",
        listOf(
            Weighted(SetGuess("garchomp", null, "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), false), 0.5),
            Weighted(SetGuess("garchomp", null, "roughskin", Nature.IMPISH, Stats(32, 0, 32, 0, 2, 0), false), 0.5),
        ),
        emptyList(), emptyList(), noUsage = false,
    )
    private val kingambit = MyMon(TeamSlot("kingambit", "defiant", null, Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), listOf("kowtowcleave", "suckerpunch", null, null)), false, 175, 175)

    /** Spec table: TookHit = share of the 16 rolls within 5 points of the HP lost, floor 0.05; posterior = prior x L, renormalised. */
    @Test fun tookHitLikelihoodByHand() {
        val o = Observation.TookHit(kingambit, "kowtowcleave", field, false, false, 100.0, 55.0, TheirSpeedState())
        val ls = two.sets.map { w ->
            val form = formOf(data, w.value, false)!!
            val d = damageOf(data, CalcInputs(mySide(data, kingambit)!!.copy(moveId = "kowtowcleave"), theirSide(data, w.value, form, 100.0), fieldFor(field, false)))
            maxOf(DAMAGE_FLOOR, d.rolls.count { abs(min(it * 100.0 / d.defenderHp, 100.0) - 45.0) <= 5.0 } / 16.0)
        }
        val post = inf.update(two, o)
        assertEquals(ls[0] / ls.sum(), post.sets.first { it.value.nature == Nature.JOLLY }.p, 1e-9)
        assertTrue(ls[0] != ls[1]) // the hit tells the bulky set from the frail one
    }

    @Test fun dealtHitLikelihoodByHand() {
        val o = Observation.DealtHit(kingambit, "earthquake", field, false, false, 70, TheirSpeedState())
        val ls = two.sets.map { w ->
            val form = formOf(data, w.value, false)!!
            val d = damageOf(data, CalcInputs(theirSide(data, w.value, form, 100.0).copy(moveId = "earthquake"), mySide(data, kingambit)!!, fieldFor(field, true)))
            maxOf(DAMAGE_FLOOR, d.rolls.count { abs(min(it, 175) - 70) <= 1 } / 16.0)
        }
        val post = inf.update(two, o)
        assertEquals(ls[0] / ls.sum(), post.sets.first { it.value.nature == Nature.JOLLY }.p, 1e-9)
        assertTrue(post.moves.first { it.moveId == "earthquake" }.revealed)
    }

    private val slowMe = MyMon(TeamSlot("talonflame", "flamebody", null, Nature.HARDY, Stats.ZERO, listOf("flareblitz", null, null, null)), false, 150, 150)

    @Test fun orderUsesSpeedAndTrickRoomReversesIt() {
        val mine = mySpeed(data, slowMe, field)
        val fast = theirSpeed(data, two.sets[0].value, TheirSpeedState(), field)
        val slow = theirSpeed(data, two.sets[1].value, TheirSpeedState(), field)
        assertTrue("$slow < $mine < $fast", slow < mine && mine < fast)
        val first = inf.update(two, Observation.Order(slowMe, "flareblitz", "earthquake", true, field, TheirSpeedState()))
        assertEquals(1.0 / 1.02, first.sets[0].p, 1e-9)
        val tr = inf.update(two, Observation.Order(slowMe, "flareblitz", "earthquake", true, field.copy(trickRoom = true), TheirSpeedState()))
        assertEquals(1.0 / 1.02, tr.sets[1].p, 1e-9)
        // Priority decides before Speed: Sucker Punch first says nothing about Speed.
        val prio = inf.update(two, Observation.Order(slowMe, "flareblitz", "suckerpunch", true, field, TheirSpeedState()))
        assertEquals(0.5, prio.sets[0].p, 1e-9)
    }

    /**
     * Spec 10: two logs that each fit some set but no set fits both. The second log only fits the set the first one left on its floor,
     * so its evidence looked fine and the card said nothing while every guess on the sheet came from floors.
     */
    @Test fun logsThatNoSetFitsTogetherAreAMisfit() {
        val first = inf.update(two, Observation.Order(slowMe, "flareblitz", "earthquake", true, field, TheirSpeedState())) // only Jolly is faster
        val second = Observation.Order(slowMe, "flareblitz", "earthquake", false, field, TheirSpeedState()) // only Impish is slower
        assertTrue(inf.evidence(first, second) < MISFIT)
        val both = inf.update(first, second)
        assertEquals(listOf(1), both.misfitAt)
        assertEquals(emptyList<Int>(), first.misfitAt)
        assertEquals(2, both.sets.size) // floors keep the guesses alive
    }

    @Test fun anExactSpeedTieWeighsHalf() {
        val twin = MyMon(TeamSlot("garchomp", "roughskin", null, Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), listOf("earthquake", null, null, null)), false, 183, 183)
        val post = inf.update(two, Observation.Order(twin, "earthquake", "earthquake", true, field, TheirSpeedState()))
        // Jolly ties (0.5); Impish is slower but moved first (floor 0.02).
        assertEquals(0.5 / 0.52, post.sets[0].p, 1e-9)
    }

    /** Spec 11.1 scenario: a 40% Scarf Garchomp that outspeeds a ~180 Speed Pokémon is then over 90% Scarf. */
    @Test fun outspeedingMakesScarfLikely() {
        val me = MyMon(TeamSlot("dragapult", "clearbody", null, Nature.HARDY, Stats(0, 0, 0, 0, 0, 16), listOf("shadowball", null, null, null)), false, 160, 160)
        val speed = mySpeed(data, me, field)
        assertTrue("$speed", speed in 170..252)
        val b = inf.prior("garchomp")
        assertEquals(0.4, p(b) { it.item == "choicescarf" }, 1e-9)
        val post = inf.update(b, Observation.Order(me, "shadowball", "earthquake", true, field, TheirSpeedState()))
        assertTrue("${p(post) { it.item == "choicescarf" }}", p(post) { it.item == "choicescarf" } > 0.9)
    }

    @Test fun moveMarginalMaths() {
        val b = inf.prior("garchomp")
        fun pOf(x: Belief, id: String) = x.moves.first { it.moveId == id }.p
        assertEquals(0.99, pOf(b, "earthquake"), 1e-9) // 0.9 x 4 / 2.5, capped
        assertEquals(0.8, pOf(b, "protect"), 1e-9)
        assertEquals(0.64, pOf(b, "rockslide"), 1e-9)
        val one = inf.update(b, Observation.MoveSeen("earthquake"))
        assertEquals(1.0, pOf(one, "earthquake"), 0.0)
        assertTrue(one.moves.first { it.moveId == "earthquake" }.revealed)
        assertEquals(0.5 * 3 / 1.6, pOf(one, "protect"), 1e-9)
        assertEquals(0.75, pOf(one, "rockslide"), 1e-9)
        val four = listOf("dragonclaw", "stoneedge", "protect").fold(one) { x, m -> inf.update(x, Observation.MoveSeen(m)) }
        assertEquals(0.0, pOf(four, "rockslide"), 0.0)
        assertTrue(four.moves.first { it.moveId == "stoneedge" }.revealed)
        assertEquals(4, four.moves.count { it.revealed })
    }

    @Test fun movesMixByFormWeights() {
        val b = inf.prior("charizard")
        assertEquals(0.99, b.moves.first { it.moveId == "heatwave" }.p, 1e-9) // 0.5 + 0.375, x4 / sum, capped
        val y = inf.update(b, Observation.MegaEvolved("charizardmegay"))
        assertEquals(0.0, y.moves.firstOrNull { it.moveId == "flareblitz" }?.p ?: 0.0, 1e-9)
    }

    @Test fun speedRange() {
        val b = inf.prior("garchomp")
        val r = inf.speed(b, TheirSpeedState(), field)
        assertTrue(r.min <= r.likely && r.likely <= r.max)
        assertEquals(253, r.max) // Jolly 32 Spe with Scarf
        assertEquals(theirSpeed(data, b.topGuess(), TheirSpeedState(), field), r.likely)
        val sand = inf.speed(b, TheirSpeedState(paralyzed = true), field.copy(weather = Weather.SAND))
        assertTrue(sand.max < r.max)
    }

    @Test fun noUsageGivesAWidePrior() {
        val b = inf.prior("incineroar")
        assertTrue(b.noUsage)
        assertSums(b)
        assertTrue(b.moves.isEmpty())
        assertEquals(15, b.sets.map { it.value.nature to it.value.sp }.distinct().size)
        assertTrue(b.sets.any { it.value.item == "focussash" } && b.sets.any { it.value.item == "assaultvest" })
        assertEquals(setOf("blaze", "intimidate"), b.sets.map { it.value.ability }.toSet())
        // A Mega the prior did not hold: the sets become that Mega.
        val g = DefaultSetInference(data, null).prior("garchomp")
        val mega = DefaultSetInference(data, null).update(g, Observation.MegaEvolved("garchompmega"))
        assertTrue(mega.sets.all { it.value.formId == "garchompmega" && it.value.item == data.speciesById.getValue("garchompmega").megaItem })
        assertSums(mega)
        val seen = DefaultSetInference(data, null).update(b, Observation.MoveSeen("fakeout"))
        assertEquals(listOf("fakeout"), seen.moves.map { it.moveId })
    }

    @Test fun anUnknownSpeciesStillGivesOneSet() {
        val b = inf.prior("missingno")
        assertEquals(1, b.sets.size)
        assertTrue(b.noUsage)
        assertEquals(b.sets, inf.update(b, Observation.TookHit(slowMe, "flareblitz", field, false, false, 100.0, 50.0, TheirSpeedState())).sets)
    }

    private fun noItemRolls(): List<Int> {
        val form = data.speciesById.getValue("garchomp")
        val d = damageOf(data, CalcInputs(theirSide(data, two.sets[0].value, form, 100.0).copy(moveId = "earthquake"), mySide(data, kingambit)!!, fieldFor(field, true, spreadMultiple = true))) // spread: the logs below hit both of mine
        assertTrue(d.rolls.max() < kingambit.hp)
        return d.rolls
    }

    @Test fun aLostItemIsNotUsedInDamage() {
        val jolly = two.sets[0].value
        val orb = Belief("garchomp", listOf(Weighted(jolly.copy(item = "lifeorb"), 0.5), Weighted(jolly, 0.5)), emptyList(), emptyList(), false)
        val roll = noItemRolls()[8]
        // Still held: the hit fits the no-item set, not the Life Orb one.
        val held = inf.update(orb, Observation.DealtHit(kingambit, "earthquake", field, false, true, roll, TheirSpeedState()))
        assertTrue("rolls ${noItemRolls()} roll $roll sets ${held.sets.map { it.p }}", held.sets[1].p > 0.5)
        // Knocked off or used up: both sets hit the same, so the hit says nothing about the item.
        val gone = inf.update(orb, Observation.DealtHit(kingambit, "earthquake", field, false, true, roll, TheirSpeedState(itemGone = true)))
        assertEquals(0.5, gone.sets[0].p, 1e-12)
    }

    /** BattleApi: DealtHit.defender is my Pokémon before the hit. HP after the hit (a caller's slip) still reads the hit. */
    @Test fun dealtHitHpIsBeforeTheHitAndAfterIsTolerated() {
        val roll = noItemRolls()[8]
        fun jollyP(hp: Int) = inf.update(two, Observation.DealtHit(kingambit.copy(hp = hp), "earthquake", field, false, true, roll, TheirSpeedState())).sets[0].p
        assertTrue(jollyP(kingambit.hp) > 0.5)        // HP before the hit (the contract)
        assertTrue(jollyP(kingambit.hp - roll) > 0.5) // HP after the hit
        assertTrue(jollyP(roll) > 0.5)                // a KO: all of its HP
        assertTrue(inf.evidence(two, Observation.DealtHit(kingambit.copy(hp = kingambit.hp - roll), "earthquake", field, false, true, roll, TheirSpeedState())) > 0.0)
    }

    @Test fun aMegaWithNoUsageEntryKeepsTheListedMoves() {
        val noMega = DefaultSetInference(data, format(chomp))
        val shifted = noMega.update(noMega.prior("garchomp"), Observation.MegaEvolved("garchompmega"))
        assertTrue(shifted.sets.all { it.value.formId == "garchompmega" })
        assertEquals(0.99, shifted.moves.first { it.moveId == "earthquake" }.p, 1e-9)
    }

    @Test fun updatesCanBeCancelledAndTheRollCacheIsBounded() {
        var calls = 0
        val hit = Observation.TookHit(kingambit, "kowtowcleave", field, false, false, 100.0, 50.0, TheirSpeedState())
        org.junit.Assert.assertThrows(kotlin.coroutines.cancellation.CancellationException::class.java) {
            inf.update(inf.prior("garchomp"), hit) { if (++calls > 2) throw kotlin.coroutines.cancellation.CancellationException("newer log") }
        }
        assertTrue(inf.update(inf.prior("garchomp"), hit).sets.isNotEmpty())
        assertTrue(inf.cachedRolls in 1..ROLL_CACHE_MAX)
    }
}
