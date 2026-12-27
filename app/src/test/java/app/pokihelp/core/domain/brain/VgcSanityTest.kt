package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * VGC sanity (owner 2026-12-26 "u dont know why u doing"): Improve team on four archetypes (the owner's Trick Room team, a Sun hyper
 * offense team, a Tailwind team, a balance team) never suggests what a player would laugh at. No suggestion removes the only setter of
 * the team's speed mode or the Mega without a same-job replacement, puts a fast Pokémon into Trick Room, gives a reason line without a
 * named foe and a calc fact, or names a foe move outside that foe's live top moves.
 *
 * Coordinator 2026-12-27 round: every change says what it loses (offence and defence: a top threat that now OHKOs the new member), "you
 * move first" only from the real order under the team's mode and never within a speed margin, each swap shows where it is played
 * (usage rank or top teams) or carries a strong case, disruption lines claim only each move's own effect, and Fit whole team keeps key
 * moves and support moves, adds no attack on an uninvested stat, and gives every field a duel or benchmark reason plus a cost.
 *
 * Round 4 (coordinator 2026-12-27): duels count accuracy (expected damage; a surer move wins a tie in hits) and say "(80% to hit)";
 * Fit adds no second attack of a type for the set's only one of another type, drops no Mega Launcher pulse for an unboosted move,
 * swaps no move for a less accurate one of its type (any, on a Choice set), and adds no lock move to a set without a Choice item.
 */
class VgcSanityTest {
    private val brain = MetaBrainFixture.brain
    private val calcWords = listOf("HKO", "Outspeeds", "Survives", "Moves before", "Minimum Speed")
    private val moveNames by lazy { data.movesById.values.map { it.name }.filter { it.length > 3 }.sortedByDescending { it.length } }

    private fun mega(s: TeamSlot) = battleSpecies(data, s)?.isMega == true

    private fun check(label: String, team: List<TeamSlot>, owned: List<String> = emptyList()): Improvement {
        val b = if (owned.isEmpty()) brain else MetaBrainFixture.newBrain(owned.map { OwnedEntry(it) })
        val r = improveTeam(b, team, emptySet(), null, budgetMs = 6000) {}
        println("== $label: ${"%.1f".format(r.before)} -> ${"%.1f".format(r.after)} | ${r.plan}")
        println("   jobs: ${jobsLine(data, team)}")
        r.verdict?.let { println("   verdict: $it") }
        val end = applyChanges(team, r.changes)
        val suggestions = r.changes.map { it to team } + r.options.map { it to end }
        for ((c, base) in suggestions) {
            println("   ${if (base === team) "change" else "option"} ${c.who}: ${c.from} -> ${c.to} (${"%+.1f".format(c.gain)}) ${c.source ?: ""}")
            c.reason.lines().forEach { println("      $it") }
            val next = base.toMutableList().also { it[c.slot] = c.apply(base[c.slot]) }
            val ms = b.membersOf(base)
            val out = b.member(base[c.slot])!!
            val inc = b.member(next[c.slot])!!
            val trickRoomTeam = ms.any { Role.TRICK_ROOM in it.roles } && ms.none { Role.TAILWIND in it.roles }
            val tailwindTeam = ms.any { Role.TAILWIND in it.roles } && ms.none { Role.TRICK_ROOM in it.roles }
            if (mega(base[c.slot])) assertTrue("$label: the Mega stays a Mega: ${c.to}", mega(next[c.slot]))
            for (role in listOf(Role.TRICK_ROOM, Role.TAILWIND)) {
                val mode = if (role == Role.TRICK_ROOM) trickRoomTeam else tailwindTeam
                if (mode && role in out.roles && ms.count { role in it.roles } == 1) assertTrue("$label: ${out.name} is the only ${role.label} setter", role in inc.roles)
            }
            if (trickRoomTeam && out.id != inc.id) assertTrue("$label: ${inc.name} is fast on a Trick Room team", inc.planSpeed <= SLOW_BASE_SPEED || Role.TRICK_ROOM in inc.roles)
            if (tailwindTeam && out.id != inc.id) assertFalse("$label: ${inc.name} brings Trick Room to a Tailwind team", Role.TRICK_ROOM in inc.roles)
            val lines = c.reason.lines()
            val costs = lines.filter { it.startsWith("Loses:") }
            assertTrue("$label: the cost lines close the reason: ${c.reason}", costs.isNotEmpty() && costs.size <= 2 && lines.takeLast(costs.size) == costs)
            val swap = out.id != inc.id
            if (swap) {
                assertTrue("$label: ${inc.name} shows where it is played, or has a strong case: ${c.source}",
                    c.source?.let { "rank #" in it || "top teams" in it } == true || c.gain >= MEGA_TRADE_MIN)
                // Defence counts: a top threat that now OHKOs the incoming member, and did not OHKO the one it replaces, is a cost.
                val newOhko = b.threats.filter { th -> bestDuelHit(data, th, inc, b.doubles)?.uses == 1 && (bestDuelHit(data, th, out, b.doubles)?.uses ?: 9) > 1 }
                if (newOhko.isNotEmpty()) assertTrue("$label: ${newOhko.map { it.name }} now OHKO ${inc.name}: ${c.reason}", costs.none { it == NO_COST })
            }
            val trNext = b.membersOf(next).any { Role.TRICK_ROOM in it.roles }
            for (line in lines.filter { "you move first" in it }) {
                val foe = b.threats.first { line.startsWith("Beats their ${it.name}:") }
                val d = duel(data, inc, foe, b.doubles)
                assertEquals("$label: real order under the team's mode: $line", Order.FIRST, if (trNext) d.trOrder else d.order)
                if (": priority" !in line) {
                    val m = Regex("""Speed (\d+) vs (\d+)""").find(line)
                    assertTrue("$label: the Speeds are shown: $line", m != null)
                    assertFalse("$label: speeds this close are no sure order: $line", closeSpeeds(m!!.groupValues[1].toInt(), m.groupValues[2].toInt()))
                }
            }
            // A named move that can miss says its chance to hit.
            for (line in lines) for (id in next[c.slot].moves.filterNotNull()) {
                val mv = data.movesById[id] ?: continue
                if (hitChance(mv, next[c.slot].ability) < 1.0 && Regex("""with ${Regex.escape(mv.name)}\b""").containsMatchIn(line))
                    assertTrue("$label: ${mv.name} can miss: $line", "${mv.name} (" in line && "% to hit)" in line)
            }
            for (line in lines - costs.toSet() - lines.filter { it.startsWith("Trades Mega") || it.startsWith("Keeps ") }.toSet()) {
                val foes = b.threats.filter { it.name in line }
                assertTrue("$label: names a foe: $line", foes.isNotEmpty())
                assertTrue("$label: a calc fact: $line", calcWords.any { it in line })
                // Every move named is the team's own or a live top move of the foe named.
                val ours = next.flatMap { it.moves.filterNotNull() }.mapNotNull { data.movesById[it]?.name }.toSet()
                var rest = line
                for (name in moveNames) {
                    if (!Regex("""\b${Regex.escape(name)}\b""").containsMatchIn(rest)) continue
                    rest = rest.replace(name, "")
                    if (name in ours) continue
                    assertTrue("$label: $name is a live move of ${foes.map { it.name }}: $line", foes.any { th -> th.damaging.any { it.name == name && liveMove(b, th, it.id) } })
                }
            }
        }
        if (r.changes.isNotEmpty()) assertTrue(heldBackLine(r.heldBack, false)?.startsWith("With these changes") ?: true)
        assertTrue("$label: never empty", r.changes.isNotEmpty() || r.options.isNotEmpty() || r.verdict != null)
        checkDisruption(label, b, team)
        checkDisruption(label, b, end)
        return r
    }

    /** Each disruption tool claims only its own move's effect: Haze or Clear Smog never stops Tailwind or Trick Room, Fake Out never a boost. */
    private fun checkDisruption(label: String, b: DefaultTeamBrain, team: List<TeamSlot>) {
        val line = b.score(team).parts.first { it.part == Part.DISRUPTION }.reasons.firstOrNull()?.text ?: return
        val boosts = listOf("Calm Mind", "Dance", "Nasty Plot", "Swords", "Bulk Up", "Iron Defense", "Shell Smash", "Belly Drum")
        for (tool in line.substringAfter(": ").substringBefore(";").split(", ")) {
            val move = tool.substringAfter("'s ", "").substringBefore(" vs ")
            val what = tool.substringAfter(" vs ", "")
            if (move in listOf("Haze", "Clear Smog", "Roar", "Whirlwind")) assertFalse("$label: $line", "Tailwind" in what || "Trick Room" in what)
            if (move in listOf("Fake Out", "Quash", "Imprison")) assertFalse("$label: $line", boosts.any { it in what })
        }
    }

    /**
     * Fit whole team on [team]: key moves (Protect, Fake Out, Trick Room, Tailwind, screens, Follow Me, Wide Guard, Parting Shot) stay
     * unless a same-job move takes their place; a support member keeps its status moves; no new attack scales with a stat the set does not
     * raise; every field has a reason that is no type line, and a cost.
     */
    private fun checkFit(label: String, team: List<TeamSlot>) {
        val b = brain
        val fit = wholeFit(b, team, budgetMs = 3000)!!
        val p = fitPreview(b, team, fit.slots)
        println("== Fit $label: ${"%.1f".format(p.before)} -> ${"%.1f".format(p.after)} | ${p.fixes.joinToString(" | ")}")
        println("   sets: " + team.joinToString(" / ") { "${it.speciesId} @${it.item} ${it.moves.filterNotNull()}" })
        for (m in p.members) for (c in m.changes) println("   ${m.name} ${c.label}: ${c.old} -> ${c.new}\n      ${c.why}\n      ${c.cost}")
        for (i in team.indices) {
            val was = team[i]
            val now = fit.slots[i]
            if (was.speciesId == null) continue
            val support = Job.ATTACKER !in jobsOf(b.member(was)!!)
            for (old in was.moves.filterNotNull().filter { it !in now.moves }) {
                keyMoveGroup(old)?.let { g -> assertTrue("$label: ${now.speciesId} keeps $old or a same-job move: ${now.moves}", now.moves.any { it in g }) }
                if (support && data.movesById[old]?.category == "Status")
                    assertTrue("$label: support ${now.speciesId} trades $old for a status move", now.moves.filterNotNull().filter { it !in was.moves }.all { data.movesById[it]?.category == "Status" })
            }
            for (added in now.moves.filterNotNull().filter { it !in was.moves }) {
                val move = data.movesById.getValue(added)
                assertFalse("$label: ${now.speciesId}'s ${move.name} scales with a stat it does not raise (${now.nature} ${now.sp})", unraised(move, now))
                if (added in LOCK_MOVES) {
                    val sameType = now.moves.filterNotNull().filter { it != added }.mapNotNull { data.movesById[it] }.any { it.type == move.type && it.category != "Status" && it.power > 0 }
                    assertFalse("$label: ${now.speciesId} gets lock move ${move.name} (Choice ${now.item}, same-type attack $sameType)",
                        now.item !in app.pokihelp.core.domain.damage.CHOICE_ITEMS || sameType)
                }
            }
            fun attack(id: String?) = id?.let { data.movesById[it] }?.takeIf { it.category != "Status" && it.power > 0 && it.id != FAKE_OUT }
            val dropped = was.moves.filterNotNull().filter { it !in now.moves }.mapNotNull(::attack)
            val added = now.moves.filterNotNull().filter { it !in was.moves }.mapNotNull(::attack)
            for ((old, new) in dropped.zip(added)) {
                val rest = now.moves.filterNotNull().filter { it != new.id }.mapNotNull(::attack)
                assertFalse("$label: ${now.speciesId} adds a second ${new.type} attack (${new.name}) for its only ${old.type} one (${old.name})",
                    new.type != old.type && rest.any { it.type == new.type } && rest.none { it.type == old.type })
                if (now.ability == "megalauncher") assertFalse("$label: ${now.speciesId} drops pulse ${old.name} for ${new.name}", old.has("pulse") && !new.has("pulse"))
                if (new.type == old.type || now.item in app.pokihelp.core.domain.damage.CHOICE_ITEMS)
                    assertFalse("$label: ${now.speciesId} swaps ${old.name} for less accurate ${new.name}", hitChance(new, now.ability) < hitChance(old, now.ability))
            }
        }
        val banned = listOf("super-effectively", "Same-type", "More power", "Fixes:", "Team score +", "a way to stop")
        for (m in p.members) for (c in m.changes) {
            val why = c.why.orEmpty()
            assertTrue("$label: ${m.name} ${c.label} has a reason", why.isNotBlank())
            assertTrue("$label: ${m.name} ${c.label}: no type or score line: $why", banned.none { it in why })
            assertTrue("$label: ${m.name} ${c.label} says what it loses: ${c.cost}", c.cost?.startsWith("Loses:") == true)
            if (c.field == FitField.MOVE) assertTrue("$label: ${m.name} ${c.label}: a duel fact or the move's job: $why",
                calcWords.any { it in why } || why.startsWith("Adds ") || why == FIT_GOES_WITH)
        }
    }

    @Test fun fitKeepsKeyMovesAndSaysWhatItLoses() {
        checkFit("owner Trick Room", ImproveOwnerTeamTest.ownerTeam)
        checkFit("Tailwind", MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
            .map { if (it.speciesId == "salamence") it.copy(item = "salamencite") else it })
    }

    /**
     * Accuracy in duels: hit chances (Hydro Pump 80%, No Guard sure, Pelipper's own rain makes Hurricane sure), and a set's best hit is
     * the fewest expected uses, then the surer move at the same priority.
     */
    @Test fun duelsCountAccuracy() {
        val hydro = data.movesById.getValue("hydropump")
        assertEquals(0.8, hitChance(hydro, null), 1e-9)
        assertEquals(1.0, hitChance(hydro, "noguard"), 1e-9)
        assertEquals(1.0, hitChance(data.movesById.getValue("hurricane"), "drizzle"), 1e-9)
        val claw = ImproveOwnerTeamTest.ownerTeam[1].copy(moves = listOf("waterpulse", "hydropump", "darkpulse", "aurasphere"))
        for (th in brain.threats) {
            val one = claw.moves.filterNotNull().mapNotNull { m -> bestDuelHit(data, brain.member(claw.copy(moves = listOf(m, null, null, null)))!!, th, true) }
            val best = bestDuelHit(data, brain.member(claw)!!, th, true) ?: continue
            val fewest = one.minOf { it.uses ?: 99 }
            assertEquals("${th.name}: fewest expected uses", fewest, best.uses ?: 99)
            val tied = one.filter { (it.uses ?: 99) == fewest && it.priority == best.priority }
            assertEquals("${th.name}: the surer move of the tie (${best.moveId})", tied.maxOf { it.accuracy }, best.accuracy, 1e-9)
        }
    }

    /** Mega Launcher's 1.5× reaches the duel calc: Clawitzer's Dark Pulse hits Farigiraf half again as hard with it. */
    @Test fun megaLauncherCountsInTheDuelCalc() {
        val fari = brain.member(BrainFixtures.mon("farigiraf", "trickroom", "psychic", "protect", "helpinghand"))!!
        fun hit(ability: String) = bestDuelHit(data, brain.member(BrainFixtures.mon("clawitzer", "darkpulse", ability = ability))!!, fari, true)!!.mean
        assertEquals(1.5, hit("megalauncher") / hit("noability"), 0.02)
    }

    @Test fun theOwnersTrickRoomTeam() {
        val team = ImproveOwnerTeamTest.ownerTeam
        val r = check("owner Trick Room", team, team.map { it.speciesId!! })
        val end = applyChanges(team, r.changes)
        assertTrue("Farigiraf and Meganium stay", end[0].speciesId == "meganium" && end[3].speciesId == "farigiraf")
        val all = r.changes + r.options
        assertTrue("a suggestion keeps Farigiraf and Meganium, or an honest verdict", all.any { it.slot != 0 && it.slot != 3 } || r.verdict != null)
        assertFalse("no option swaps out Farigiraf", r.options.any { it.slot == 3 && it.apply(end[3]).speciesId != "farigiraf" })
    }

    @Test fun aSunHyperOffenseTeam() {
        val team = MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
            .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it }
        check("sun hyper offense (27-0)", team)
    }

    @Test fun aTailwindTeam() {
        val team = MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
            .map { if (it.speciesId == "salamence") it.copy(item = "salamencite") else it }
        assertTrue("whimsicott".let { id -> "tailwind" in team.first { it.speciesId == id }.moves })
        check("Tailwind", team)
    }

    @Test fun aBalanceTeam() {
        val team = MetaBrainFixture.usualTeam("incineroar", "rillaboom", "archaludon", "milotic", "gholdengo", "floetteeternal")
            .map { if (it.speciesId == "floetteeternal") it.copy(item = "floettite") else it }
        check("balance", team)
    }
}
