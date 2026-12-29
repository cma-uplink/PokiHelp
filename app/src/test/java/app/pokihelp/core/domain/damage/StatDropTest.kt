package app.pokihelp.core.domain.damage

import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Test

/** Vs the meta's stat drops: a foe's Intimidate or Snarl, as the hit Pokémon's ability takes it (Showdown). */
class StatDropTest {
    private val none = emptyMap<Stat, Int>()

    @Test fun intimidateLowersAttackThroughTheAbility() {
        assertEquals(mapOf(Stat.ATK to -1), statDropBoosts(StatDrop.INTIMIDATE, "roughskin"))
        assertEquals(mapOf(Stat.ATK to -1), statDropBoosts(StatDrop.INTIMIDATE, null))
        assertEquals(mapOf(Stat.ATK to 1), statDropBoosts(StatDrop.INTIMIDATE, "defiant"))
        assertEquals(mapOf(Stat.ATK to -1, Stat.SPA to 2), statDropBoosts(StatDrop.INTIMIDATE, "competitive"))
        for (a in listOf("clearbody", "whitesmoke", "fullmetalbody")) assertEquals(a, none, statDropBoosts(StatDrop.INTIMIDATE, a))
        assertEquals(mapOf(Stat.ATK to 1), statDropBoosts(StatDrop.INTIMIDATE, "contrary"))
        assertEquals(mapOf(Stat.ATK to -2), statDropBoosts(StatDrop.INTIMIDATE, "simple"))
        assertEquals(intimidateBoosts("innerfocus"), statDropBoosts(StatDrop.INTIMIDATE, "innerfocus"))
    }

    @Test fun snarlLowersSpAtkThroughTheAbility() {
        assertEquals(mapOf(Stat.SPA to -1), statDropBoosts(StatDrop.SNARL, "roughskin"))
        assertEquals(mapOf(Stat.SPA to -1), statDropBoosts(StatDrop.SNARL, null))
        assertEquals(mapOf(Stat.SPA to -1, Stat.ATK to 2), statDropBoosts(StatDrop.SNARL, "defiant"))
        assertEquals(mapOf(Stat.SPA to 1), statDropBoosts(StatDrop.SNARL, "competitive")) // -1, then +2
        for (a in listOf("clearbody", "whitesmoke", "fullmetalbody", "mirrorarmor")) assertEquals(a, none, statDropBoosts(StatDrop.SNARL, a))
        assertEquals(mapOf(Stat.SPA to 1), statDropBoosts(StatDrop.SNARL, "contrary"))
        assertEquals(mapOf(Stat.SPA to -2), statDropBoosts(StatDrop.SNARL, "simple"))
        // Only Intimidate is stopped by these, or turned by Guard Dog.
        for (a in listOf("hypercutter", "innerfocus", "oblivious", "owntempo", "scrappy", "guarddog")) assertEquals(a, mapOf(Stat.SPA to -1), statDropBoosts(StatDrop.SNARL, a))
    }

    @Test fun icyWindLowersSpeedThroughTheAbility() {
        assertEquals(mapOf(Stat.SPE to -1), statDropBoosts(StatDrop.ICY_WIND, null))
        assertEquals(mapOf(Stat.SPE to -1), statDropBoosts(StatDrop.ICY_WIND, "hypercutter"))
        assertEquals(mapOf(Stat.SPE to -1, Stat.ATK to 2), statDropBoosts(StatDrop.ICY_WIND, "defiant"))
        assertEquals(mapOf(Stat.SPE to -1, Stat.SPA to 2), statDropBoosts(StatDrop.ICY_WIND, "competitive"))
        assertEquals(mapOf(Stat.SPE to 1), statDropBoosts(StatDrop.ICY_WIND, "contrary"))
        assertEquals(mapOf(Stat.SPE to -2), statDropBoosts(StatDrop.ICY_WIND, "simple"))
        for (a in listOf("clearbody", "whitesmoke", "fullmetalbody", "mirrorarmor")) assertEquals(a, none, statDropBoosts(StatDrop.ICY_WIND, a))
    }

    @Test fun partingShotLowersBothAttacksThroughTheAbility() {
        assertEquals(mapOf(Stat.ATK to -1, Stat.SPA to -1), statDropBoosts(StatDrop.PARTING_SHOT, null))
        assertEquals(mapOf(Stat.SPA to -1), statDropBoosts(StatDrop.PARTING_SHOT, "hypercutter"))
        assertEquals(mapOf(Stat.ATK to 3, Stat.SPA to -1), statDropBoosts(StatDrop.PARTING_SHOT, "defiant")) // two drops, two answers
        assertEquals(mapOf(Stat.ATK to -1, Stat.SPA to 3), statDropBoosts(StatDrop.PARTING_SHOT, "competitive"))
        assertEquals(mapOf(Stat.ATK to 1, Stat.SPA to 1), statDropBoosts(StatDrop.PARTING_SHOT, "contrary"))
        for (a in listOf("clearbody", "whitesmoke", "fullmetalbody", "mirrorarmor", "soundproof", "goodasgold")) assertEquals(a, none, statDropBoosts(StatDrop.PARTING_SHOT, a))
    }
}
