package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.battle.topTournamentTeams
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Team coach (wave 2) on the owner's Reg M-D team (Mega Meganium, Clawitzer, Grimmsnarl, Farigiraf, Heatran, Primarina) and the 27-0
 * ladder team as the foe: every surface's words, printed for the report, and the facts a player would check first.
 */
class TeamCoachTest {
    private val brain = MetaBrainFixture.brain
    private val owner = ImproveOwnerTeamTest.ownerTeam
    private val foe = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
        .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }

    @Test fun gamePlanForTheOwnersTeam() {
        val p = gamePlan(brain, owner)!!
        println("GAME PLAN | style: ${p.style}\n  win: ${p.winCondition}")
        p.winDetail.forEach { println("    ▾ $it") }
        p.leads.forEach { println("  lead: ${it.names} — ${it.why}") }
        p.back?.let { println("  back: ${it.names} — ${it.why}") }
        assertEquals("Trick Room", p.style)
        // Honest counts (coordinator 2026-12-27): a union count says "by at least one of", each member's own count is behind the ▾.
        assertTrue(p.winCondition, p.winCondition.startsWith("Under Trick Room from Farigiraf, ") && "by at least one of" in p.winCondition)
        assertFalse(p.winCondition, Regex("beat \\d+ of the top").containsMatchIn(p.winCondition))
        assertTrue(p.winDetail.toString(), p.winDetail.any { it.startsWith("Under Trick Room: Mega Meganium beats ") })
        // The details describe the recommended lead: Grimmsnarl's Fake Out only when Grimmsnarl leads beside Farigiraf.
        val grimmLeads = p.leads.first().slots.containsAll(listOf(2, 3))
        assertEquals(p.winDetail.toString(), grimmLeads, p.winDetail.any { "Grimmsnarl's Fake Out" in it })
        if (!grimmLeads) assertTrue(p.winDetail.toString(), "Armor Tail blocks Fake Out and priority on the Trick Room turn" in p.winDetail)
        p.back?.let { assertTrue(it.why, "by at least one of them" in it.why) }
        assertTrue("a lead sets Trick Room", p.leads.any { 3 in it.slots })
        // Farigiraf's Armor Tail already blocks their Fake Out, so a Trick Room lead may pair it with an attacker instead of Grimmsnarl;
        // every lead still sets Trick Room, and two leads never read the same.
        assertTrue("every lead sets Trick Room: ${p.leads.map { it.names }}", p.leads.all { 3 in it.slots })
        assertEquals("two leads read differently", p.leads.size, p.leads.map { it.why.substringBefore(" · ") }.distinct().size)
        assertNotNull(p.back)
    }

    /** The Win line names a setter the first lead brings, or says it comes in from the back (0.48.0 named one that sat in the back). */
    private fun checkWinSetter(label: String, team: List<app.pokihelp.core.data.TeamSlot>) {
        val p = gamePlan(brain, team)!!
        println("== win setter $label: ${p.winCondition} | lead ${p.leads.first().names} | back ${p.back?.names}")
        fun names(slots: List<Int>, move: String) = slots.filter { move in team[it].moves }.map { brain.member(team[it])!!.name }
        val lead = p.leads.first().slots
        val back = p.back?.slots.orEmpty()
        val win = p.winCondition
        // A team built for a partner plan wins with that plan, whoever sets what.
        if (p.partner != null) return assertTrue("$label: $win", win.startsWith("${p.partner!!.name}: "))
        when {
            "Trick Room from " in win -> assertTrue("$label: $win", names(lead, "trickroom").any { "Trick Room from $it," in win })
            "Tailwind from " in win -> assertTrue("$label: $win", names(lead, "tailwind").any { "Tailwind from $it for" in win })
            "to set Tailwind" in win -> {
                assertTrue("$label: a setter leads, but: $win", names(lead, "tailwind").isEmpty())
                assertTrue("$label: $win", names(back, "tailwind").any { win.startsWith("$it comes in from the back") })
            }
            else -> assertTrue("$label: a setter is brought, but: $win", names(lead + back, "tailwind").isEmpty())
        }
    }

    @Test fun theWinLinesSetterIsInTheLeadOrSaysWhenItComesIn() {
        // The reported team: two Tailwind setters, the first of them in the back.
        fun set(id: String, item: String, ability: String, nature: Nature, sp: Stats, vararg m: String) = app.pokihelp.core.data.TeamSlot(id, ability, item, nature, sp, m.toList())
        val fast = Stats(2, 32, 0, 0, 0, 32)
        val special = Stats(2, 0, 0, 32, 0, 32)
        val two = listOf(
            set("salamence", "habanberry", "intimidate", Nature.TIMID, special, "protect", "dracometeor", "hypervoice", "tailwind"),
            set("tinkaton", "airballoon", "moldbreaker", Nature.JOLLY, fast, "gigatonhammer", "playrough", "fakeout", "rockslide"),
            set("gliscor", "expertbelt", "hypercutter", Nature.JOLLY, fast, "highhorsepower", "dualwingbeat", "tailwind", "powerwhip"),
            set("sneasler", "payapaberry", "unburden", Nature.ADAMANT, fast, "closecombat", "direclaw", "protect", "fakeout"),
            set("maushold", "chopleberry", "friendguard", Nature.JOLLY, fast, "followme", "protect", "populationbomb", "encore"),
            set("dragapult", "lifeorb", "clearbody", Nature.MODEST, special, "dracometeor", "protect", "shadowball", "willowisp"),
        )
        val one = two.map { s -> if (s.speciesId == "gliscor") s.copy(moves = listOf("highhorsepower", "dualwingbeat", "protect", "powerwhip")) else s }
        val other = two.map { s -> if (s.speciesId == "salamence") s.copy(moves = listOf("protect", "dracometeor", "hypervoice", "flamethrower")) else s }
        checkWinSetter("two setters", two)
        checkWinSetter("two setters, turned round", two.reversed())
        checkWinSetter("Salamence alone", one)
        checkWinSetter("Gliscor alone", other)
        coachTeams().take(12).forEach { checkWinSetter(it.name, it.slots) }
        checkWinSetter("owner", owner)
    }

    @Test fun bringFourAgainstThe27And0Team() {
        val plan = brain.bringFour(owner, foe) {}
        plan.reasons.forEach { println("BRING 4 | ${it.text}") }
        assertTrue("Farigiraf comes on a Trick Room plan", 3 in plan.bring)
        assertTrue("the plan is read under Trick Room", plan.trickRoom)
        val stay = plan.reasons.filter { it.text.startsWith("Leave ") }
        assertEquals(2, stay.size)
    }

    @Test fun setCheckOnTheOwnersTeam() {
        val flags = teamSetCheck(brain, owner)
        flags.forEach { f -> println("SET CHECK | ${owner[f.slot].speciesId}: ${f.text}\n    fix: ${f.fixText}\n    gain: ${f.gain}\n    ${f.cost.joinToString(" / ")}") }
        val claw = flags.firstOrNull { it.slot == 1 && it.kind == SetFlagKind.ITEM_CLASH }
        assertNotNull("Choice Specs with Protect is flagged", claw)
        assertTrue(claw!!.text, "Protect" in claw.text && "Choice Specs" in claw.text)
        assertFalse("Grimmsnarl's Fake Out is its job, never rare", flags.any { it.slot == 2 && it.kind == SetFlagKind.RARE_MOVE })
        assertTrue("every fix says what it costs", flags.filter { it.fix != null }.all { f -> f.cost.isNotEmpty() && f.cost.all { it.startsWith("Loses:") } })
    }

    /** A locked detail still gets its warning, but no one-tap fix that would change it. */
    @Test fun setCheckLeavesLockedDetailsAlone() {
        for (f in teamSetCheck(brain, owner).filter { it.fix != null }) {
            val s = owner[f.slot]
            val held = s.copy(locks = SlotLocks(item = true, ability = true, nature = true, points = true), keep = s.moves.indices.toSet())
            val same = teamSetCheck(brain, owner.toMutableList().also { it[f.slot] = held }).filter { it.slot == f.slot }
            assertTrue("${f.text} is still named", same.any { it.kind == f.kind })
            assertTrue("no fix for a locked set: ${same.map { it.fixText }}", same.all { it.fix == null && it.fixText == null })
        }
    }

    @Test fun makeSpreadOnTheOwnersTeam() {
        for (i in owner.indices) {
            val goals = spreadGoals(brain, owner, i)
            println("SPREAD GOALS | ${owner[i].speciesId}: " + goals.joinToString(" | ") { "${it.label} (${it.now})" })
            val pick = SpreadKinds.map { k -> goals.firstOrNull { k.isInstance(it.goal) && it.state == app.pokihelp.core.domain.brain.GoalState.REACH } }.filterNotNull().map { it.goal }
            if (pick.isEmpty()) continue
            val made = makeSpread(brain, owner, i, pick)!!
            println("  MADE ${made.sp} | ${made.rest}")
            made.results.forEach { println("    ${if (it.met) "✓" else "✗"} ${it.text}") }
        }
    }

    @Test fun provenCoresPerStyle() {
        val teams = coachTeams()
        println("CORES from ${teams.size} tournament teams")
        for (style in TeamStyle.entries) {
            val cores = provenCores(data, teams, style)
            println("  ${style.label}: " + cores.joinToString(" | ") { c -> "${c.ids.joinToString(" + ")} ${c.count}/${c.of}${if (c.megas.isNotEmpty()) " mega ${c.megas}" else ""}" })
        }
    }

    @Test fun duelsAreFoughtInTheWeatherTheirAbilitiesSet() {
        fun m(id: String, vararg moves: String, item: String? = null, ability: String? = null) =
            memberFacts(data, BrainFixtures.mon(id, *moves, item = item, ability = ability))!!
        val zardY = m("charizard", "heatwave", "solarbeam", item = "charizarditey")
        val claw = m("clawitzer", "waterpulse", "darkpulse", ability = "megalauncher")
        val tar = m("tyranitar", "rockslide", ability = "sandstream")
        assertEquals(Weather.SUN, duelWeather(claw, zardY))
        assertEquals(Weather.SUN, duelWeather(zardY, claw))
        // Both set one: the slower setter's ability goes last and stays.
        assertEquals(Weather.SAND, duelWeather(tar, zardY))
        assertEquals(Weather.NONE, duelWeather(m("altaria", "dracometeor", ability = "cloudnine"), zardY))
        // Water Pulse is halved in Mega Charizard Y's sun: the hit is weaker than with no weather.
        val inSun = bestDuelHit(data, claw, zardY, doubles = true)!!
        assertNotNull(inSun)
        val water = data.movesById.getValue("waterpulse")
        val sunHit = calcMoveDamage(claw.attacker, zardY.defender, water, Field(doubles = true, weather = Weather.SUN), data.typeChart).maxPercent
        val dryHit = calcMoveDamage(claw.attacker, zardY.defender, water, Field(doubles = true), data.typeChart).maxPercent
        assertTrue("sun $sunHit vs none $dryHit", sunHit < dryHit * 0.6)
    }

    @Test fun weatherSpeedAbilitiesAndUnburdenCountInDuels() {
        fun m(id: String, vararg moves: String, item: String? = null, ability: String? = null) =
            memberFacts(data, BrainFixtures.mon(id, *moves, item = item, ability = ability))!!
        val zardY = m("charizard", "heatwave", "solarbeam", item = "charizarditey")
        val venu = m("venusaur", "gigadrain", "sludgebomb", ability = "chlorophyll")
        // Chlorophyll doubles in the sun Mega Charizard Y sets; with no sun it does not.
        assertEquals(venu.speed * 2, duel(data, venu, zardY, doubles = true).mySpeed)
        val tar = m("tyranitar", "rockslide", ability = "sandstream")
        assertEquals(venu.speed, duel(data, venu, tar, doubles = true).mySpeed)
        // Beside its own sun setter (teamWeather), as on a team with Mega Charizard Y.
        assertEquals(venu.speed * 2, duel(data, venu, tar, doubles = true, teamWeather = Weather.SUN).mySpeed)
        assertTrue(teamSetsSpeedWeather(venu, listOf(venu, zardY)))
        assertFalse(teamSetsSpeedWeather(venu, listOf(venu, tar)))
        // Unburden: a White Herb goes at once on Intimidate, else on its own Close Combat (from turn 2).
        val sneasler = m("sneasler", "closecombat", "direclaw", item = "whiteherb", ability = "unburden")
        val roar = m("incineroar", "flareblitz", "fakeout", ability = "intimidate")
        assertEquals(Unburden.AT_ONCE, unburdenOf(sneasler, roar, null, null))
        val cc = DuelHit("closecombat", 2, 50.0, 0)
        assertEquals(Unburden.FROM_TURN_2, unburdenOf(sneasler, zardY, cc, null))
        assertEquals(Unburden.NONE, unburdenOf(m("sneasler", "closecombat", item = "focussash", ability = "unburden"), zardY, cc, null))
        assertEquals(sneasler.speed * 2, duel(data, sneasler, roar, doubles = true).mySpeed)
    }

    @Test fun aSureSpreadMoveWinsAtEqualHits() {
        fun m(id: String, vararg moves: String, item: String? = null, ability: String? = null) =
            memberFacts(data, BrainFixtures.mon(id, *moves, item = item, ability = ability))!!
        // Heat Wave (90%, hits both foes) over Flash Cannon (100%, one foe) when both need the same hits; a 70% spread move never is.
        val tran = m("heatran", "heatwave", "flashcannon", ability = "flashfire")
        val gambit = m("kingambit", "kowtowcleave", "ironhead", ability = "defiant")
        val hw = bestDuelHit(data, tran, gambit, doubles = true)!!
        println("HEATRAN vs Kingambit: ${hw.moveId} uses ${hw.uses}")
        val both = listOf("heatwave", "flashcannon").mapNotNull { id ->
            bestDuelHit(data, memberFacts(data, BrainFixtures.mon("heatran", id, ability = "flashfire"))!!, gambit, doubles = true)?.uses
        }
        if (both.size == 2 && both[0] == both[1]) assertEquals("heatwave", hw.moveId)
        assertTrue(hw.spread == (hw.moveId == "heatwave"))
    }

    @Test fun stylesSplitTheTournamentTeams() {
        val teams = coachTeams()
        val split = TeamStyle.entries.associateWith { s -> teams.count { s in stylesOf(data, it.slots) } }
        println("STYLES of ${teams.size}: " + split.entries.joinToString { "${it.key.label} ${it.value}" })
        val speed = listOf(TeamStyle.TRICK_ROOM, TeamStyle.TAILWIND, TeamStyle.HYPER_OFFENSE, TeamStyle.BALANCE, TeamStyle.BOTH)
        // Every team has exactly one speed style.
        for (t in teams) assertEquals(t.name, 1, stylesOf(data, t.slots).count { it in speed })
        assertTrue(split.toString(), split.getValue(TeamStyle.TAILWIND) > 0 && split.getValue(TeamStyle.HYPER_OFFENSE) < teams.size / 2)
        val tw = MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
        assertTrue(TeamStyle.TAILWIND in stylesOf(data, tw))
    }

    @Test fun improveRetriesAPropUpSwapWithItsNextItem() {
        val team = MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
            .map { if (it.speciesId == "salamence") it.copy(item = "salamencite") else it }
        val r = improveTeam(brain, team, emptySet(), null, budgetMs = 60_000) {}
        r.changes.forEach { println("TAILWIND IMPROVE | ${it.who}: ${it.from} -> ${it.to} (${"%+.1f".format(it.gain)}) ${it.source ?: ""}") }
        val end = applyChanges(team, r.changes)
        val items = end.mapNotNull { it.item }
        assertEquals("Item Clause holds: $items", items.size, items.toSet().size)
        assertTrue("no swap to a Pokémon nobody plays without a strong case", r.changes.none { it.source == null && it.gain < MEGA_TRADE_MIN && it.kind == ChangeKind.SWAP })
        // The swap the Pawmot filler propped up (Basculegion-M to Gholdengo) came back with its next most used legal item. How far the
        // timed search gets decides which changes are kept (a swap, a set change or none), but any kept change raises the score.
        if (r.changes.isNotEmpty()) assertTrue("kept changes raise the score: ${r.changes.map { it.to }}", r.after > r.before)
        else assertEquals(r.before, r.after, 1e-9)
    }

    @Test fun metaShiftNoteNamesTheRiser() {
        val now = shiftSnapshot(brain, owner, "2026-12-27")
        // Sneasler was #9 a day ago and the team scored 3 more: the note names it and its duels.
        val sneasler = brain.threats.first { it.id == "sneasler" }
        val prev = now.copy(day = "2026-12-26", total = now.total + 3.0, ranks = now.ranks + ("sneasler" to 9))
        val note = metaShiftNote(brain, owner, prev, now)
        println("META SHIFT | ${note?.let { shiftHead(it) { d -> d } + ": " + it.cause }}")
        assertNotNull(note)
        assertEquals("sneasler", note!!.threatId)
        val ms = brain.membersOf(owner)
        val k = brain.threats.indexOf(sneasler)
        val beat = ms.count { it.cellsOn(ms, true, true)[k] <= 0.0 }
        assertTrue(note.cause, "beats $beat of your 6" in note.cause)
        assertNull("an edited team starts over", metaShiftNote(brain, owner, prev.copy(key = "other"), now))
        assertNull("a small move is noise", metaShiftNote(brain, owner, prev.copy(total = now.total + 0.5), now))
    }

    companion object {
        val SpreadKinds = listOf(SpreadGoal.Survive::class, SpreadGoal.Outspeed::class, SpreadGoal.Ko::class)

        /** Every usable team of the bundled tournament file, as the New team cores read them. */
        fun isMegaSlot(s: app.pokihelp.core.data.TeamSlot) = app.pokihelp.feature.teams.battleSpecies(data, s)?.isMega == true

        fun coachTeams(): List<MetaTeam> = topTournamentTeams(MetaBrainFixture.tournaments, data, n = Int.MAX_VALUE).map { it.team }
    }
}
