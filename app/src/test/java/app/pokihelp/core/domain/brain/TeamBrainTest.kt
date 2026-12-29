package app.pokihelp.core.domain.brain

import org.junit.Assert.assertFalse
import java.io.File
import app.pokihelp.core.data.meta.BrainThreats
import app.pokihelp.core.data.OwnedBuild
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.BrainFixtures.brain
import app.pokihelp.core.domain.brain.BrainFixtures.data
import app.pokihelp.core.domain.brain.BrainFixtures.fresh
import app.pokihelp.core.domain.brain.BrainFixtures.meta
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.BrainFixtures.sun
import app.pokihelp.feature.teams.Matchup
import app.pokihelp.feature.teams.teamRoster
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

class TeamBrainTest {
    private val b = brain()
    private fun item(list: List<CheckItem>, k: CheckKind) = list.first { it.kind == k }

    @Test fun factoryMakesTheRealBrain() {
        assertTrue(BrainFactory.create(BrainContext(data, true, emptyList(), meta)) is DefaultTeamBrain)
    }

    @Test fun checklistOnTheSunSample() {
        val c = b.checklist(sun)
        assertEquals(CheckKind.entries.toList(), c.map { it.kind })
        assertEquals(CheckStatus.DONE, item(c, CheckKind.FAKE_OUT).status)
        assertEquals("Fake Out: Incineroar", item(c, CheckKind.FAKE_OUT).text)
        assertEquals(CheckStatus.DONE, item(c, CheckKind.SPEED_CONTROL).status)
        assertEquals(CheckStatus.DONE, item(c, CheckKind.PROTECT).status)
        assertEquals(CheckStatus.MISSING, item(c, CheckKind.REDIRECTION).status)
        c.filter { it.status == CheckStatus.DONE }.forEach { assertEquals(emptyList<Fix>(), it.fixes) }
        c.forEach { assertTrue(it.fixes.size <= 3); it.fixes.forEach { f -> assertTrue(f.reason.text.isNotBlank()) } }
        item(c, CheckKind.WEAK_SPOTS).fixes.forEach { assertTrue(it is Fix.OpenWeakness) }
        item(c, CheckKind.THREATS).fixes.forEach { assertTrue(it is Fix.OpenCounters) }
        // A full team: Pokémon fixes are swaps.
        c.flatMap { it.fixes }.filterIsInstance<Fix.AddPokemon>().forEach { assertNotNull(it.replaceSlot) }
    }

    @Test fun checklistOnALoneGarchompUsesEmptySlotsAndMoves() {
        val c = b.checklist(six(mon("garchomp", "earthquake", "dragonclaw")))
        val fake = item(c, CheckKind.FAKE_OUT)
        assertEquals(CheckStatus.MISSING, fake.status)
        val add = fake.fixes.filterIsInstance<Fix.AddPokemon>()
        assertTrue(add.isNotEmpty())
        add.forEach { assertNull(it.replaceSlot); assertTrue(Role.FAKE_OUT in b.member(it.suggestion.candidate.slot)!!.roles) }
        val protect = item(c, CheckKind.PROTECT)
        assertEquals(CheckStatus.MISSING, protect.status)
        assertEquals(Fix.AddMove(0, "protect", 2, protect.fixes.single().reason), protect.fixes.single())
        assertEquals(CheckStatus.MISSING, item(c, CheckKind.SPEED_CONTROL).status)
        assertEquals("No speed control", item(c, CheckKind.SPEED_CONTROL).text)
    }

    @Test fun checklistPartlyStates() {
        val team = six(mon("incineroar", "flareblitz", "knockoff"), mon("gyarados", "waterfall", ability = "moxie"), mon("raichu", "thunderbolt", ability = "lightningrod"))
        val c = b.checklist(team)
        val fake = item(c, CheckKind.FAKE_OUT)
        assertEquals(CheckStatus.PARTIAL, fake.status)
        assertEquals("Incineroar learns Fake Out but doesn't run it", fake.text)
        val move = fake.fixes.first() as Fix.AddMove
        assertEquals(0, move.slot)
        assertEquals(FAKE_OUT, move.moveId)
        assertEquals(2, move.replaceIndex) // the first free move slot
        val intim = item(c, CheckKind.INTIMIDATE)
        assertEquals(CheckStatus.PARTIAL, intim.status)
        assertTrue(intim.fixes.filterIsInstance<Fix.SetAbility>().any { it.abilityId == INTIMIDATE })
        assertEquals(CheckStatus.PARTIAL, item(c, CheckKind.REDIRECTION).status)
    }

    @Test fun singlesHidesTheDoublesOnlyKinds() {
        val c = brain(doubles = false).checklist(sun)
        assertEquals(CheckKind.entries - setOf(CheckKind.FAKE_OUT, CheckKind.REDIRECTION, CheckKind.SPREAD), c.map { it.kind })
        assertTrue(brain(withMeta = false).checklist(sun).none { it.kind == CheckKind.THREATS })
    }

    @Test fun fillGapsListsOwnedFirstWithReasonsAndSkipsTheTeamsSpecies() {
        val owned = listOf(OwnedEntry("rotomwash"), OwnedEntry("snorlax"), OwnedEntry("garchomp"), OwnedEntry("rotomheat"))
        val g = BrainFixtures.fresh(owned = owned).fillGaps(six(mon("incineroar", "flareblitz"), mon("kingambit", "kowtowcleave"), mon("rotom", "thunderbolt")), limit = 3)
        assertEquals(4, g.ownedCount)
        assertTrue(g.owned.all { it.candidate.owned } && g.notOwned.none { it.candidate.owned })
        assertTrue("Species Clause: no Rotom form", (g.owned + g.notOwned).none { data.speciesById.getValue(it.candidate.speciesId).num == 479 })
        assertEquals(listOf("garchomp", "snorlax"), g.owned.map { it.candidate.speciesId }.sorted())
        assertEquals(3, g.notOwned.size)
        (g.owned + g.notOwned).forEach { assertTrue(it.reasons.size in 1..3) }
        assertEquals(g.owned.sortedByDescending { it.gain }, g.owned)
        assertTrue(b.fillGaps(sun).let { it.owned.isEmpty() && it.notOwned.isEmpty() })
    }

    @Test fun aGroundWeakTeamIsOfferedAGroundAnswer() {
        val owned = listOf(OwnedEntry("rotomwash"), OwnedEntry("snorlax"), OwnedEntry("machamp"), OwnedEntry("vaporeon"))
        // One Ground-weak member: a team already far past the type-balance floor gains nothing from one fix (spec 5.4 clamp).
        val team = six(mon("incineroar", "fakeout", "flareblitz", "knockoff", "protect", ability = "intimidate"))
        val gaps = BrainFixtures.fresh(owned = owned).fillGaps(team)
        // Type balance is gentler now (TYPE_POINTS), so one weak member no longer outweighs the rest: the answer is offered, not first.
        assertTrue(gaps.owned.any { b.member(it.candidate.slot)!!.takesFrom("Ground") == 0.0 })
    }

    @Test fun roleFilterKeepsOnlyThatRole() {
        val g = b.fillGaps(six(mon("garchomp", "earthquake")), Role.TAILWIND, 3)
        (g.owned + g.notOwned).forEach { assertTrue("tailwind" in it.candidate.slot.moves) }
        assertEquals(3, g.notOwned.size)
    }

    @Test fun theMemberCacheStaysCapped() {
        val fresh = fresh()
        // Distinct slots: every HP/Atk SP pair of a Garchomp build.
        val slots = (0..32).flatMap { hp -> (0..32).map { atk -> mon("garchomp", "earthquake", sp = Stats(hp, atk, 0, 0, 0, 0)) } }
        assertTrue(slots.size > MEMBER_CACHE)
        slots.forEach { fresh.member(it) }
        assertEquals(MEMBER_CACHE, fresh.cachedMembers())
        assertTrue(fresh.member(slots.last()) === fresh.member(slots.last())) // recent entries stay cached
    }

    @Test fun aFullTeamsResisterGainIsForTheMostExposedMember() {
        // Sun resists Fire; nobody is weak, so "most exposed" is the highest multiplier, earliest slot, not simply slot 0.
        listOf("Fire", "Ground").forEach { type ->
            val w = b.weakness(sun, type)
            val out = w.members.maxWith(compareBy<MemberExposure> { it.multiplier }.thenByDescending { it.slot }).slot
            val before = b.score(sun).total
            w.fixes.resisters.forEach { r ->
                val after = b.score(sun.toMutableList().also { it[out] = r.candidate.slot }).total
                assertEquals("$type ${r.candidate.speciesId}", after - before, r.gain, 1e-6)
            }
        }
    }

    @Test fun weaknessFillsEveryFixKind() {
        val team = six(mon("incineroar", "fakeout", "flareblitz", ability = "intimidate", item = "sitrusberry"), mon("kingambit", "kowtowcleave", "suckerpunch"), mon("rotomwash", "hydropump", "thunderbolt"), mon("charizard", "heatwave", "airslash"))
        val w = b.weakness(team, "Ground")
        assertEquals("Ground", w.teamWeakTypes.first { it == "Ground" })
        val rotom = w.members.first { it.slot == 2 }
        assertEquals(0.0, rotom.multiplier, 0.0)
        assertEquals("Levitate", rotom.byAbility)
        assertNull(w.members.first { it.slot == 3 }.byAbility) // Flying: immune by type
        assertTrue(w.threats.isNotEmpty())
        w.threats.forEach { u -> assertEquals(listOf(0, 1), u.hits.map { it.slot }) }
        val worst = w.threats.map { u -> u.hits.maxOf { it.maxPercent } }
        assertEquals(worst.sortedDescending(), worst)
        assertTrue(w.fixes.resisters.isNotEmpty())
        w.fixes.resisters.forEach { assertTrue(b.member(it.candidate.slot)!!.takesFrom("Ground") <= 0.5) }
        // The first reason says what the resister does to Ground, before → after.
        (w.fixes.resisters + w.fixes.swaps.map { it.incoming }).forEach { val r = it.reasons.first().text; assertTrue(r, r.startsWith("Ground: ") && " → " in r) }
        assertEquals(listOf(0, 1), w.fixes.berries.map { it.first })
        assertTrue(w.fixes.berries.all { it.second.itemId == "shucaberry" })
        assertTrue(w.fixes.moves.isNotEmpty())
        assertEquals(2, w.fixes.swaps.size)
        w.fixes.swaps.forEach { assertTrue(it.outSlot in listOf(0, 1) && b.member(it.incoming.candidate.slot)!!.takesFrom("Ground") <= 0.5) }
        // Sitrus counted in the exact verdict: the same hit without the berry is never harder to survive.
        val bare = b.weakness(team.toMutableList().also { it[0] = it[0].copy(item = null) }, "Ground")
        assertEquals(w.threats.size, bare.threats.size)
        // Shuca is free; a held Shuca Berry is never offered again.
        val held = b.weakness(team.toMutableList().also { it[1] = it[1].copy(item = "shucaberry") }, "Ground")
        assertTrue(held.fixes.berries.isEmpty())
    }

    @Test fun berryReasonsCountWeaknessesInTheRightNumber() {
        assertEquals("1 Rock weakness", typeWeaknesses(1, "Rock"))
        assertEquals("3 Rock weaknesses", typeWeaknesses(3, "Rock"))
    }

    @Test fun weaknessAbilityFixAndChosenTypeAlwaysListed() {
        val w = b.weakness(six(mon("snorlax", "bodyslam", ability = "immunity"), mon("garchomp", "earthquake")), "Fire")
        assertTrue("Fire" in w.teamWeakTypes)
        assertTrue(w.fixes.toString(), w.fixes.abilities.any { it.slot == 0 && it.abilityId == "thickfat" })
        val even = b.weakness(six(mon("garchomp", "earthquake")), "Normal")
        assertTrue("Normal" in even.teamWeakTypes)
    }

    @Test fun bringFourPicksSubsetsAndLeads() {
        assertEquals(15, combinations((0..5).toList(), PICK_DOUBLES).size)
        assertEquals(20, combinations((0..5).toList(), PICK_SINGLES).size)
        val p = b.bringFour(sun, meta[1].slots)
        assertEquals(4, p.bring.size)
        assertTrue(p.lead.size == 2 && p.bring.containsAll(p.lead))
        assertEquals(p.bring - p.lead.toSet(), p.back)
        assertEquals(2, p.alternatives.size)
        assertTrue(p.alternatives.all { it.value <= p.value })
        assertEquals(p, b.bringFour(sun, meta[1].slots))
        assertEquals(6, p.answers.size)
        p.answers.forEach { a ->
            if (a.bestSlot != null) assertTrue(a.bestSlot in p.bring && a.outcome != Matchup.LOSES) else assertEquals(Matchup.LOSES, a.outcome)
        }
        assertTrue(p.answers.any { it.bestSlot != null })
        // Coach keys (2026-12-27): "bring:<id>" alone, or "bring:<id>:job" and "bring:<id>:<n>" for its job and duel lines.
        p.bring.forEach { i -> val id = sun[i].speciesId; assertTrue(p.reasons.any { (it.key == "bring:$id" || it.key.startsWith("bring:$id:")) && it.text.startsWith("Bring ") }) }
        assertTrue(p.reasons.any { it.key.startsWith("lead:") && it.text.startsWith("Lead ") })
        (sun.indices - p.bring.toSet()).forEach { i -> assertTrue(p.reasons.any { it.key == "leave:${sun[i].speciesId}" }) }
        val singles = brain(doubles = false).bringFour(sun, meta[1].slots)
        assertEquals(3, singles.bring.size)
        assertEquals(1, singles.lead.size)
    }

    @Test fun bringFourTakesACompactOpponentListAndFillsBuilds() {
        val p = b.bringFour(sun, listOf(TeamSlot("garchomp"), TeamSlot("pelipper")))
        assertEquals(listOf(0, 1), p.answers.map { it.opponent })
        val gaps = b.bringFour(sun, listOf(TeamSlot(), TeamSlot("garchomp")))
        assertEquals(listOf(1), gaps.answers.map { it.opponent })
        assertEquals(BrainFixtures.meta[0].slots.first { it.speciesId == "garchomp" }, BattlePlanner(b).opponentSlot(TeamSlot("garchomp")))
        assertTrue(BattlePlanner(b).opponentSlot(TeamSlot("snorlax")).moves.any { it != null })
    }

    @Test fun metaCheckJudgesEverySampleTeam() {
        val m = b.metaCheck(sun)
        assertEquals(meta.indices.toList(), m.map { it.index })
        m.forEach { mm ->
            val expected = when { mm.value >= 0.70 -> MatchVerdict.GOOD; mm.value >= 0.45 -> MatchVerdict.EVEN; else -> MatchVerdict.BAD }
            assertEquals(expected, mm.verdict)
            assertTrue(mm.reasons.isNotEmpty())
            assertEquals(4, mm.plan.bring.size)
        }
    }

    /**
     * Review: Meta check rated a team Even under two green lines while its Battle plan showed every foe beaten. Both use the same
     * plan; the verdict also counts foes with only one answer and members of the four that lose to 3 or more of theirs, and the
     * card (2 lines) never said so. A verdict below Good now leads with what holds it back.
     */
    @Test fun aMetaCheckBelowGoodLeadsWithWhatHoldsItBack() {
        val m = b.metaCheck(BrainFixtures.reviewTeam1)
        val held = m.filter { it.verdict != MatchVerdict.GOOD }
        assertTrue(held.isNotEmpty())
        held.forEach { assertTrue(it.reasons.map { r -> r.text }.toString(), it.reasons.first().tone != Tone.GOOD) }
        assertTrue(m.flatMap { it.reasons }.any { it.tone == Tone.WARN && it.text.endsWith(" to 3 or more of theirs") })
    }

    @Test fun strongPicksAreNotOwnedAndExplained() {
        val picks = BrainFixtures.fresh(owned = listOf(OwnedEntry("garchomp"))).strongPicks(10)
        assertEquals(10, picks.size)
        assertTrue(picks.none { it.candidate.owned || it.candidate.speciesId == "garchomp" })
        assertTrue(picks.all { it.reasons.size in 1..3 })
        assertEquals(picks.sortedByDescending { it.gain }, picks)
    }

    @Test fun bestSixKeepsTheClausesAndIsDeterministic() {
        val owned = listOf("rotom", "rotomwash", "rotomheat", "incineroar", "garchomp", "whimsicott", "sinistcha", "kingambit", "dragonite").map { OwnedEntry(it) } +
            OwnedEntry("charizard", listOf(OwnedBuild("y", "Mega Y", mon("charizard", "heatwave", "solarbeam", "protect", item = "charizarditey")))) +
            OwnedEntry("tyranitar", listOf(OwnedBuild("t", "Mega", mon("tyranitar", "rockslide", "knockoff", "protect", item = "tyranitarite"))))
        val brain = BrainFixtures.fresh(owned = owned)
        // Time enough that a busy machine never cuts a search short: how far a cut search got shows in its reason lines.
        val calm = BestSixOptions(budgetMs = 30_000)
        val best = brain.bestSix(calm)
        assertEquals(6, best.slots.size)
        val nums = best.slots.map { data.speciesById.getValue(it.speciesId!!).num }
        assertEquals(nums.distinct(), nums)
        val stones = data.species.mapNotNullTo(HashSet()) { it.megaItem }
        assertTrue(best.slots.count { it.item in stones } <= 1)
        val items = best.slots.mapNotNull { it.item }
        assertEquals(items.distinct(), items)
        assertEquals(0, best.notOwnedCount)
        assertNotNull(best.score.grade)
        assertEquals((0..5).toList(), best.members.map { it.slotIndex })
        best.members.forEach { assertTrue(it.reasons.size in 1..3) }
        // Members compare by identity and each brain builds its own, so the worst matchup is compared by what it says.
        fun plain(t: BestTeam): BestTeam = t.copy(evaluated = 0, worst = null, alternatives = t.alternatives.map(::plain))
        fun worst(t: BestTeam) = (listOf(t) + t.alternatives).map { x -> x.worst?.let { w -> listOf(w.foe.id, w.rank, w.beatenBy.map { it.id }, w.losesTo.map { it.id }, w.trouble) } }
        val again = BrainFixtures.fresh(owned = owned).bestSix(calm)
        assertEquals(plain(best), plain(again))
        assertEquals(worst(best), worst(again))
        val keep = brain.bestSix(BestSixOptions(mustInclude = setOf("sinistcha"), exclude = setOf("garchomp")))
        assertTrue(keep.slots.any { it.speciesId == "sinistcha" } && keep.slots.none { it.speciesId == "garchomp" })
    }

    /** Review: Best 6 gave an owned Incineroar only Fake Out, Flare Blitz and Parting Shot: Knock Off was dropped as not learnable, and nothing took its place. */
    @Test fun bestSixFillsTheMoveAnOwnedBuildLostToCleaning() {
        val build = mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", item = "sitrusberry", ability = "intimidate")
        val best = fresh(owned = listOf(OwnedEntry("incineroar", listOf(OwnedBuild("b", "", build))))).bestSix(BestSixOptions(mustInclude = setOf("incineroar")))
        val pick = best.members.single { it.candidate.speciesId == "incineroar" }
        val moves = pick.candidate.slot.moves
        assertEquals(listOf("fakeout", "flareblitz", "partingshot"), moves.filterIndexed { i, _ -> i != 2 })
        val added = moves[2]
        assertTrue("$moves", added != null && added != "knockoff" && added in data.speciesById.getValue("incineroar").learnset)
        assertTrue(pick.candidate.slot == best.slots[pick.slotIndex])
    }

    @Test fun bestSixFillsFromAllPokemonWhenFewAreOwned() {
        val best = BrainFixtures.fresh(owned = listOf(OwnedEntry("incineroar"), OwnedEntry("garchomp"))).bestSix()
        assertEquals(4, best.notOwnedCount)
        assertEquals(2, best.members.count { it.candidate.owned })
        val empty = BrainFixtures.fresh().bestSix(BestSixOptions(ownedOnly = false))
        assertEquals(6, empty.notOwnedCount)
    }

    @Test fun bestSixCancelsThroughCheckCancelAndReportsProgress() {
        var calls = 0
        assertThrows(CancellationException::class.java) {
            BrainFixtures.fresh(owned = listOf(OwnedEntry("incineroar"))).bestSix(checkCancel = { if (++calls > 20) throw CancellationException("stop") })
        }
        val progress = mutableListOf<Float>()
        BrainFixtures.fresh(owned = listOf(OwnedEntry("incineroar"))).bestSix(onProgress = { progress += it })
        assertEquals(progress.sorted(), progress)
        assertEquals(1f, progress.last())
    }

    @Test fun bestSixWithEveryPokemonOwnedFinishesInBudget() {
        val owned = teamRoster(data).map { OwnedEntry(it.id) }
        val brain = BrainFixtures.fresh(owned = owned)
        brain.membersOf(brain.ownedPool.map { it.candidate.slot }) // the budget starts after the pool's duels are worked out
        val start = System.nanoTime()
        val best = brain.bestSix()
        val ms = (System.nanoTime() - start) / 1_000_000
        assertTrue("took $ms ms", ms <= BestSixOptions().budgetMs + 1000) // wall clock: slack for slow CI runners; still proves the budget stops the search
        assertEquals(6, best.slots.count { it.speciesId != null })
        assertTrue(best.evaluated > 0)
    }

    @Test fun theBrainHasNoUsageInput() {
        // BrainContext is all a brain sees: the sample's usage numbers (ladderUsage, brought, winRate) cannot reach it.
        val fields = BrainContext::class.java.declaredFields.map { it.name.lowercase() }
        assertTrue(fields.none { "winrate" in it || "brought" in it || "ladderusage" in it })
        assertEquals(listOf("usagefor"), fields.filter { "usage" in it }) // the one usage input: SlotUsage from Battle Data or Smogon, never the sample's numbers
        val a = BrainFixtures.fresh()
        val c = BrainFixtures.fresh()
        assertEquals(a.score(sun), c.score(sun))
        assertEquals(a.checklist(sun), c.checklist(sun))
        assertEquals(a.strongPicks(5), c.strongPicks(5))
    }

    @Test fun brainThreatsAndLabelsComeFromTheContext() {
        val t = BrainThreats(listOf(mon("garchomp", "earthquake", "dragonclaw")), "Smogon top 12", "Smogon · Reg M-D · Nov 2026", false)
        val b = DefaultTeamBrain(BrainContext(data, false, emptyList(), BrainFixtures.meta, threats = t))
        assertEquals(listOf("garchomp"), b.threats.map { it.id })
        val a = b.buildFor(six(mon("weavile", "iceshard")), 0)
        assertEquals(listOf("Threats: Smogon · Reg M-D · Nov 2026"), a.sources)
        assertTrue((a.moves.flatMap { it.reasons } + a.natureReasons + a.spReasons).none { "(Sample)" in it.text || "sample threat" in it.text }) }

    @Test fun noHardCodedSampleInBrainText() { fun src(f: String) = File("src/main/java/app/pokihelp/core/domain/brain/$f").readText()
        for (f in listOf("BuildAdvisor.kt", "ItemAdvisor.kt", "Checklist.kt", "DefaultTeamBrain.kt")) { assertFalse(f, "(Sample)" in src(f)); assertFalse(f, "sample threat" in src(f)) } }
}
