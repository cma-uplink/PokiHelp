package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Plan 1 Task 2: move scores count the ability, partner-hitting spread moves, Foul Play, recoil and terrain. */
class ScoringTest {
    private fun move(id: String) = data.movesById.getValue(id)
    private fun species(id: String) = data.speciesById.getValue(id)
    private val adv = BuildAdvisor(data, doubles = true, threats = emptyList())
    private val singles = BuildAdvisor(data, false, emptyList())
    private fun needsWith(vararg s: TeamSlot) = adv.needs(s.map { memberFacts(data, it)!! })

    @Test fun megaLauncherBoostsPulseMovesInTheScore() { val claw = species("clawitzer"); val n = adv.needs(emptyList())
        val boosted = adv.damageUtility(move("waterpulse"), emptyList(), claw, "megalauncher", n, false)
        assertEquals(78.75, boosted.value, 1e-9) // 60 × 1.5 STAB × 1.5 = 135; × 0.45 = 60.75; + 18 for three gap types
        assertEquals(58.5, adv.damageUtility(move("waterpulse"), emptyList(), claw, null, n, false).value, 1e-9)
        assertTrue(boosted.reasons.any { it.text == "Mega Launcher ×1.5" })
        assertTrue(adv.damageUtility(move("surf"), emptyList(), claw, "megalauncher", n, false).value <
            adv.damageUtility(move("muddywater"), emptyList(), claw, "megalauncher", n, false).value) } // Surf hits the partner
    @Test fun earthquakeLosesToRockSlideWithoutAnImmunePartner() { val gross = species("metagross")
        val plain = needsWith(mon("incineroar", "fakeout", "partingshot"))
        val eq = adv.damageUtility(move("earthquake"), emptyList(), gross, "clearbody", plain, false)
        val rs = adv.damageUtility(move("rockslide"), emptyList(), gross, "clearbody", plain, false)
        // Rock Slide is 95% accurate in the Champions data (the brief's 52.93125 assumed 90%): 75 × 0.95 × 1.15 × 0.45 + 18.
        assertEquals(49.5, eq.value, 1e-9); assertEquals(54.871875, rs.value, 1e-9); assertTrue(eq.value < rs.value)
        assertTrue(eq.reasons.first().text.endsWith(", also hits your partner"))
        val flying = needsWith(mon("talonflame", "tailwind", "protect"))
        val eq2 = adv.damageUtility(move("earthquake"), emptyList(), gross, "clearbody", flying, false)
        assertEquals(69.75, eq2.value, 1e-9); assertTrue(eq2.reasons.first().text.endsWith("Talonflame is immune"))
        assertEquals(65.25, adv.damageUtility(move("earthquake"), emptyList(), species("garchomp"), "roughskin", plain, false).value, 1e-9) } // STAB still beats Rock Slide
    @Test fun foulPlayUsesTheFoesAttackAndIsNotPhysical() { val giraf = species("farigiraf"); val n = adv.needs(emptyList())
        assertEquals(50.86, adv.damageUtility(move("foulplay"), emptyList(), giraf, "armortail", n, false).value, 0.01) // 95 × 100/110 × 0.45 + 12
        val atk = listOf(move("psychic"), move("foulplay"), move("doubleedge"))
        assertEquals(Nature.MODEST, adv.chooseNature(giraf, atk, atk, support = false, trMember = false, needs = n).first)
        val sp = adv.chooseSp(giraf, Nature.MODEST, atk, support = false, trMember = false, needs = n).first
        assertEquals(32, sp.spa); assertEquals(0, sp.atk) }
    @Test fun recoilCostsAndRockHeadPays() { val giraf = species("farigiraf"); val n = adv.needs(emptyList())
        val de = move("doubleedge"); assertTrue(de.recoil)
        val clean = adv.damageUtility(de.copy(recoil = false), emptyList(), giraf, null, n, false).value
        assertEquals(clean * 0.85, adv.damageUtility(de, emptyList(), giraf, null, n, false).value, 1e-9)
        assertEquals(clean, adv.damageUtility(de, emptyList(), giraf, "rockhead", n, false).value, 1e-9) }
    @Test fun terrainMovesNeedTheTerrain() {
        assertEquals(1.5 to true, terrainBoost(move("expandingforce"), setOf(FieldKind.PSYCHIC), userGrounded = true))
        assertNull(terrainBoost(move("expandingforce"), setOf(FieldKind.PSYCHIC), userGrounded = false))
        assertEquals(2.0 to false, terrainBoost(move("risingvoltage"), setOf(FieldKind.ELECTRIC), userGrounded = true))
        assertNull(terrainBoost(move("risingvoltage"), emptySet(), true))
        val giraf = species("farigiraf"); val with = needsWith(mon("indeedeef", "psychicterrain", "followme", ability = "psychicsurge"))
        val ef = adv.damageUtility(move("expandingforce"), emptyList(), giraf, null, with, false)
        assertTrue(ef.value > adv.damageUtility(move("expandingforce"), emptyList(), giraf, null, adv.needs(emptyList()), false).value)
        assertTrue(ef.reasons.any { "Psychic Terrain" in it.text }) }
    @Test fun ateMovesTakeTheirNewTypeAndStab() {
        val hv = singles.damageUtility(move("hypervoice"), emptyList(), species("sylveon"), "pixilate", singles.needs(emptyList()), false)
        assertEquals(90.9, hv.value, 1e-9) // 90 × 1.2 × 1.5 STAB Fairy = 162; × 0.45 = 72.9; + 18
        assertTrue(hv.reasons.first().text.startsWith("STAB Fairy")) }
    @Test fun adaptabilityStillDoublesStab() =
        assertEquals(81.0, singles.damageUtility(move("hypervoice"), emptyList(), species("porygonz"), "adaptability", singles.needs(emptyList()), false).value, 1e-9)
    @Test fun theAbilityIsRescoredByWhatItBoosts() { val claw = species("clawitzer")
        val (_, why) = adv.chooseAbility(claw, claw, setOf("waterpulse", "darkpulse", "dragonpulse", "aurasphere"), adv.needs(emptyList()), mon("clawitzer"))
        assertEquals("Mega Launcher boosts 4 of 4 moves", why.single().text) }
    @Test fun megaHolderScoresWithTheMegaAbility() { val b = brain()
        val mega = mon("blastoise", "waterpulse", "icebeam", item = "blastoisinite"); val n = b.builds.needs(emptyList())
        assertEquals(20.25, b.builds.valueOnSlot(mega, move("waterpulse"), n) - b.builds.valueOnSlot(mega.copy(item = null), move("waterpulse"), n), 1e-9) // 0.45 × (135 − 90)
        // The proposal must score with Mega Launcher too: at least one pulse move, each with the boost line (no vacuous pass).
        val pulses = b.buildFor(six(mega), 0).moves.filter { move(it.moveId).has("pulse") }
        assertTrue("Blastoise-Mega proposes no pulse move", pulses.isNotEmpty())
        pulses.forEach { m -> assertTrue(m.moveId, m.reasons.any { it.text == "Mega Launcher ×1.5" }) } }

    // Carry-overs from review.

    @Test fun ateTypeDrivesStabTheSameTypeCheckAndTheText() {
        val sylveon = species("sylveon"); val n = singles.needs(emptyList())
        assertEquals("Fairy", AbilityEffects.typeAfterAbility("pixilate", move("hypervoice")))
        assertTrue(singles.damageUtility(move("hypervoice"), emptyList(), sylveon, null, n, false).reasons.first().text.startsWith("Normal coverage"))
        // A Pixilate Hyper Voice after Moonblast is a second Fairy move: the same-type cost applies.
        val afterMoonblast = singles.damageUtility(move("hypervoice"), listOf(Pick(move("moonblast"), 0.0, emptyList())), sylveon, "pixilate", n, false)
        assertEquals(90.9 - 18 - 35, afterMoonblast.value, 1e-9) // no new gaps after a Fairy move, and −35 for the same type
        assertTrue(singles.damageUtility(move("hypervoice"), emptyList(), species("talonflame"), "aerilate", n, false).reasons.first().text.startsWith("STAB Flying"))
    }

    /** Decision: Huge Power and Pure Power double Foul Play and Body Press, as the calc does (its Atk modifiers follow the category). */
    @Test fun hugePowerDoublesFoulPlayAndBodyPressLikeTheCalc() { val n = singles.needs(emptyList())
        val mawile = species("mawile") // 85 Atk, 85 Def, 55 SpA: Body Press fit 1.0; Fighting covers 5 gap types (+18)
        assertEquals(54.0, singles.damageUtility(move("bodypress"), emptyList(), mawile, null, n, false).value, 1e-9) // 80 × 0.45 + 18
        assertEquals(90.0, singles.damageUtility(move("bodypress"), emptyList(), mawile, "hugepower", n, false).value, 1e-9) // 160 × 0.45 + 18
        val medicham = species("medicham") // 60 Atk, 60 SpA: Foul Play's borrowed 100 Atk caps fit at 1.0; Dark covers 2 gap types (+12)
        assertEquals(54.75, singles.damageUtility(move("foulplay"), emptyList(), medicham, null, n, false).value, 1e-9) // 95 × 0.45 + 12
        assertEquals(97.5, singles.damageUtility(move("foulplay"), emptyList(), medicham, "purepower", n, false).value, 1e-9) // 190 × 0.45 + 12
    }
}
