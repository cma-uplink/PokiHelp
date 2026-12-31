package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.calcMoveDamage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Preview plan 0.51.0, Task 3: each combo's real conditions, a line that only says what the calc shows, and the pair model playing it. */
class CombosTest {
    private val brain get() = MetaBrainFixture.brain
    private val table = PairTable(data)
    private val battle = PairBattle(data, table)
    private fun m(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun act(move: String, target: Int? = null) = PairAct(move, target)
    private val none: List<PairAct?> = listOf(null, null)

    /** The tournament library's team that holds all of [ids]. */
    private fun library(vararg ids: String, with: (List<TeamSlot>) -> Boolean = { true }): List<TeamSlot> =
        MetaBrainFixture.tournaments.tournaments.flatMap { it.teams }.map { it.slots }.first { s -> s.mapNotNull { it.speciesId }.containsAll(ids.toList()) && with(s) }

    private fun combos(slots: List<TeamSlot>) = combosOf(brain, brain.membersOf(slots))

    private val maushold = mon("maushold", "beatup", "followme", "taunt", "protect", item = "focussash", nature = Nature.JOLLY, sp = Stats(32, 0, 2, 0, 0, 32), ability = "friendguard")
    private val terrakion = mon("terrakion", "closecombat", "rockslide", "earthquake", "protect", item = "lifeorb", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), ability = "justified")
    private val farigiraf = mon("farigiraf", "bulldoze", "trickroom", "hypervoice", "protect", item = "sitrusberry", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "armortail")
    private val rhyperior = mon("rhyperior", "rockslide", "highhorsepower", "icepunch", "protect", item = "weaknesspolicy", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "solidrock")
    private val garchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", nature = Nature.JOLLY, sp = Stats(2, 32, 0, 0, 0, 32), ability = "roughskin")
    private val incineroar = mon("incineroar", "fakeout", "flareblitz", "partingshot", "protect", nature = Nature.CAREFUL, sp = Stats(32, 2, 0, 0, 32, 0), ability = "blaze")
    private val milotic = mon("milotic", "muddywater", "icebeam", "recover", "protect", nature = Nature.CALM, sp = Stats(32, 0, 2, 0, 32, 0), ability = "marvelscale")

    @Test fun theLibrarysOwnCombosAreFound() {
        val beatUp = combos(library("maushold", "terrakion")).first { it.kind == ComboKind.BEAT_UP }
        assertEquals("maushold" to "terrakion", beatUp.giver.id to beatUp.taker.id)
        assertTrue(beatUp.line, beatUp.line.startsWith("Beat Up from Maushold gives Terrakion +4 Attack and costs it up to ") && " then OHKOs " in beatUp.line)
        val policy = combos(library("farigiraf", "rhyperior")).first { it.kind == ComboKind.WEAKNESS_POLICY }
        assertEquals("farigiraf" to "rhyperior", policy.giver.id to policy.taker.id)
        assertTrue(policy.line, policy.line.startsWith("Bulldoze from Farigiraf sets off Rhyperior's Weakness Policy (+2 Attack and Sp. Atk) and costs it up to "))
        for (partner in listOf("dondozo", "salamence")) combos(library(partner, "armarouge")).filter { it.kind == ComboKind.WEAKNESS_POLICY }.forEach { println(it.line) }
        (combos(library("maushold", "terrakion")) + combos(library("farigiraf", "rhyperior"))).forEach { println("COMBO ${it.kind} ${it.line}") }
    }

    @Test fun beatUpCountsTheHealthyMembersAndNeedsJustified() {
        val two = pairCombos(brain, m(maushold), m(terrakion)).firstOrNull { it.kind == ComboKind.BEAT_UP }
        if (two != null) assertTrue(two.line, "+2 Attack" in two.line)
        val four = combos(listOf(maushold, terrakion, garchomp, milotic)).first { it.kind == ComboKind.BEAT_UP }
        assertTrue(four.line, "+4 Attack" in four.line)
        assertTrue(four.first)
        val six = combos(listOf(maushold, terrakion, garchomp, milotic, incineroar, farigiraf)).first { it.kind == ComboKind.BEAT_UP }
        assertTrue("four are brought: ${six.line}", "+4 Attack" in six.line)
        assertTrue(combos(listOf(maushold, garchomp, milotic, incineroar)).none { it.kind == ComboKind.BEAT_UP })
        // The Sash it breaks is said.
        val sash = combos(listOf(maushold.copy(item = null), terrakion.copy(item = "focussash"), garchomp, milotic)).first { it.kind == ComboKind.BEAT_UP }
        assertTrue(sash.line, "Focus Sash no longer holds" in sash.line)
    }

    /** Every "OHKOs X" is a sure KO with the combo and not one without it. */
    @Test fun aLineOnlyClaimsWhatTheCalcShows() {
        val ms = brain.membersOf(listOf(maushold, terrakion, garchomp, milotic))
        val c = combosOf(brain, ms).first { it.kind == ComboKind.BEAT_UP }
        val (move, foe) = Regex("""HP: (.+?)(?: \(\d+% to hit\))? then OHKOs (.+?)(?: through its .+?)?(?: and \d+ more.*)?(?:\. It also.*)?$""").find(c.line)!!.destructured
        val t = c.taker
        val th = brain.threats.first { it.name == foe }
        val mv = t.moves.first { it.name == move }
        val base = if (th.ability == INTIMIDATE) t.attackerIntimidated else t.attacker
        fun d(stage: Int) = calcMoveDamage(base.copy(boosts = base.boosts + (Stat.ATK to (base.boosts[Stat.ATK] ?: 0) + stage)), th.defender, mv, Field(true, duelWeather(t, th)), data.typeChart)
        assertTrue(c.line, d(4).min >= th.stats.hp)
        assertTrue(c.line, d(0).min < th.stats.hp || d(0).holdsOn)
    }

    @Test fun aSpreadHitThatKosItsOwnPartnerIsNoCombo() {
        // Earthquake into a 4× weak, frail holder: it never lives to use the raise.
        val frail = mon("heatran", "heatwave", "earthpower", "protect", item = "weaknesspolicy", nature = Nature.MODEST, sp = Stats(0, 0, 0, 32, 0, 32), ability = "flashfire")
        assertTrue(pairCombos(brain, m(garchomp), m(frail)).none { it.kind == ComboKind.WEAKNESS_POLICY })
        // And one that isn't hit at all, or not super effectively.
        assertTrue(pairCombos(brain, m(garchomp), m(mon("talonflame", "bravebird", "protect", item = "weaknesspolicy"))).none { it.kind == ComboKind.WEAKNESS_POLICY })
        assertTrue(pairCombos(brain, m(garchomp), m(milotic.copy(item = "weaknesspolicy"))).none { it.kind == ComboKind.WEAKNESS_POLICY })
    }

    @Test fun earthquakeBesideOneItCannotHit() {
        val balloon = mon("heatran", "heatwave", "earthpower", "protect", item = "airballoon", ability = "flashfire")
        fun safe(partner: TeamSlot) = pairCombos(brain, m(garchomp), m(partner)).firstOrNull { it.kind == ComboKind.SAFE_SPREAD }?.line
        assertTrue(safe(mon("talonflame", "bravebird", "protect"))!!, "(Flying type)" in safe(mon("talonflame", "bravebird", "protect"))!!)
        assertTrue(safe(mon("rotomwash", "hydropump", "protect"))!!, "(Levitate)" in safe(mon("rotomwash", "hydropump", "protect"))!!)
        assertTrue(safe(balloon)!!, "(Air Balloon, until it pops)" in safe(balloon)!!)
        assertNull(safe(balloon.copy(item = null)))
        assertNull(safe(mon("rotomwash", "hydropump", "protect", item = "ironball")))
    }

    @Test fun aSelfKoOpensTheTurnOnlyForASlowAttacker() {
        val torkoal = mon("torkoal", "eruption", "heatwave", "earthpower", "protect", item = "charcoal", nature = Nature.QUIET, sp = Stats(32, 0, 2, 32, 0, 0), ability = "drought")
        val chandelure = mon("chandelure", "memento", "shadowball", "protect", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0), ability = "flashfire")
        val metagross = mon("metagross", "explosion", "ironhead", "protect", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "clearbody")
        val memento = combos(listOf(chandelure, farigiraf, torkoal)).first { it.kind == ComboKind.SELF_KO }
        assertTrue(memento.line, memento.line.startsWith("Memento from Chandelure lowers a foe's Attack and Sp. Atk by 2 as Farigiraf sets Trick Room: Torkoal then comes in without taking a hit"))
        assertTrue(combos(listOf(chandelure, farigiraf, garchomp)).none { it.kind == ComboKind.SELF_KO })
        assertTrue(combos(listOf(chandelure, torkoal, garchomp)).none { it.kind == ComboKind.SELF_KO })
        // The blast hits the setter too: said when it lives, no combo when it doesn't.
        val blast = combos(listOf(metagross, farigiraf, torkoal)).firstOrNull { it.kind == ComboKind.SELF_KO }
        val share = calcMoveDamage(m(metagross).attacker, m(farigiraf).defender, data.movesById.getValue("explosion"), Field(true), data.typeChart).maxPercent
        if (share >= 100) assertNull(blast) else assertTrue(blast!!.line, " and costs Farigiraf up to " in blast.line)
        val frail = farigiraf.copy(sp = Stats.ZERO, item = null)
        assertTrue(combos(listOf(metagross.copy(item = "choiceband", moves = listOf("explosion", "ironhead", "protect", null)), frail, torkoal)).none { it.kind == ComboKind.SELF_KO && it.others.isNotEmpty() && "costs" !in it.line })
    }

    @Test fun nothingBreaksOnAShortTeamOrInSingles() {
        assertTrue(combosOf(brain, emptyList()).isEmpty())
        assertTrue(combos(listOf(terrakion)).isEmpty())
        combos(listOf(mon("terrakion"), mon("maushold"), mon("garchomp")))
        combos(listOf(maushold, mon("terrakion", ability = "justified")))
        assertTrue(combosOf(BrainFixtures.brain(doubles = false), listOf(m(maushold), m(terrakion), m(garchomp), m(milotic))).isEmpty())
    }

    /** A partner is offered for a combo only when players run its half on 5% of its sets, when the calc shows it turning enough foes, or when the user owns the one with the other half. */
    @Test fun anEngineOffersARareHalfWhenItWinsEnoughOrBesideTheUsersOwn() {
        val ms = brain.membersOf(listOf(maushold, terrakion, garchomp, milotic))
        val c = combosOf(brain, ms).first { it.kind == ComboKind.BEAT_UP }
        val share = brain.usageRowOf(maushold)?.moves?.firstOrNull { it.first.id == BEAT_UP }?.second ?: 0.0
        assertTrue("Beat Up is on $share of Maushold's sets", share < COMBO_MIN_SHARE)
        assertTrue("it turns ${c.wins} foes", c.wins >= COMBO_MIN_WINS)
        assertTrue(offered(brain, c, ms[0]))
        // Built with no attack behind it the same half turns too few foes to be worth the turn.
        val soft = brain.membersOf(listOf(maushold, terrakion.copy(moves = listOf("protect", "rocktomb", null, null), sp = Stats.ZERO), garchomp, milotic))
        combosOf(brain, soft).firstOrNull { it.kind == ComboKind.BEAT_UP }?.let { assertEquals(it.wins >= COMBO_MIN_WINS, offered(brain, it, soft[0])) }
        val owner = MetaBrainFixture.newBrain(owned = listOf(OwnedEntry("terrakion", listOf(OwnedBuild("t", slot = terrakion)))))
        assertTrue(offered(owner, c, ms[0]))
        assertTrue(comboReasons(owner, owner.membersOf(listOf(maushold, terrakion, garchomp, milotic)), 0).isNotEmpty())
    }

    // --- The pair model ---------------------------------------------------------------------------------------------------------------

    /** A usual set [a]'s [move] takes between [low] and [high] of: enough room to read a raise. */
    private fun wallFor(a: Member, move: String, low: Double, high: Double): Member = MetaBrainFixture.usualSets.values.map(::m).first { f ->
        f.ability !in setOf(INTIMIDATE, "multiscale", "unaware", "stamina", "sturdy") && f.slot.item?.endsWith("berry") != true && f.slot.item != "focussash" &&
            f.ability !in setOf("drizzle", "drought", "sandstream", "snowwarning", "grassysurge", "psychicsurge", "electricsurge", "mistysurge") && table.share(a, f, move) in low..high
    }

    @Test fun theModelPlaysBeatUp() {
        val mine = listOf(m(maushold), m(terrakion.copy(item = null)))
        val foes = listOf(wallFor(mine[1], "rockslide", 0.1, 0.3))
        val hit = table.share(mine[1], foes[0], "rockslide")
        val after = battle.script(mine, foes, listOf(listOf(act("beatup"), act("rockslide")) to listOf(null)))
        assertEquals(1.0 - 0.95 * hit * 3, after.foeHp[0], 0.02) // +4 is ×3; Rock Slide hits 95% of the time
        assertEquals(1.0 - table.beatUp(mine[0], mine[1], data.movesById.getValue("beatup")), after.myHp[1], 1e-9)
        assertTrue(after.myHp[1] in 0.6..0.99)
        // It chooses it when it pays: against the most used Pokémon in pairs, the pair with the move does better than the same one without.
        val pairs = brain.threats.take(12).let { t -> t.indices.flatMap { i -> (i + 1 until t.size).map { j -> listOf(t[i], t[j]) } } }
        val plain = listOf(m(maushold.copy(moves = listOf("followme", "taunt", "protect", null))), mine[1])
        val with = pairs.map { battle.play(mine, it, explain = true) }
        val without = pairs.map { battle.play(plain, it) }
        val used = with.indices.filter { k -> with[k].turns.any { "Beat Up" in it } }
        println("COMBO model: Beat Up played in ${used.size} of ${pairs.size}, there ${used.map { with[it].value }.average()} against ${used.map { without[it].value }.average()}; all ${with.map { it.value }.average()} against ${without.map { it.value }.average()}; better ${used.count { with[it].value > without[it].value + 1e-9 }}, worse ${used.count { with[it].value < without[it].value - 1e-9 }}")
        assertTrue("it is played", used.isNotEmpty())
        assertTrue("and pays", with.map { it.value }.average() > without.map { it.value }.average())
        val wall = pairs[used.first()]
        // Beside anyone else it is never picked.
        assertTrue(battle.play(listOf(m(maushold), m(garchomp)), wall, explain = true).turns.none { "Beat Up" in it })
    }

    @Test fun theModelSetsOffWeaknessPolicyOnce() {
        val mine = listOf(m(farigiraf), m(rhyperior))
        val foe = listOf(wallFor(mine[1], "highhorsepower", 0.1, 0.35))
        val hit = table.share(mine[1], foe[0], "highhorsepower")
        val end = battle.script(mine, foe, listOf(listOf(act("bulldoze"), null) to listOf(null), listOf(null, act("highhorsepower", 0)) to listOf(null)))
        val chip = table.share(mine[0], foe[0], "bulldoze", spread = true)
        assertEquals(1.0 - chip - 0.95 * hit * 2, end.foeHp[0], 0.02) // +2 is ×2
        assertTrue(end.myHp[1] < 1.0)
        // A foe's own super-effective hit sets it off too; a second one does nothing more.
        val twice = battle.script(mine, foe, listOf(listOf(act("bulldoze"), null) to listOf(null), listOf(act("bulldoze"), null) to listOf(null), listOf(null, act("highhorsepower", 0)) to listOf(null)))
        assertTrue(twice.foeHp[0] >= maxOf(0.0, 1.0 - 2 * chip - 0.95 * hit * 2) - 0.02)
    }

    @Test fun aSelfKoCostsItsUserAndRespectsGhostAndProtect() {
        val metagross = m(mon("metagross", "explosion", "ironhead", "protect", nature = Nature.ADAMANT, sp = Stats(32, 32, 0, 0, 2, 0), ability = "clearbody"))
        val gengar = m(mon("gengar", "shadowball", "protect", ability = "cursedbody"))
        val end = battle.script(listOf(metagross, m(milotic)), listOf(gengar, m(garchomp)), listOf(listOf(act("explosion"), null) to none))
        assertEquals(0.0, end.myHp[0], 1e-9)
        assertEquals("Ghost takes nothing", 1.0, end.foeHp[0], 1e-9)
        assertTrue(end.foeHp[1] < 0.6 && end.myHp[1] < 1.0)
        val mementoUser = m(mon("chandelure", "memento", "shadowball", "protect", ability = "flashfire"))
        val foe = m(garchomp)
        val claw = table.share(foe, m(milotic), "dragonclaw")
        val dropped = battle.script(listOf(mementoUser, m(milotic)), listOf(foe), listOf(listOf(act("memento", 0), null) to listOf(null), none to listOf(act("dragonclaw", 1))))
        assertEquals(0.0, dropped.myHp[0], 1e-9)
        assertEquals(1.0 - claw / 2, dropped.myHp[1], 0.02)
        val guarded = battle.script(listOf(mementoUser, m(milotic)), listOf(foe), listOf(listOf(act("memento", 0), null) to listOf(act("protect"))))
        assertEquals("a Protect stops it, and its user stands", 1.0, guarded.myHp[0], 1e-9)
    }

    @Test fun knockOffAndUnnerveBeatAResistBerry() {
        val holder = m(mon("heatran", "heatwave", "earthpower", "protect", item = "shucaberry", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 2, 0), ability = "flashfire"))
        val ground = m(mon("drampa", "stompingtantrum", "hypervoice", "protect", ability = "berserk"))
        val plain = table.share(ground, holder, "stompingtantrum")
        val knock = m(mon("scizor", "knockoff", "bulletpunch", "protect", ability = "technician"))
        val chip = table.share(knock, holder, "knockoff")
        // Without Knock Off the Berry halves it; after it, the hit does twice as much.
        val alone = battle.script(listOf(m(milotic), ground), listOf(holder), listOf(listOf(null, act("stompingtantrum", 0)) to listOf(null)))
        val after = battle.script(listOf(knock, ground), listOf(holder), listOf(listOf(act("knockoff", 0), null) to listOf(null), listOf(null, act("stompingtantrum", 0)) to listOf(null)))
        assertTrue("room to read both hits", chip + 2 * plain < 1.0)
        assertEquals(1.0 - plain, alone.foeHp[0], 1e-6)
        assertEquals(1.0 - chip - 2 * plain, after.foeHp[0], 0.02)
        val nerve = m(mon("tyranitar", "rockslide", "protect", ability = "unnerve"))
        val beside = battle.script(listOf(nerve, ground), listOf(holder), listOf(listOf(null, act("stompingtantrum", 0)) to listOf(null)))
        assertEquals(1.0 - 2 * plain, beside.foeHp[0], 0.02)
    }

    @Test fun steelySpiritHelpsThePartnersSteelAttacks() {
        val spirit = m(mon("perrserker", "ironhead", "protect", ability = "steelyspirit"))
        val kingambit = m(mon("kingambit", "ironhead", "kowtowcleave", "protect", ability = "defiant"))
        val foe = listOf(m(milotic))
        fun left(partner: Member, move: String) = battle.script(listOf(partner, kingambit), foe, listOf(listOf(null, act(move, 0)) to listOf(null))).foeHp[0]
        assertEquals((1.0 - left(m(incineroar), "ironhead")) * 1.5, 1.0 - left(spirit, "ironhead"), 1e-6)
        assertEquals(left(m(incineroar), "kowtowcleave"), left(spirit, "kowtowcleave"), 1e-9)
    }
}
