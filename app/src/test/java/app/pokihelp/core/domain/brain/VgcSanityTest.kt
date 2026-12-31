package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.teams.battleSpecies
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import app.pokihelp.core.domain.pro.prep.OptimizeFixtures
import org.junit.Test
import org.junit.Assert.assertNull
import org.junit.Assert.assertNotNull
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.data.Stats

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
open class VgcSanityTest {
    /** The shared Top N these rules run at; [VgcSanityTop50Test] runs every rule again at Top 50. */
    protected open val topN: Int = SCORED_THREATS
    private val brain by lazy { MetaBrainFixture.brainAt(topN) }
    private val calcWords = listOf("HKO", "Outspeeds", "Survives", "Moves before", "Minimum Speed")
    private val moveNames by lazy { data.movesById.values.map { it.name }.filter { it.length > 3 }.sortedByDescending { it.length } }

    private fun mega(s: TeamSlot) = battleSpecies(data, s)?.isMega == true

    private fun check(label: String, team: List<TeamSlot>, owned: List<String> = emptyList()): Improvement {
        val b = if (owned.isEmpty()) brain else MetaBrainFixture.newBrain(owned.map { OwnedEntry(it) }, topN)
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
                if (newOhko.isNotEmpty()) assertTrue("$label: ${newOhko.map { it.name }} now OHKO ${inc.name}: ${c.reason}", costs.none(::isNoCost))
            }
            val trNext = b.membersOf(next).any { Role.TRICK_ROOM in it.roles }
            for (line in lines.filter { "you move first" in it }) {
                // Two threats can share a name (Garchomp and its Mega at Top 50): the line is about the one whose Speeds it shows.
                val named = b.threats.filter { line.startsWith("Beats their ${it.name}:") }
                val foe = named.firstOrNull { th -> duel(data, inc, th, b.doubles).let { "Speed ${it.mySpeed} vs ${it.theirSpeed}" in line } } ?: named.first()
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
            // An option (not kept by the search) is noise unless it answers a named top-10 threat or adds +1.0 (coordinator 2026-12-27).
            if (base !== team) assertTrue("$label: option ${c.to} (${"%+.1f".format(c.gain)}) names a top-$TOP_FIX threat or gains $OPTION_MIN: ${c.reason}",
                c.gain >= OPTION_MIN || (lines - costs.toSet()).any { l -> b.threats.take(TOP_FIX).any { Regex("""\b${Regex.escape(it.name)}\b""").containsMatchIn(l) } })
            // Dropping the only priority blocker on a team with a speed setter is a stated cost, and it needs a strong case.
            if (guardLossNote(base, c.slot, next[c.slot], b::member) != null) {
                assertTrue("$label: ${c.to} gives up the only priority blocker unstated: ${c.reason}", lines.any { it.startsWith("Gives up ") })
                assertTrue("$label: ${c.to} gives up the only priority blocker for ${"%+.1f".format(c.gain)}", c.gain >= MEGA_TRADE_MIN)
            }
            // An Iron Ball on a Flying type or Levitate user grounds it: offered only on a Trick Room team, with its plan stated.
            if (next[c.slot].item == IRON_BALL && inc.airborne) {
                assertTrue("$label: ${inc.name}'s Iron Ball on a team without Trick Room", trNextTeam(b, next))
                assertTrue("$label: ${inc.name}'s Iron Ball states its plan: ${c.reason}", lines.any { it.startsWith("Iron Ball plan: Speed ") && "grounded" in it })
            }
            for (line in lines - costs.toSet() - lines.filter { it.startsWith("Trades Mega") || it.startsWith("Keeps ") || it.startsWith("Iron Ball plan:") || it.startsWith("Gives up ") }.toSet()) {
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

    private fun trNextTeam(b: DefaultTeamBrain, team: List<TeamSlot>) = b.membersOf(team).any { Role.TRICK_ROOM in it.roles }

    /**
     * Best 6 and Build around pick reasons are battle terms (coordinator 2026-12-27): each pick states its job, every other line is a
     * count of real duels, a duel against a named top-N foe with a calc word, or where players use it; never a type count or a
     * checklist item ("Ground: 3 weak now", "Adds Intimidate", "Fixes: only one spread move").
     */
    @Test fun bestSixReasonsAreBattleTerms() {
        for (anchor in listOf(null, "meganiummega", "farigiraf", "whimsicott", "pelipper")) {
            val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = anchor))
            println("== Best 6 ${anchor ?: "(none)"}: ${best.slots.map { it.speciesId }} ${"%.1f".format(best.score.total)} ${best.score.grade}")
            for (p in best.members) {
                val all = p.reasons + p.anchorReasons
                val name = p.candidate.slot.speciesId
                all.forEach { println("   $name: ${it.text}") }
                assertTrue("$name states its job: $all", all.any { it.text.startsWith("Job: ") })
                for (r in all) {
                    assertFalse("$name: a type count or checklist item: ${r.text}", isChecklistReason(r.text))
                    // A switch-in claim names the attack, the % taken or the immunity, and the follow-up risk (pivot spec rules).
                    if (r.text.startsWith("Switches into ")) {
                        val m = Regex("""^Switches into (.+)'s (.+?)( \(\d+% to hit\))? for (.+?): (.+)$""").find(r.text)
                        assertTrue("$name: switch-in line shape: ${r.text}", m != null)
                        val (foe, move) = m!!.groupValues[1] to m.groupValues[2]
                        // The top N can hold two sets of one species (a physical and a special Garchomp): any of them may be the one.
                        val ths = brain.threats.filter { it.name == foe }
                        assertTrue("$name: a top-$topN foe: ${r.text}", ths.isNotEmpty())
                        assertTrue("$name: $move is a live attack of $foe: ${r.text}", ths.any { th -> th.damaging.any { it.name == move && liveMove(brain, th, it.id) } })
                        val rest = m.groupValues[5]
                        assertTrue("$name: the % or the immunity: ${r.text}", Regex("""^takes \d+%""").containsMatchIn(rest) || rest.startsWith("immune"))
                        assertTrue("$name: the follow-up risk: ${r.text}", ", then " in rest || "safe once" in rest || "none of its attacks hurt it" in rest)
                    }
                    if (r.text.startsWith("Beats their ")) {
                        assertTrue("$name names a top-$topN foe: ${r.text}", brain.threats.any { r.text.startsWith("Beats their ${it.name}:") })
                        assertTrue("$name: a calc fact: ${r.text}", calcWords.any { it in r.text })
                    }
                }
            }
        }
    }

    /** A grounded Iron Ball needs Trick Room and a real gain in move order there; the plan line says both. */
    @Test fun aGroundedIronBallNeedsItsPlan() {
        val team = OptimizeFixtures.ownerTeam
        val clawitzer = team.indexOfFirst { it.speciesId == "clawitzer" }
        fun ballSalamence(on: List<TeamSlot>) = on.toMutableList().also { it[clawitzer] = BrainFixtures.mon("salamence", "dracometeor", "flamethrower", "hurricane", "protect", item = IRON_BALL) }
        val withBall = ballSalamence(team)
        val plan = groundedBallPlan(brain, team, withBall, clawitzer)
        // With Trick Room the plan names the Speed, the move order gained against the top N, and the grounding.
        val m = Regex("""^Iron Ball plan: Speed (\d+) under Trick Room moves before (\d+) of the top (\d+) \(was (\d+)\); it is grounded, so Ground moves hit it$""").find(plan!!)
        assertTrue("plan line: $plan", m != null)
        assertTrue("a real gain in move order: $plan", m!!.groupValues[2].toInt() > m.groupValues[4].toInt())
        // No Trick Room on the team: no plan either.
        val noTr = withBall.map { s -> s.copy(moves = s.moves.map { if (it == "trickroom") "protect" else it }) }
        assertEquals(NO_PLAN, groundedBallPlan(brain, team, noTr, clawitzer))
        // A grounded holder (not Flying, no Levitate) needs no plan line.
        val grounded = team.toMutableList().also { it[clawitzer] = it[clawitzer].copy(item = IRON_BALL) }
        assertEquals(null, groundedBallPlan(brain, team, grounded, clawitzer))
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
    // ---- Team coach (wave 2, 2026-12-27): every new surface obeys the same rules ----

    private val archetypes: List<Pair<String, List<TeamSlot>>> by lazy {
        listOf(
            "owner Trick Room" to ImproveOwnerTeamTest.ownerTeam,
            "sun hyper offense (27-0)" to MetaBrainFixture.usualTeam("dragapult", "charizard", "sneasler", "basculegion", "rillaboom", "kingambit")
                .map { if (it.speciesId == "charizard") it.copy(item = "charizarditey") else it },
            "Tailwind" to MetaBrainFixture.usualTeam("whimsicott", "salamence", "sneasler", "kingambit", "garchomp", "basculegion")
                .map { if (it.speciesId == "salamence") it.copy(item = "salamencite") else it },
            "balance" to MetaBrainFixture.usualTeam("incineroar", "rillaboom", "archaludon", "milotic", "gholdengo", "floetteeternal")
                .map { if (it.speciesId == "floetteeternal") it.copy(item = "floettite") else it },
        )
    }

    /** Every move named in [line] that is not one of [ours] is a live top move of a foe the line names (in [foes]). */
    private fun movesAreLive(label: String, b: DefaultTeamBrain, line: String, ours: Set<String>, foes: List<Member>) {
        var rest = line
        for (name in moveNames) {
            if (!Regex("""\b${Regex.escape(name)}\b""").containsMatchIn(rest)) continue
            rest = rest.replace(name, "")
            if (name in ours) continue
            val named = foes.filter { it.name in line }
            assertTrue("$label: $name is a live move of ${named.map { it.name }}: $line", named.any { th -> th.moves.any { it.name == name && liveMove(b, th, it.id) } })
        }
    }

    /**
     * Bring 4 (coach): a Trick Room plan never leaves its setter home without saying the plan changes; a lead never pairs two Fake Out
     * users; every "Beats their X" line names one of their Pokémon with a calc fact; a foe move is named only when players run it; "their
     * Tailwind" and "their Fake Out" only for foes that run them.
     */
    @Test fun bringFourMakesVgcSense() {
        val b = brain
        val planner = BattlePlanner(b)
        val foes = listOf(archetypes[1].second) + b.context.metaTeams.take(8).map { it.slots }
        for ((label, team) in archetypes) for (theirs in foes) {
            if (theirs == team) continue
            val plan = b.bringFour(team, theirs) {}
            val ms = b.membersOf(team)
            val opp = theirs.filter { it.speciesId != null }.mapNotNull { memberFacts(data, planner.opponentSlot(it)) }
            val setters = team.indices.filter { team[it].speciesId != null && "trickroom" in team[it].moves }
            if (speedPlan(ms) == SpeedPlan.TRICK_ROOM && setters.isNotEmpty())
                assertTrue("$label: the Trick Room setter comes (${plan.bring})", plan.bring.any { it in setters } || plan.reasons.any { "plan changes" in it.text })
            assertTrue("$label: one Fake Out user leads at most", plan.lead.count { "fakeout" in team[it].moves } <= 1)
            val ours = team.flatMap { it.moves.filterNotNull() }.mapNotNull { data.movesById[it]?.name }.toSet()
            for (r in plan.reasons) {
                val line = r.text
                println("   bring $label: $line")
                assertFalse("$label: no type-count reason: $line", listOf("weak to", "resist", "super-effective").any { it in line })
                if ("Beats their " in line) {
                    assertTrue("$label: names one of theirs: $line", opp.any { "Beats their ${it.name}:" in line })
                    assertTrue("$label: a calc fact: $line", "HKO" in line)
                }
                if ("Tailwind then makes them slower" in line || "Tailwind makes them slower" in line)
                    assertTrue("$label: they run Tailwind: $line", opp.any { Role.TAILWIND in it.roles && liveMove(b, it, "tailwind") })
                if ("Fake Out" in line && "blocks their" in line)
                    assertTrue("$label: they run Fake Out: $line", opp.any { Role.FAKE_OUT in it.roles && liveMove(b, it, FAKE_OUT) })
                movesAreLive(label, b, line, ours, opp)
            }
        }
    }

    /** Game plan (coach): leads never pair two Fake Out users; a Trick Room team leads with its setter in one of its two leads; the win condition is a duel count. */
    @Test fun gamePlanMakesVgcSense() {
        for ((label, team) in archetypes) {
            val p = gamePlan(brain, team)!!
            println("== game plan $label: ${p.style} | ${p.winCondition} | ${p.leads.joinToString { it.names + " — " + it.why }} | back ${p.back?.names} — ${p.back?.why}")
            for (l in p.leads) assertTrue("$label: one Fake Out user per lead: ${l.names}", l.slots.count { "fakeout" in team[it].moves } <= 1)
            val ms = brain.membersOf(team)
            if (speedPlan(ms) == SpeedPlan.TRICK_ROOM) assertTrue("$label: a lead sets Trick Room", p.leads.any { l -> l.slots.any { "trickroom" in team[it].moves } })
            assertTrue("$label: a duel count: ${p.winCondition}", "of the top" in p.winCondition)
            val lines = listOf(p.winCondition) + p.winDetail + p.leads.map { it.why } + listOfNotNull(p.back?.why)
            for (line in lines) assertFalse("$label: no type-count reason: $line", listOf("weak to", "resist", "super-effective").any { it in line })
            // Honest counts: a count over several members reads "by at least one of"; "they beat 20 of the top 20" never appears.
            for (line in lines) assertFalse("$label: a union count reads as one: $line", Regex("(they|and \\w+) beat \\d+ of the top").containsMatchIn(line))
            // The plan's details describe its first lead: a Fake Out partner is named only when it leads.
            val lead = p.leads.firstOrNull()?.slots?.map { brain.member(team[it])!!.name }.orEmpty()
            for (d in p.winDetail.filter { "'s Fake Out covers" in it }) assertTrue("$label: $d but the lead is $lead", lead.any { d.startsWith("$it's Fake Out") })
            val ours = team.flatMap { it.moves.filterNotNull() }.mapNotNull { data.movesById[it]?.name }.toSet()
            for (line in lines) movesAreLive(label, brain, line, ours, brain.threats)
        }
    }

    /**
     * Set check (coach): a move in the species' live top moves is never "rare"; no fix takes away the team's only Trick Room, Tailwind,
     * Fake Out or screens, or the Mega Stone; every fix says what it costs; a Choice item or Assault Vest with a status move is always flagged, but for Trick on a Choice item and sets tournament teams run.
     */
    @Test fun setCheckMakesVgcSense() {
        val teams = archetypes + TeamCoachTest.coachTeams().take(20).map { it.name to it.slots }
        for ((label, team) in teams) {
            val flags = teamSetCheck(brain, team)
            for (f in flags) {
                val slot = team[f.slot]
                println("   set check $label: ${slot.speciesId}: ${f.text} | ${f.fixText} | ${f.cost}")
                if (f.kind == SetFlagKind.RARE_MOVE) {
                    val usage = brain.builds.usageOf(slot)!!
                    val ranked = usage.moves.sortedByDescending { it.second }
                    val moved = slot.moves.filterNotNull().filter { f.text.startsWith(data.movesById[it]!!.name + " is rare") }
                    for (id in moved) {
                        val rank = ranked.indexOfFirst { it.first.id == id }
                        assertTrue("$label: ${slot.speciesId}'s $id is in its live top moves", rank < 0 || rank >= 8 && ranked[rank].second < RARE_MOVE_SHARE)
                        assertFalse("$label: a key move is never rare: $id", keyMoveGroup(id) != null)
                    }
                }
                val fix = f.fix ?: continue
                assertTrue("$label: the fix costs something: ${f.cost}", f.cost.isNotEmpty() && f.cost.all { it.startsWith("Loses:") })
                if (TeamCoachTest.isMegaSlot(slot)) assertEquals("$label: the Mega keeps its stone", slot.item, fix.item)
                val after = team.toMutableList().also { it[f.slot] = fix }
                val before = brain.membersOf(team)
                val now = brain.membersOf(after)
                for (job in listOf(Job.TRICK_ROOM, Job.TAILWIND, Job.FAKE_OUT, Job.SCREENS)) {
                    if (before.any { job in jobsOf(it) }) assertTrue("$label: ${slot.speciesId}'s fix keeps ${job.label}", now.any { job in jobsOf(it) })
                }
            }
            for (i in team.indices) {
                val m = brain.member(team[i]) ?: continue
                val clash = (team[i].item in app.pokihelp.core.domain.damage.CHOICE_ITEMS || team[i].item == "assaultvest") && 
                    m.status.any { it.id !in setOf("trick", "switcheroo") && brain.context.played.count { p -> p.speciesId == team[i].speciesId && p.item == team[i].item && it.id in p.moves } < PLAYED_MIN }
                if (clash) assertTrue("$label: ${team[i].speciesId} ${team[i].item} with ${m.status.map { it.id }} is flagged", flags.any { it.slot == i && it.kind == SetFlagKind.ITEM_CLASH })
            }
        }
    }

    /**
     * Make spread (coach): only legal SP (each stat at most the rule's cap, the total at most the rule's total); each goal is met as the
     * calc says, or says why not; under Trick Room no Speed is added, and with no Speed goal no point goes to Speed.
     */
    @Test fun makeSpreadMakesVgcSense() {
        val rules = data.rules
        for ((label, team) in archetypes) for (i in team.indices) {
            val goals = spreadGoals(brain, team, i)
            if (goals.isEmpty()) continue
            val picks = listOf(
                TeamCoachTest.SpreadKinds.mapNotNull { k -> goals.firstOrNull { k.isInstance(it.goal) && it.state == app.pokihelp.core.domain.brain.GoalState.REACH }?.goal },
                goals.take(3).map { it.goal },
            )
            for (pick in picks) {
                val made = makeSpread(brain, team, i, pick)!!
                val sp = made.sp
                assertTrue("$label: legal SP $sp", app.pokihelp.core.domain.Stat.entries.all { sp[it] in 0..rules.maxSpPerStat } && sp.total <= rules.maxSpTotal)
                val me = memberFacts(data, team[i].copy(sp = sp))!!
                for (r in made.results) {
                    val th = brain.threats.first { it.id == r.goal.threatId }
                    val really = when (val g = r.goal) {
                        is SpreadGoal.Outspeed -> when (g.mode) { SpeedMode.TRICK_ROOM -> me.speed < th.speed; SpeedMode.TAILWIND -> me.speed * 2 > th.speed; SpeedMode.PLAIN -> me.speed > th.speed }
                        is SpreadGoal.Survive -> spreadHit(th, me, g.moveId).second < 100.0
                        is SpreadGoal.Ko -> spreadHit(me, th, g.moveId).first * g.hits >= 100.0
                        is SpreadGoal.LiveThenKo -> (!g.foeFirst || spreadHit(th, me, g.moveId).second < 100.0) && spreadHit(me, th, g.myMoveId).first >= 100.0
                        is SpreadGoal.TwoHits -> spreadHit(th, me, g.moveId).second + spreadHit(brain.threats.first { it.id == g.partnerId }, me, g.partnerMoveId).second < 100.0
                    }
                    assertEquals("$label ${team[i].speciesId}: ${r.text}", really, r.met)
                    if (!r.met) assertTrue("$label: says why: ${r.text}", r.text.startsWith("Not ") || r.text.startsWith("Can't"))
                }
                if (pick.none { it is SpreadGoal.Outspeed && it.mode != SpeedMode.TRICK_ROOM }) assertEquals("$label ${team[i].speciesId}: no Speed for nothing: $sp", 0, sp.spe)
            }
        }
    }

    private fun spreadHit(att: Member, def: Member, moveId: String): Pair<Double, Double> {
        val a = if (def.ability == INTIMIDATE) att.attackerIntimidated else att.attacker
        val d = app.pokihelp.core.domain.damage.calcMoveDamage(a, def.defender, data.movesById.getValue(moveId), app.pokihelp.core.domain.damage.Field(doubles = true), data.typeChart)
        return d.minPercent to d.maxPercent
    }

    /**
     * One rule for every engine (owner 2026-12-27: Best 6's Careful, 0 Attack Salamence with three physical attacks): what an engine
     * brings to these teams has no [setProblems], beyond one the user's own set had already. [SetSenseEnginesTest] runs more anchors.
     */
    @Test fun everyEngineProposesSetsThatMakeSense() {
        fun sound(what: String, s: TeamSlot, was: TeamSlot? = null) {
            val had = was?.takeIf { it.speciesId == s.speciesId }?.let { setProblems(data, it) }.orEmpty().toSet()
            assertEquals("$what: ${s.speciesId} @ ${s.item} ${s.nature} ${s.sp} ${s.moves}", emptyList<String>(), setProblems(data, s) - had)
        }
        val best = brain.bestSix(BestSixOptions(ownedOnly = false, anchor = "salamence"))
        (listOf(best) + best.alternatives).forEach { t -> t.slots.forEach { sound("Build around", it) } }
        for ((label, team) in archetypes) {
            for (i in team.indices) {
                val a = brain.buildFor(team, i)
                val moves = team[i].moves.toMutableList().also { m -> a.changes.forEach { c -> c.replaceIndex?.let { m[it] = c.moveId } } }
                sound("$label tips", team[i].copy(item = null, moves = moves, nature = a.nature, sp = a.sp))
                fitTeam(brain, team, i)?.let { sound("$label Fit", it.slot) }
                val open = team.toMutableList().also { it[i] = TeamSlot() }
                brain.fillGaps(open, limit = 5).let { it.owned + it.notOwned }.forEach { sound("$label slot pick", it.candidate.slot) }
            }
            val r = improveTeam(brain, team, emptySet(), null, budgetMs = 2000) {}
            val end = applyChanges(team, r.changes)
            end.forEachIndexed { i, s -> sound("$label Improve", s, team[i]) }
            r.options.forEach { c -> sound("$label Improve option", c.apply(end[c.slot]), end[c.slot]) }
        }
    }

    /** Proven cores (coach): each core's count is the real number of that style's tournament teams holding all of it, at least 2, with its engine. */
    @Test fun coresComeFromRealCounts() {
        val teams = TeamCoachTest.coachTeams()
        for (style in TeamStyle.entries) {
            val ofStyle = teams.filter { style in stylesOf(data, it.slots) }
            for (c in provenCores(data, teams, style)) {
                val real = ofStyle.count { t -> t.slots.mapNotNull { it.speciesId }.containsAll(c.ids) }
                assertTrue("${style.label} ${c.ids}: at least $CORE_MIN", c.count >= CORE_MIN)
                assertTrue("${style.label} ${c.ids}: ${c.count} of ${c.of} counted, $real hold it", c.count <= real && c.of == ofStyle.size)
                when (style) {
                    TeamStyle.TRICK_ROOM -> assertTrue("${c.ids} holds a Trick Room setter", ofStyle.any { t -> t.slots.any { it.speciesId in c.ids && "trickroom" in it.moves } })
                    else -> {}
                }
            }
        }
    }

    // ---- Switch-in rules (moved from SwitchInsTest, coordinator 2026-12-27): who can come in on a foe's real attack aimed at a
    // teammate, what it takes (immunities, absorbs, Air Balloon once, resists), whether the next attack then KOs it ("safe once"), the
    // Doubles covers (Wide Guard, redirection), our own spread Ground moves over floating partners, and the team's terrain.

    private val swMax = Stats(32, 32, 0, 32, 0, 0)

    private fun swM(slot: TeamSlot) = memberFacts(data, slot)!!
    private fun swThreat(slot: TeamSlot, weight: Double = 1.0): SwitchThreat { val t = swM(slot); return SwitchThreat(t, weight, t.damaging) }
    private fun swReport(team: List<TeamSlot>, vararg threats: SwitchThreat) = switchIns(data, true, team.map(::swM), threats.toList())
    private fun swCase(r: SwitchInReport, attack: String, threatened: String) = r.cases.single { it.attack.id == attack && it.threatened.id == threatened }
    private fun swPivot(c: SwitchCase, id: String) = c.pivots.single { it.member.id == id }

    private val swTorkoal = mon("torkoal", "heatwave", "eruption", "earthpower", "protect", item = "charcoal", nature = Nature.MODEST, sp = swMax, ability = "drought")
    private val swGarchomp = mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "lifeorb", nature = Nature.JOLLY, sp = swMax, ability = "roughskin")
    private val swMeganium = mon("meganium", "solarbeam", "dazzlinggleam", "protect", nature = Nature.MODEST, sp = swMax, ability = "overgrow")
    private val swHeatran = mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", nature = Nature.MODEST, sp = swMax, ability = "flashfire")
    private val swBalloonTran = swHeatran.copy(item = "airballoon")
    private val swRotom = mon("rotomwash", "hydropump", "thunderbolt", "protect", nature = Nature.MODEST, sp = swMax, ability = "levitate")
    private val swClawitzer = mon("clawitzer", "waterpulse", "aurasphere", "darkpulse", "protect", item = "airballoon", nature = Nature.MODEST, sp = swMax, ability = "megalauncher")

    @Test fun switchIn_flashFireIsImmuneToFire() {
        val c = swCase(swReport(listOf(swMeganium, swHeatran), swThreat(swTorkoal)), "heatwave", "meganium")
        val p = swPivot(c, "heatran")
        assertEquals("flashfire", p.immunity)
        assertEquals(0.0, p.taken, 0.0)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("immune (Flash Fire"))
    }

    @Test fun switchIn_levitateFloatsOverGroundAndStaysSafe() {
        val c = swCase(swReport(listOf(swHeatran, swRotom), swThreat(swGarchomp)), "earthquake", "heatran")
        val p = swPivot(c, "rotomwash")
        assertEquals("levitate", p.immunity)
        assertFalse(p.once)
        assertEquals(SwitchSafety.SAFE, p.safety)
    }

    @Test fun switchIn_airBalloonFloatsOverGroundOnlyOnce() {
        val c = swCase(swReport(listOf(swHeatran, swClawitzer), swThreat(swGarchomp)), "earthquake", "heatran")
        val p = swPivot(c, "clawitzer")
        assertEquals("airballoon", p.immunity)
        assertTrue(p.once)
        assertEquals(SwitchSafety.ONCE, p.safety)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("Clawitzer immune once (Air Balloon"))
    }

    @Test fun switchIn_ownAirBalloonIsReadAsImmuneOnce() {
        val c = swCase(swReport(listOf(swBalloonTran, swMeganium), swThreat(swGarchomp)), "earthquake", "heatran")
        assertTrue(c.selfBalloon)
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).contains("Air Balloon Heatran: immune once"))
    }

    @Test fun switchIn_waterAbsorbAndStormDrainSoakWater() {
        val bascu = mon("basculegion", "wavecrash", "lastrespects", "aquajet", "protect", item = "mysticwater", nature = Nature.ADAMANT, sp = swMax, ability = "adaptability")
        val vaporeon = mon("vaporeon", "scald", "icebeam", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "waterabsorb")
        val tatsugiri = mon("tatsugiri", "dracometeor", "muddywater", "protect", nature = Nature.MODEST, sp = swMax, ability = "stormdrain")
        val c = swCase(swReport(listOf(swHeatran, vaporeon, tatsugiri), swThreat(bascu)), "wavecrash", "heatran")
        assertEquals("waterabsorb", swPivot(c, "vaporeon").immunity)
        assertEquals("stormdrain", swPivot(c, "tatsugiri").immunity)
        // Storm Drain also pulls a single-target Water move away from its partner.
        assertTrue(c.covers.any { it.kind == CoverKind.ABILITY_REDIRECT && it.member.id == "tatsugiri" })
    }

    @Test fun switchIn_doubleResistTakesAQuarter() {
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", item = "miracleseed", nature = Nature.ADAMANT, sp = swMax, ability = "grassysurge")
        val swampert = mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", nature = Nature.ADAMANT, sp = swMax, ability = "torrent")
        val c = swCase(swReport(listOf(swampert, swHeatran), swThreat(rillaboom)), "woodhammer", "swampert")
        val p = swPivot(c, "heatran")
        assertEquals(0.25, p.effectiveness, 0.0)
        assertTrue("took ${p.taken}", p.taken < 25.0)
    }

    @Test fun switchIn_followUpThatKosFlipsSafeToSafeOnce() {
        val specsTran = mon("heatran", "heatwave", "earthpower", "flashcannon", "protect", item = "choicespecs", nature = Nature.MODEST, sp = swMax, ability = "flashfire")
        val c = swCase(swReport(listOf(swMeganium, swHeatran), swThreat(specsTran)), "heatwave", "meganium")
        val p = swPivot(c, "heatran")
        assertEquals("flashfire", p.immunity)
        assertEquals(SwitchSafety.ONCE, p.safety)
        assertEquals("earthpower", p.followUp?.move?.id)
        assertTrue(p.followUp!!.kos)
        val line = switchCaseLine(data, c)
        assertTrue(line, line.contains("safe once") && line.contains("Earth Power"))
    }

    @Test fun switchIn_ownSpreadGroundMoveCountsFloatingPartners() {
        val swampert = mon("swampert", "earthquake", "waterfall", "icywind", "protect", nature = Nature.ADAMANT, sp = swMax, ability = "torrent")
        val talonflame = mon("talonflame", "bravebird", "tailwind", "protect", nature = Nature.JOLLY, sp = swMax, ability = "galewings")
        val r = swReport(listOf(swampert, swBalloonTran, talonflame, swMeganium))
        val s = r.synergies.single { it.user.id == "swampert" && it.move.id == "earthquake" }
        val tran = s.partners.single { it.member.id == "heatran" }
        assertEquals("airballoon", tran.immunity)
        assertTrue(tran.once)
        assertEquals("Flying", s.partners.single { it.member.id == "talonflame" }.immunity)
        assertNull(s.partners.single { it.member.id == "meganium" }.immunity)
        val line = spreadSynergyLine(data, s)
        assertTrue(line, line.contains("Earthquake") && line.contains("Talonflame immune (Flying)") && line.contains("Heatran immune once (Air Balloon)"))
    }

    @Test fun switchIn_wideGuardCoversSpreadButNotSingleTargetMoves() {
        val talonflame = mon("talonflame", "bravebird", "tailwind", "protect", nature = Nature.JOLLY, sp = Stats(32, 0, 0, 0, 0, 0), ability = "galewings")
        val pelipper = mon("pelipper", "hurricane", "weatherball", "wideguard", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "drizzle")
        val r = swReport(listOf(talonflame, pelipper), swThreat(swGarchomp))
        val c = swCase(r, "rockslide", "talonflame")
        assertTrue(c.covers.any { it.kind == CoverKind.WIDE_GUARD && it.member.id == "pelipper" })
        r.cases.filter { it.attack.id == "dragonclaw" }.forEach { assertTrue(it.covers.none { cv -> cv.kind == CoverKind.WIDE_GUARD }) }
    }

    @Test fun switchIn_ragePowderCoversSingleTargetButNotFromAGrassType() {
        val sinistcha = mon("sinistcha", "matchagotcha", "ragepowder", "trickroom", "protect", nature = Nature.BOLD, sp = Stats(32, 0, 32, 0, 0, 0), ability = "hospitality")
        val sneasler = mon("sneasler", "closecombat", "direclaw", "fakeout", "protect", item = "whiteherb", nature = Nature.JOLLY, sp = swMax, ability = "unburden")
        val r = swReport(listOf(swHeatran, sinistcha), swThreat(sneasler))
        val c = swCase(r, "closecombat", "heatran")
        assertTrue(c.covers.any { it.kind == CoverKind.REDIRECT && it.member.id == "sinistcha" })
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", item = "miracleseed", nature = Nature.ADAMANT, sp = swMax, ability = "grassysurge")
        val swampert = mon("swampert", "waterfall", "highhorsepower", "icywind", "protect", nature = Nature.ADAMANT, sp = swMax, ability = "torrent")
        val r2 = swReport(listOf(swampert, sinistcha), swThreat(rillaboom))
        assertTrue(swCase(r2, "woodhammer", "swampert").covers.none { it.kind == CoverKind.REDIRECT })
    }

    @Test fun switchIn_noSwitchInNamesTheAttackAndTheTarget() {
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", nature = Nature.ADAMANT, sp = swMax, ability = "grassysurge")
        val r = swReport(listOf(swMeganium, rillaboom), swThreat(swTorkoal))
        val c = swCase(r, "heatwave", "meganium")
        assertTrue(c.pivots.isEmpty())
        assertTrue(switchCaseLine(data, c), switchCaseLine(data, c).let { it.startsWith("No safe switch-in: Torkoal's Heat Wave (90% to hit) into Meganium") })
    }

    @Test fun switchIn_coverageFollowsTheGivenWeights() {
        val team = listOf(swHeatran, swRotom, swMeganium)
        val even = swReport(team, swThreat(swGarchomp, 1.0), swThreat(swTorkoal, 1.0))
        val scaled = swReport(team, swThreat(swGarchomp, 5.0), swThreat(swTorkoal, 5.0))
        assertEquals(even.coverage, scaled.coverage, 1e-9)
        val g = swReport(team, swThreat(swGarchomp)).coverage
        val t = swReport(team, swThreat(swTorkoal)).coverage
        val leaning = swReport(team, swThreat(swGarchomp, 3.0), swThreat(swTorkoal, 1.0)).coverage
        assertTrue("$g $t $leaning", if (g > t) leaning > even.coverage else leaning <= even.coverage)
        assertTrue(even.coverage in 0.0..1.0)
    }

    @Test fun switchIn_everyCaseLineNamesTheAttackTheDamageAndTheFollowUp() {
        val r = swReport(listOf(swHeatran, swRotom, swMeganium, swClawitzer), swThreat(swGarchomp), swThreat(swTorkoal))
        assertTrue(r.cases.isNotEmpty())
        r.cases.forEach { c ->
            val line = switchCaseLine(data, c)
            assertTrue(line, line.contains(c.attack.name) && line.contains(c.threat.member.name))
            c.pivots.forEach { p ->
                assertTrue(line, line.contains(p.member.name))
                assertTrue(line, p.immunity != null && line.contains("immune") || line.contains("takes ${p.taken.toInt()}%") || line.contains("takes ${Math.round(p.taken)}%"))
                assertNotNull("follow-up named", p.followUp)
                assertTrue(line, line.contains(p.followUp!!.move.name))
            }
        }
    }

    /** By threat, not by case: one move that 2HKOs five members counts once (the score part and the Summary row read alike). */
    @Test fun switchIn_coverageCountsEachThreatOnce() {
        val ms = brain.membersOf(SwitchInsOwnerTest.ownerSwampert)
        val r = brain.switches.report(ms)
        val groups = r.cases.groupBy { it.threat }
        val byThreat = groups.entries.sumOf { (t, cs) -> t.weight * cs.sumOf { it.value } / cs.size } / groups.keys.sumOf { it.weight }
        assertEquals(byThreat, r.coverage, 1e-9)
        val tr = ms.any { Role.TRICK_ROOM in it.roles }
        val cells = ms.map { it.cellsOn(ms, tr, brain.doubles) }
        assertEquals(r.coverage, brain.switches.shares(ms, cells).first, 1e-9)
        // Every threat is the shared Top N, weighted 0.5^(k/12).
        assertEquals(brain.threats.size, brain.switches.threats.size)
        brain.switches.threats.forEachIndexed { k, t -> assertEquals(threatWeight(k), t.weight, 1e-12) }
    }

    @Test fun switchIn_grassyTerrainHalvesEarthquakeIntoSwitchIns() {
        val rillaboom = mon("rillaboom", "woodhammer", "grassyglide", "highhorsepower", "fakeout", nature = Nature.ADAMANT, sp = swMax, ability = "grassysurge")
        assertEquals(app.pokihelp.core.domain.damage.Terrain.GRASSY, switchTerrain(listOf(swM(rillaboom), swM(swHeatran))))
        val model = SwitchInModel(data, true)
        val quake = data.movesById.getValue("earthquake")
        val plain = model.hit(swM(swGarchomp), swM(swMeganium), quake)
        val grassy = model.hit(swM(swGarchomp), swM(swMeganium), quake, terrain = app.pokihelp.core.domain.damage.Terrain.GRASSY)
        assertEquals(plain.top / 2, grassy.top, plain.top * 0.05)
    }

    @Test fun switchIn_psychicTerrainStopsPriorityIntoGroundedSwitchIns() {
        val indeedee = mon("indeedeef", "followme", "psychic", "helpinghand", "protect", nature = Nature.BOLD, sp = swMax, ability = "psychicsurge")
        assertEquals(app.pokihelp.core.domain.damage.Terrain.PSYCHIC, switchTerrain(listOf(swM(indeedee), swM(swHeatran))))
        val bascu = mon("basculegion", "wavecrash", "lastrespects", "aquajet", "protect", item = "mysticwater", nature = Nature.ADAMANT, sp = swMax, ability = "adaptability")
        val talonflame = mon("talonflame", "bravebird", "tailwind", "protect", nature = Nature.JOLLY, sp = swMax, ability = "galewings")
        val model = SwitchInModel(data, true)
        val jet = data.movesById.getValue("aquajet")
        val psychic = app.pokihelp.core.domain.damage.Terrain.PSYCHIC
        assertEquals("psychicterrain", model.hit(swM(bascu), swM(swMeganium), jet, terrain = psychic).immunity)
        assertNull(model.hit(swM(bascu), swM(talonflame), jet, terrain = psychic).immunity) // not grounded: priority still lands
    }
    // Guided spec G2/G3/G4 (coordinator 2026-12-27): switch loops, a super-effective answer to every top foe, one-move fixes.

    private val ownerMembers by lazy { brain.membersOf(ImproveOwnerTeamTest.ownerTeam) }

    @Test fun answerGaps_onlyFoesNoMemberHitsSuperEffectivelyOrTwoHkos() {
        val model = switchInModel(brain)
        val gaps = answerGaps(brain, ownerMembers)
        gaps.forEach { println("  [top $topN] gap: ${answerGapLine(it)}") }
        val gapIds = gaps.map { it.foe.id }.toSet()
        brain.threats.forEach { foe ->
            val answered = ownerMembers.any { m -> m.moves.any { mv -> moveAnswer(model, m, foe, mv) != null } }
            assertEquals(foe.id, !answered, foe.id in gapIds)
        }
        gaps.forEach { g ->
            assertTrue(answerGapLine(g), answerGapLine(g).startsWith("No super-effective hit on ${g.foe.name}"))
            g.would.forEach { t -> assertTrue("$t hits ${g.foe.id} super effectively", g.foe.takes[ALL_TYPES.indexOf(t)] > 1.0) }
        }
        // A member that answers a gap foe closes that gap.
        val g = gaps.firstOrNull() ?: return
        val fixer = MetaBrainFixture.usualSets.values.mapNotNull(brain::member).firstOrNull { teamAnswer(model, listOf(it), g.foe) != null }
        assertNotNull("someone answers ${g.foe.id}", fixer)
        assertTrue(answerGaps(brain, ownerMembers + fixer!!).none { it.foe.id == g.foe.id })
    }

    @Test fun switchLoops_areSafeBothWaysAndCoverEachOthersWeakness() {
        val report = switchInModel(brain).report(ownerMembers, brain.switches.threats)
        val loops = switchLoops(report)
        loops.forEach { println("  [top $topN] ${switchLoopLine(it)}: ${switchLoopDetail(data, it)}") }
        loops.forEach { l ->
            assertTrue(l.a.slot != l.b.slot)
            // Each leg: an attack that 2HKOs one member, with the other as a fully safe switch-in.
            assertEquals(l.a.slot, l.intoA.threatened.slot)
            assertEquals(l.b.slot, l.intoB.threatened.slot)
            assertTrue(l.intoA.pivots.any { it.member.slot == l.b.slot && it.safety == SwitchSafety.SAFE })
            assertTrue(l.intoB.pivots.any { it.member.slot == l.a.slot && it.safety == SwitchSafety.SAFE })
            // Each side covers a weakness of the other.
            assertTrue(hitsWeakness(l.intoA.threat.member, l.intoA.attack, l.a) && hitsWeakness(l.intoB.threat.member, l.intoB.attack, l.b))
        }
        assertTrue(brain.switches.loopCount(ownerMembers) in 0..SWITCH_LOOP_CAP)
        // A team of one Pokémon has no loop.
        assertEquals(0, brain.switches.loopCount(ownerMembers.take(1)))
    }

    @Test fun answerMoveOptions_keepKeyMovesAndProtectAndAnswerTheNamedFoe() {
        val team = ImproveOwnerTeamTest.ownerTeam
        val final = brain.score(team)
        val frozen = setOf(0)
        val before = answerGaps(brain, ownerMembers)
        val options = answerMoveOptions(brain, team, final, frozen)
        options.forEach { println("  [top $topN] move fix: ${it.who}: ${it.from} → ${it.to}, ${it.reason} (${"%+.1f".format(it.gain)})") }
        assertTrue(options.size <= ANSWER_MOVE_OPTIONS)
        options.forEach { c ->
            assertFalse("never a frozen slot", c.slot in frozen)
            assertTrue(c.reason, c.gain >= -OPTION_SLACK)
            assertTrue(c.reason, c.reason.startsWith("Adds a hit on "))
            val s = team[c.slot]
            val next = c.apply(s)
            val m = brain.member(s)!!
            val place = s.moves.indices.single { s.moves[it] != next.moves[it] }
            assertFalse("${c.from} is a key move", keyMove(data, m, s, place))
            assertFalse("Protect kept", "protect" in s.moves && "protect" !in next.moves)
            val after = brain.membersOf(team.toMutableList().also { it[c.slot] = next })
            val foe = before.first { c.reason.startsWith("Adds a hit on ${it.foe.name}:") }
            assertTrue("${foe.foe.id} answered after ${c.to}", answerGaps(brain, after).none { it.foe.id == foe.foe.id })
        }
    }

    @Test fun checkGaps_hitGapsKeepKeyMoves() {
        val team = ImproveOwnerTeamTest.ownerTeam
        val gaps = checkGaps(brain, team, budgetMs = 60_000L).gaps.filter { it.key.startsWith("hit:") }
        gaps.forEach { g -> println("  [top $topN] check gap: ${g.title} · ${g.why}"); g.fixes.forEach { println("    ${it.line} (${"%+.1f".format(it.gain)}) ${it.why}") } }
        gaps.forEach { g ->
            assertTrue(g.title, g.title.startsWith("No super-effective hit on "))
            g.fixes.filter { it.kind == FixKind.MOVE }.forEach { f ->
                val s = team[f.change.slot]
                val next = f.change.apply(s)
                val place = s.moves.indices.single { s.moves[it] != next.moves[it] }
                assertFalse("${f.line} drops a key move", keyMove(data, brain.member(s)!!, s, place))
                assertTrue(f.line, f.gain >= -OPTION_SLACK)
                // Polish 0.47.1 P3: Improve's rules: its answer place, no second attack of a type, a calc-backed answer (accuracy counted).
                val m = ownerMembers.first { it.slot == s }
                val mv = data.movesById.getValue(next.moves[place]!!)
                assertEquals(f.line, answerPlace(brain, ownerMembers, s, m), place)
                assertFalse("${f.line} repeats a type", repeatsType(data, m, s, place, mv))
                assertNotNull("${f.line} answers the foe", g.key.removePrefix("hit:").let { id -> brain.threats.first { it.id == id } }.let { moveAnswer(switchInModel(brain), m, it, mv) })
            }
        }
    }

    @Test fun guided_lanesFollowThePlanAndKeepTheStone() {
        val g = GuidedBuild(brain)
        val anchorSlot = g.anchorSlot("cameruptmega")!!
        assertEquals("cameruptite", anchorSlot.item)
        val team = (listOf(anchorSlot) + List(5) { TeamSlot() })
        val anchor = brain.member(anchorSlot)!!
        val picks = GuidedLane.entries.filter { it != GuidedLane.FILL }.associateWith { g.picks(team, it) }
        picks.values.flatten().forEach { p ->
            val s = p.candidate.slot
            val id = s.speciesId!!
            assertFalse("$id is Mega-only without its stone", id.endsWith("mega") && s.item !in brain.megaStones)
            p.reasons.forEach { assertFalse(it.text, isChecklistReason(it.text)) }
        }
        // Switch-ins take a threatening Water or Ground attack for at most 35% or are immune.
        picks.getValue(GuidedLane.SWITCH_IN).forEach { p -> assertTrue(p.reasons.toString(), p.reasons.any { it.text.startsWith("Switches into ") }) }
        // A redirector pulls single-target moves only: a spread move it can't pull is said as a warning, never as covered.
        val spreads = g.weakSpots(anchor).flatMap { it.hits }.filter { it.spread }.map { "${it.threat.member.name}'s ${it.attack.name}" }
        picks.getValue(GuidedLane.PULL_AWAY).forEach { p ->
            val draw = p.reasons.first { it.text.startsWith("Draws ") }.text
            spreads.forEach { assertFalse("$draw pulls a spread move", draw.contains(it)) }
        }
        assertEquals(SpeedPlan.TRICK_ROOM, guidedPlan(anchor))
        picks.getValue(GuidedLane.SPEED).forEach { p -> assertTrue(brain.member(p.candidate.slot)!!.roles.contains(Role.TRICK_ROOM)) }
        picks.values.flatten().forEach { p -> assertFalse("no Tailwind on a Trick Room plan", brain.member(p.candidate.slot)!!.roles.contains(Role.TAILWIND)) }
        // Owner 2026-12-27: no fast attacker against its own Trick Room (Jolly Gyarados first). A fast pick says why and ranks below every fit.
        (picks + (GuidedLane.FILL to g.picks(team, GuidedLane.FILL))).forEach { (lane, ps) ->
            val misfit = ps.map { guidedSpeedMisfit(brain.member(it.candidate.slot)!!, SpeedPlan.TRICK_ROOM) }
            assertEquals("$lane: fitting picks first ${ps.map { it.candidate.slot.speciesId to it.candidate.slot.nature }}", misfit.sortedBy { it }, misfit)
            ps.zip(misfit).filter { it.second }.forEach { (p, _) -> assertTrue(p.reasons.toString(), p.reasons.any { it.text == "Fast: for after Trick Room ends" }) }
        }
    }

}

/** Every VGC sanity rule against the Top 50 (owner 2026-12-27: "against the whole top 50 meta"). */
class VgcSanityTop50Test : VgcSanityTest() {
    override val topN: Int = 50

}
