package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** What 142 real top-8 teams of December 2026 showed the grade was blind to: own Tailwind, priority attacks and set-up as a way to win. */
class ProvenPlansTest {
    private val b = MetaBrainFixture.brain
    private fun mon(id: String, ability: String, item: String, nature: Nature, sp: Stats, vararg moves: String) = TeamSlot(id, ability, item, nature, sp, moves.toList())
    private val fast = Stats(2, 0, 0, 32, 0, 32)
    private val hard = Stats(32, 32, 2, 0, 0, 0)

    private val rillaboom = mon("rillaboom", "grassysurge", "assaultvest", Nature.ADAMANT, hard, "woodhammer", "grassyglide", "uturn", "highhorsepower")
    private val dragonite = mon("dragonite", "innerfocus", "choiceband", Nature.ADAMANT, hard, "extremespeed", "rockslide", "aerialace", "stompingtantrum")
    private val kingambit = mon("kingambit", "defiant", "blackglasses", Nature.ADAMANT, hard, "kowtowcleave", "suckerpunch", "ironhead", "protect")
    private val indeedee = mon("indeedeef", "psychicsurge", "sitrusberry", Nature.BOLD, Stats(32, 0, 32, 0, 2, 0), "psychic", "followme", "helpinghand", "protect")
    private val talonflame = mon("talonflame", "galewings", "expertbelt", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "dualwingbeat", "flareblitz", "tailwind", "protect")
    private val regidrago = mon("regidrago", "dragonsmaw", "lifeorb", Nature.TIMID, fast, "dragonenergy", "dracometeor", "earthpower", "protect")
    private val gengar = mon("gengar", "cursedbody", "gengarite", Nature.TIMID, fast, "sludgebomb", "shadowball", "focusblast", "protect")
    private fun part(ms: List<TeamSlot>, p: Part) = b.score(ms).parts.first { it.part == p }

    @Test fun ownTailwindMeetsTheirsAsHalfATool() {
        val with = part(listOf(regidrago, gengar, talonflame), Part.DISRUPTION)
        val without = part(listOf(regidrago, gengar, talonflame.copy(moves = listOf("dualwingbeat", "flareblitz", "uturn", "protect"))), Part.DISRUPTION)
        assertEquals("disrupt:wind", with.reasons.single().key)
        assertTrue("${with.points} against ${without.points}", with.points > without.points && with.points <= with.max / 2)
    }

    @Test fun priorityAttacksCountTowardSpeedControl() {
        val m = { s: TeamSlot -> b.member(s)!! }
        assertTrue(m(kingambit).strikesFirst)
        assertFalse("Extreme Speed is Normal, Dragonite is not", m(dragonite).strikesFirst)
        assertFalse(m(rillaboom).strikesFirst)
        assertTrue(m(rillaboom).strikesOnGrass)
        assertFalse("no Stat Points in Attack", m(kingambit.copy(sp = Stats(32, 0, 2, 0, 32, 0))).strikesFirst)
        val two = part(listOf(rillaboom, kingambit), Part.SPEED_CONTROL)
        assertEquals("No speed control, but 2 attackers have priority", two.reasons.single { it.points < 0 }.text)
        assertTrue(two.points > part(listOf(kingambit), Part.SPEED_CONTROL).points)
        assertEquals("Psychic Terrain stops priority", 0.0, part(listOf(kingambit, indeedee), Part.SPEED_CONTROL).points, 1e-9)
    }

    /** Owner 2027-01-01: "Why would u suggest to remove grassy glide when its basically a staple and it's a form of speed control". */
    @Test fun grassyGlideBacksUpASpeedSetterAndIsNeverTakenAway() {
        val setter = talonflame.copy(ability = "flamebody") // no move of its own goes first
        val wind = part(listOf(setter, regidrago), Part.SPEED_CONTROL)
        val backed = part(listOf(setter, regidrago, rillaboom), Part.SPEED_CONTROL)
        assertTrue("${backed.points} against ${wind.points}", backed.points > wind.points)
        println("speed: ${wind.points} -> ${backed.points} ${backed.reasons.map { it.key to it.text }}")
        assertTrue("${backed.reasons}", backed.reasons.any { it.text == "One speed setter, backed up by attacks that move first" })
        val live = MetaBrainFixture.brain
        val team = MetaBrainFixture.usualTeam("garchomp", "dragonite", "gholdengo", "rillaboom", "politoed", "sneasler")
        val members = live.membersOf(team)
        fun stays(i: Int, id: String) = stapleMove(live, members, team[i], live.member(team[i])!!, team[i].moves.indexOf(id).also { assertTrue("$id in ${team[i].moves}", it >= 0) })
        assertTrue(stays(3, "grassyglide"))
        for (f in GapCheck.fresh(live, team, null, null).swaps(20_000L).gaps.flatMap { it.fixes }.filter { it.change.slot == 3 && it.kind != FixKind.SWAP })
            assertTrue("${f.change.from} -> ${f.change.to}", "grassyglide" in applyChanges(team, listOf(f.change))[3].moves)
        assertTrue("grassyglide" in fitTeam(live, team, 3)!!.slot.moves)
    }

    @Test fun setUpRaisesWhatThePokemonAttacksWith() {
        val moves = b.data.movesById
        val fists = b.member(mon("cobalion", "justified", "leftovers", Nature.IMPISH, Stats(32, 0, 32, 0, 2, 0), "ironhead", "bodypress", "irondefense", "protect"))!!
        assertNotNull(fists.ownSetUp(moves.getValue("irondefense")))
        assertNull(b.member(fists.slot.copy(moves = listOf("ironhead", "closecombat", "irondefense", "protect")))!!.ownSetUp(moves.getValue("irondefense")))
        assertEquals(1, fists.afterSetUp.size)
    }
}
