package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.CHAMPIONS_NATURES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

/** The set-sense check and its repair (owner 2026-12-27): each rule, its exceptions, and that a repair changes as little as it can. */
class SetSenseTest {
    private val maxAtk = Stats(2, 32, 0, 0, 0, 32)
    private val maxSpa = Stats(2, 0, 0, 32, 0, 32)
    private val bulk = Stats(32, 0, 32, 0, 2, 0)

    private fun fine(s: TeamSlot) { assertEquals(emptyList<String>(), setProblems(data, s)); assertSame("nothing to repair", s, repairSet(data, s)) }

    /** [s] has a problem with [words] in it; the repaired set has none, keeps its moves and total, and repairs to itself. */
    private fun mended(s: TeamSlot, words: String, context: SetContext = SetContext()): TeamSlot {
        val problems = setProblems(data, s, context.plan)
        assertTrue("$problems", problems.any { words in it })
        val r = repairSet(data, s, context)
        assertEquals("$r", emptyList<String>(), setProblems(data, r, context.plan))
        assertEquals(s.moves, r.moves); assertEquals(s.ability, r.ability); assertEquals(s.sp.total, r.sp.total)
        assertTrue("$r", Stat.entries.all { r.sp[it] in 0..data.rules.maxSpPerStat } && r.nature in CHAMPIONS_NATURES)
        assertSame(r, repairSet(data, r, context))
        return r
    }

    @Test fun theOwnersSalamence() {
        val r = mended(mon("salamence", "outrage", "dualwingbeat", "rockslide", "tailwind", nature = Nature.CAREFUL, sp = Stats(32, 0, 0, 0, 15, 19)), "No Stat Points in Attack")
        assertEquals(Nature.ADAMANT, r.nature)
        assertEquals("its Speed stays", Stats(15, 32, 0, 0, 0, 19), r.sp)
    }

    @Test fun pointsAndNatureInAStatNoAttackUses() {
        val r = mended(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", nature = Nature.MODEST, sp = maxSpa), "Sp. Atk with no special attack")
        assertEquals(Nature.ADAMANT, r.nature); assertEquals(maxAtk, r.sp)
        val g = mended(mon("gengar", "shadowball", "sludgebomb", "protect", "willowisp", nature = Nature.JOLLY, sp = maxAtk), "Attack with no physical attack")
        assertEquals("+Speed stays", Nature.TIMID, g.nature); assertEquals(maxSpa, g.sp)
        // A support's wasted points go to bulk, never to Speed.
        val f = mended(mon("farigiraf", "trickroom", "helpinghand", "psychic", "protect", nature = Nature.CALM, sp = Stats(20, 32, 0, 0, 14, 0)), "Attack with no physical attack")
        assertEquals(Stats(32, 0, 0, 0, 32, 0).total + 2, f.sp.total); assertEquals(0, f.sp.spe); assertEquals(Nature.CALM, f.nature)
    }

    @Test fun aNatureThatLowersTheAttacks() {
        assertEquals(Nature.ADAMANT, mended(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", nature = Nature.MODEST, sp = maxAtk), "lowers Attack").nature)
        assertEquals(Nature.TIMID, mended(mon("gengar", "shadowball", "sludgebomb", "protect", "icywind", nature = Nature.JOLLY, sp = maxSpa), "lowers Sp. Atk").nature)
        // Chip on the way out is no reason: Modest with U-turn is what players run.
        fine(mon("gholdengo", "makeitrain", "shadowball", "uturn", "protect", nature = Nature.MODEST, sp = maxSpa))
    }

    @Test fun bodyPressAndFoulPlay() {
        // Body Press uses Defense: +Def, −Atk and no Attack points suit it; −Def does not, and Attack points do nothing for it.
        fine(mon("archaludon", "bodypress", "protect", "stealthrock", nature = Nature.BOLD, sp = bulk))
        assertTrue(setProblems(data, mon("archaludon", "bodypress", "protect", nature = Nature.HASTY, sp = bulk)).any { "lowers Defense" in it })
        val press = mended(mon("archaludon", "bodypress", "protect", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0)), "Attack with no physical attack")
        assertEquals(0, press.sp.atk)
        // Foul Play uses the foe's Attack.
        fine(mon("grimmsnarl", "foulplay", "reflect", "lightscreen", "taunt", nature = Nature.BOLD, sp = bulk))
        assertEquals(0, mended(mon("grimmsnarl", "foulplay", "reflect", "taunt", nature = Nature.ADAMANT, sp = maxAtk), "Attack with no physical attack").sp.atk)
    }

    @Test fun specialMovesThatHitDefenseAreSpecial() {
        fine(mon("hatterene", "psyshock", "dazzlinggleam", "protect", nature = Nature.MODEST, sp = maxSpa))
    }

    @Test fun aSupportMayStayAtZero() {
        fine(mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", nature = Nature.CAREFUL, sp = Stats(32, 0, 14, 0, 20, 0)))
        fine(mon("whimsicott", "tailwind", "moonblast", "encore", "protect", nature = Nature.TIMID, sp = Stats(32, 0, 2, 0, 0, 32)))
        fine(TeamSlot("garchomp")) // an empty set is unfinished, not senseless
        fine(mon("garchomp", "earthquake", "dragonclaw", "rockslide"))
    }

    @Test fun trickRoomSetsStaySlow() {
        fine(mon("farigiraf", "trickroom", "psychic", "hypervoice", "protect", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0)))
        val careful = mended(mon("camerupt", "eruption", "heatwave", "earthpower", "trickroom", item = "cameruptite", nature = Nature.BRAVE, sp = Stats(32, 32, 2, 0, 0, 0)), "Attack with no physical attack")
        assertEquals(Nature.QUIET, careful.nature); assertEquals(Stats(32, 0, 2, 32, 0, 0), careful.sp); assertEquals("the stone stays", "cameruptite", careful.item)
        val fast = mended(mon("farigiraf", "trickroom", "psychic", "hypervoice", "protect", nature = Nature.TIMID, sp = Stats(32, 0, 2, 32, 0, 0)), "raises Speed with no Speed Stat Points")
        assertEquals(Nature.QUIET, fast.nature); assertEquals(0, fast.sp.spe)
    }

    @Test fun aRoleAskedForBulkKeepsZeroAttack() {
        val s = mon("camerupt", "eruption", "heatwave", "earthpower", "protect", nature = Nature.CALM, sp = Stats(32, 0, 4, 0, 30, 0))
        assertEquals(emptyList<String>(), setProblems(data, s, bulkRole = true))
        assertSame(s, repairSet(data, s, SetContext(bulkRole = true)))
        val wasted = s.copy(nature = Nature.ADAMANT, sp = Stats(32, 30, 4, 0, 0, 0))
        val r = repairSet(data, wasted, SetContext(bulkRole = true))
        assertEquals(0, r.sp.atk); assertEquals(0, r.sp.spa); assertEquals(emptyList<String>(), setProblems(data, r, bulkRole = true))
    }

    @Test fun minimumSpeedInTailwind() {
        val slow = mon("salamence", "outrage", "dualwingbeat", "rockslide", "tailwind", nature = Nature.BRAVE, sp = maxAtk)
        assertEquals(Nature.ADAMANT, mended(slow, "lowers Speed on a Tailwind attacker").nature)
        // On its own a Brave Garchomp is fine; on a Tailwind team it is not, and beside a Trick Room setter it is again.
        val chomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", nature = Nature.BRAVE, sp = Stats(32, 32, 2, 0, 0, 0))
        fine(chomp)
        mended(chomp, "lowers Speed", SetContext(SpeedPlan.TAILWIND))
        assertEquals(emptyList<String>(), setProblems(data, chomp, SpeedPlan.TRICK_ROOM))
        assertEquals(emptyList<String>(), setProblems(data, chomp, SpeedPlan.DUAL))
        // An Iron Ball is there to make it slow: the Speed points go to bulk and the nature to its attacks. Without the plan the set is the user's business.
        val ball = chomp.copy(item = "ironball", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32))
        assertEquals(emptyList<String>(), setProblems(data, ball))
        val calm = repairSet(data, ball, SetContext(SpeedPlan.TRICK_ROOM))
        assertEquals(emptyList<String>(), setProblems(data, calm, SpeedPlan.TRICK_ROOM))
        assertEquals("ironball", calm.item)
        assertEquals(0, calm.sp.spe)
        assertEquals(Nature.BRAVE, calm.nature)
        assertEquals(ball.sp.total, calm.sp.total)
    }

    /** Fake Out fails after the first turn, so a Choice item that locks it leaves the holder with nothing (0.48.0's Choice Scarf Tinkaton). */
    @Test fun aChoiceItemNeverLocksFakeOut() {
        val tink = mon("tinkaton", "gigatonhammer", "playrough", "fakeout", "rockslide", item = "choicescarf", nature = Nature.JOLLY, sp = maxAtk)
        assertEquals("airballoon", mended(tink, "locks it into Fake Out", SetContext(usual = listOf("choicescarf", "choiceband", "airballoon"))).item)
        assertEquals("with nothing usual", "sitrusberry", mended(tink, "locks it into Fake Out").item)
        val roar = mon("incineroar", "fakeout", "flareblitz", "darkestlariat", "uturn", item = "choiceband", nature = Nature.ADAMANT, sp = maxAtk)
        assertEquals("sitrusberry", mended(roar, "locks it into Fake Out").item)
        fine(tink.copy(item = "assaultvest"))
    }

    @Test fun itemsThatFightTheMoves() {
        val chomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "stompingtantrum", nature = Nature.JOLLY, sp = maxAtk)
        assertEquals("choiceband", mended(chomp.copy(item = "choicespecs"), "no special attack", SetContext(usual = listOf("choiceband"))).item)
        // Item Clause: the band is taken, so what players run comes next, then a plain item.
        assertEquals("lifeorb", mended(chomp.copy(item = "choicespecs"), "no special attack", SetContext(taken = setOf("choiceband"), usual = listOf("choiceband", "lifeorb"))).item)
        assertEquals("leftovers", mended(chomp.copy(item = "choicespecs"), "no special attack", SetContext(taken = setOf("choiceband", "sitrusberry"))).item)
        assertEquals("choicespecs", mended(mon("gengar", "shadowball", "sludgebomb", "dazzlinggleam", "icywind", item = "choiceband", nature = Nature.TIMID, sp = maxSpa), "no physical attack", SetContext(usual = listOf("choicespecs"))).item)
        val vest = mended(mon("rillaboom", "fakeout", "woodhammer", "grassyglide", "protect", item = "assaultvest", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0)), "blocks Protect")
        assertNotNull(vest.item)
        fine(mon("rillaboom", "fakeout", "woodhammer", "grassyglide", "uturn", item = "assaultvest", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0)))
        mended(mon("sinistcha", "ragepowder", "strengthsap", "trickroom", "protect", item = "lifeorb", nature = Nature.BOLD, sp = bulk), "with no attacks")
        mended(mon("sinistcha", "ragepowder", "strengthsap", "trickroom", "protect", item = "expertbelt", nature = Nature.BOLD, sp = bulk), "with no attacks")
        mended(mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "choicescarf", nature = Nature.JOLLY, sp = maxAtk), "locks it into Protect")
        // An item the engine may not touch stays.
        val own = chomp.copy(item = "choicespecs")
        assertEquals("choicespecs", repairSet(data, own, SetContext(keepItem = true)).item)
    }

    // --- Moves out of place (0.49.0) ---------------------------------------------------------------------------------------------

    private val shares = linkedMapOf("electroshot" to 0.94, "flashcannon" to 0.72, "dragonpulse" to 0.70, "snarl" to 0.50, "protect" to 0.46, "aurasphere" to 0.30)
    private val archaludon = mon("archaludon", "electroshot", "flashcannon", "dragonpulse", "snarl", item = "assaultvest", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0))

    @Test fun aLockingMoveGivesWayToTheSameTypeAndCategory() {
        val s = mon("garchomp", "outrage", "earthquake", "rockslide", "protect", nature = Nature.JOLLY, sp = maxAtk)
        val used = mapOf("earthquake" to 0.95, "swordsdance" to 0.6, "dragonclaw" to 0.5, "outrage" to 0.3)
        assertEquals(listOf("dragonclaw", "earthquake", "rockslide", "protect"), repairSet(data, s, SetContext(moves = used)).moves)
        assertSame("half its players run it", s, repairSet(data, s, SetContext(moves = used + ("outrage" to 0.5))))
        assertSame("the user's own move", s, repairSet(data, s, SetContext(moves = used, ownMoves = setOf("outrage"))))
        assertSame("a kept place", s.copy(keep = setOf(0)).moves, repairSet(data, s.copy(keep = setOf(0)), SetContext(moves = used)).moves)
        assertSame("nothing asked", s, repairSet(data, s))
        // No Dragon attack among the used ones: the next most used move it lacks.
        assertEquals("swordsdance", repairSet(data, s, SetContext(moves = used - "dragonclaw")).moves[0])
        // No usage at all: the strongest attack of the type and category it learns.
        val plain = repairSet(data, s, SetContext(moves = emptyMap())).moves[0]
        assertTrue("$plain", data.movesById.getValue(plain!!).let { it.type == "Dragon" && it.category == "Physical" && it.id !in LOCK_MOVES })
    }

    @Test fun electroShotNeedsRainOrAPowerHerb() {
        fun fixed(rain: Boolean?, item: String? = "assaultvest") = repairSet(data, archaludon.copy(item = item), SetContext(moves = shares, rain = rain))
        assertSame("electroshot", fixed(true).moves[0])
        assertSame("the team is not full yet", "electroshot", fixed(null).moves[0])
        assertSame("electroshot", fixed(false, "powerherb").moves[0])
        assertEquals("Protect would clash with its Assault Vest", "aurasphere", fixed(false).moves[0])
        assertEquals("the next most used", "protect", fixed(false, "leftovers").moves[0])
        assertEquals("assaultvest", fixed(false).item)
    }

    @Test fun rainComesFromAnAbilityOrRainDance() {
        fun team(vararg ids: String) = ids.map { memberFacts(data, mon(it))!! }
        val dry = team("archaludon", "garchomp", "incineroar", "farigiraf", "kingambit", "whimsicott")
        assertEquals(false, rainOf(dry)); assertEquals(null, rainOf(dry.take(5)))
        assertEquals(true, rainOf(dry.take(2) + memberFacts(data, mon("pelipper", "protect").copy(ability = "drizzle"))!!))
        assertEquals(true, rainOf(dry.take(3) + memberFacts(data, mon("farigiraf", "raindance"))!!))
    }

    /** A Choice Band raises no special attack, so a proposed set runs none beside two it does raise. The user's own moves stay. */
    @Test fun aChoiceItemWithAnAttackItDoesNotRaise() {
        val s = mon("dragapult", "dragondarts", "phantomforce", "uturn", "shadowball", item = "choiceband", nature = Nature.JOLLY, sp = maxAtk)
        val used = mapOf("dragondarts" to 0.9, "phantomforce" to 0.5, "uturn" to 0.4, "shadowball" to 0.3, "dracometeor" to 0.2)
        val r = repairSet(data, s, SetContext(moves = used))
        assertEquals(s.moves.take(3), r.moves.take(3)); assertEquals("choiceband", r.item)
        val m = data.movesById.getValue(r.moves[3]!!)
        assertTrue("${m.id}", m.category == "Physical" && m.type !in setOf("Dragon", "Ghost", "Bug"))
        assertSame("it is the user's move", s, repairSet(data, s, SetContext(moves = used, ownMoves = setOf("shadowball"))))
        val specs = mon("gholdengo", "makeitrain", "shadowball", "uturn", "thunderbolt", item = "choicespecs", nature = Nature.MODEST, sp = maxSpa)
        assertSame("switching out is no damage plan", specs, repairSet(data, specs, SetContext(moves = mapOf("makeitrain" to 0.9))))
    }

    /** An Iron Ball on a set built for Speed, on a team without Trick Room, makes way for the next item players run. */
    @Test fun anIronBallNeedsTrickRoom() {
        val s = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "ironball", nature = Nature.JOLLY, sp = maxAtk)
        for (plan in listOf(SpeedPlan.NONE, SpeedPlan.TAILWIND)) assertEquals("lifeorb", mended(s, "halves the Speed", SetContext(plan, usual = listOf("ironball", "lifeorb"))).item)
        assertEquals("ironball", repairSet(data, s, SetContext(SpeedPlan.TRICK_ROOM)).item)
        assertSame("the team is not known yet", s, repairSet(data, s))
    }

    /** Hyper Beam costs a turn: a proposed set never runs it, however many players do. */
    @Test fun aMoveTheAppNeverSuggestsIsReplaced() {
        val s = mon("sylveon", "hypervoice", "detect", "quickattack", "hyperbeam", nature = Nature.MODEST, sp = maxSpa)
        val r = repairSet(data, s, SetContext(moves = mapOf("hypervoice" to 0.9, "hyperbeam" to 0.6, "moonblast" to 0.3)))
        assertEquals(listOf("hypervoice", "detect", "quickattack", "moonblast"), r.moves)
        assertSame("it is the user's move", s, repairSet(data, s, SetContext(moves = mapOf("hyperbeam" to 0.6), ownMoves = setOf("hyperbeam"))))
    }
}
