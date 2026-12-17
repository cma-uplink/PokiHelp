package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Duels that depend on HP: who moves first decides how much an Eruption is worth. */
class DuelTest {
    private fun member(id: String, vararg moves: String, item: String? = null, nature: Nature = Nature.HARDY, sp: Stats = Stats.ZERO, ability: String? = null) =
        memberFacts(data, mon(id, *moves, item = item, nature = nature, sp = sp, ability = ability))!!

    private fun full(a: Member, b: Member, move: String, doubles: Boolean = true) =
        calcMoveDamage(a.attacker, b.defender, data.movesById.getValue(move), Field(doubles = doubles), data.typeChart).hits.sumOf { it.rolls.average() }

    private val torkoal = member("torkoal", "eruption", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "drought")

    /** A faster foe whose best hit takes about 60% of Torkoal. */
    private val foe = brain().roster.asSequence().map { brain().member(brain().proposed(it))!! }
        .first { f -> f.speed > torkoal.speed && f.ability != INTIMIDATE && f.damaging.none { it.priority != 0 } && f.damaging.maxOf { full(f, torkoal, it.id) } / torkoal.stats.hp in 0.55..0.65 }

    @Test fun outspedTorkoalDoesLessThanHalfOfItsFullEruption() {
        val d = duel(data, torkoal, foe, doubles = true)
        assertTrue("${foe.name}: ${d.mine!!.mean} of ${full(torkoal, foe, "eruption")}", d.mine!!.mean < full(torkoal, foe, "eruption") / 2)
    }

    @Test fun trickRoomTorkoalMovesFirstAtFullPower() {
        val d = duel(data, torkoal, foe, doubles = true, trickRoom = true)
        assertEquals(Order.FIRST, d.order)
        assertEquals(full(torkoal, foe, "eruption"), d.mine!!.mean, 1e-9)
    }

    @Test fun theSlowOnePicksAMoveThatDoesNotShrink() {
        val both = member("torkoal", "eruption", "heatwave", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "drought")
        assertEquals("heatwave", duel(data, both, foe, doubles = true).mine!!.moveId)
        assertEquals("eruption", duel(data, both, foe, doubles = true, trickRoom = true).mine!!.moveId)
    }

    @Test fun theFoesPartnerIsAllowedForInDoublesOnly() {
        val two = duel(data, torkoal, foe, doubles = true).mine!!.mean / full(torkoal, foe, "eruption")
        val one = duel(data, torkoal, foe, doubles = false).mine!!.mean / full(torkoal, foe, "eruption", doubles = false)
        assertTrue("$two < $one", two < one)
    }

    @Test fun damageThatDoesNotDependOnHpIsUnchanged() {
        val heat = member("torkoal", "heatwave", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "drought")
        assertEquals(full(heat, foe, "heatwave"), duel(data, heat, foe, doubles = true).mine!!.mean, 1e-9)
    }

    /** Three uses of a two-hit KO are the first hit's fault: it was halved, or it left 1 HP. */
    @Test fun multiscaleSashAndSturdyWorkOnce() {
        val hitter = member("baxcalibur", "glaiverush", nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32))
        val plain = member("dragonite", "roost", ability = "innerfocus")
        val scales = member("dragonite", "roost", ability = "multiscale")
        val sash = member("dragonite", "roost", ability = "innerfocus", item = "focussash")
        assertEquals(1, duel(data, hitter, plain, doubles = true).mine!!.uses)
        assertEquals(duel(data, hitter, plain, doubles = true).mine!!.mean / 2, duel(data, hitter, scales, doubles = true).mine!!.mean, 1.5)
        assertEquals(2, duel(data, hitter, sash, doubles = true).mine!!.uses)
    }

    @Test fun flailGrowsAsItsUserIsHit() {
        val user = member("torkoal", "flail", ability = "drought")
        assertTrue(duel(data, user, foe, doubles = false).mine!!.mean > full(user, foe, "flail", doubles = false))
    }

    /** A switch-in that already took a hit starts lower: it falls a turn sooner, and its Focus Sash is no help any more. */
    @Test fun aSideStartsAtItsOwnHp() {
        val hitter = member("baxcalibur", "glaiverush", nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32))
        val sash = member("dragonite", "roost", ability = "innerfocus", item = "focussash")
        val fresh = Duel(data, Fighter(hitter.attacker, hitter.moves, false), Fighter(sash.defender.copy(item = "focussash"), sash.moves, false), Field(doubles = true))
        val hurt = Duel(data, Fighter(hitter.attacker, hitter.moves, false), Fighter(sash.defender.copy(item = "focussash", hpPercent = 60), sash.moves, false), Field(doubles = true))
        assertEquals(2, fresh.result(hitter.speed, sash.speed).mine!!.uses)
        assertEquals(1, hurt.result(hitter.speed, sash.speed).mine!!.uses)
    }

    @Test fun oneUseMovesAreLeftOutOfEveryDuel() {
        val fake = member("incineroar", "fakeout", "hyperbeam", "explosion", "focuspunch")
        assertEquals(emptyList<String>(), Fighter(fake.attacker, fake.moves, false).moves.map { it.id })
    }

    /** From 80%, a hit of 42 to 50% leaves half or less: a Sitrus Berry still held heals a quarter and buys a turn. At 40% it was eaten already. */
    @Test fun aSitrusBerryStillHeldWorksFromPartHp() {
        val hitter = brain().roster.asSequence().map { brain().member(brain().proposed(it))!! }
            .first { f -> f.speed > torkoal.speed && f.ability != INTIMIDATE && f.damaging.none { it.priority != 0 } && f.damaging.maxOf { full(f, torkoal, it.id) } / torkoal.stats.hp in 0.42..0.50 }
        fun uses(hp: Int, sitrus: Boolean) = Duel(data, Fighter(torkoal.defender.copy(hpPercent = hp), torkoal.moves, sitrus), Fighter(hitter.attacker, hitter.moves, false), Field(doubles = true))
            .result(torkoal.speed, hitter.speed).theirs!!.uses!!
        assertTrue("${hitter.name}: ${uses(80, true)} vs ${uses(80, false)}", uses(80, true) > uses(80, false))
        assertEquals(uses(40, false), uses(40, true))
    }

    /** A Haban Berry still held halves the first Dragon hit, from part HP too. */
    @Test fun aResistBerryStillHeldWorksFromPartHp() {
        val hitter = member("baxcalibur", "glaiverush", nature = Nature.ADAMANT, sp = Stats(0, 32, 0, 0, 0, 32))
        val target = member("dragonite", "roost", ability = "innerfocus")
        fun first(item: String?, hp: Int) = Duel(data, Fighter(hitter.attacker, hitter.moves, false), Fighter(target.defender.copy(item = item, hpPercent = hp), target.moves, false), Field(doubles = true))
            .result(hitter.speed, target.speed).mine!!.mean
        assertEquals(first(null, 60) / 2, first("habanberry", 60), 1.5)
    }
}
