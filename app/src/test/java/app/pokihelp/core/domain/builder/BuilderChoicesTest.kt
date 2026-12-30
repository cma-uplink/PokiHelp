package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Block
import app.pokihelp.core.data.BlockKind
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.SlotLocks
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.brain.BrainFixtures
import app.pokihelp.core.domain.brain.BrainFixtures.mon
import app.pokihelp.core.domain.brain.BrainFixtures.six
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.MetaBrainFixture
import app.pokihelp.core.domain.brain.NEVER_SUGGESTED
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.isChecklistReason
import app.pokihelp.core.domain.brain.switchInModel
import app.pokihelp.core.domain.builder.ChoiceFixtures.all
import app.pokihelp.core.domain.builder.ChoiceFixtures.brain
import app.pokihelp.core.domain.builder.ChoiceFixtures.camerupt
import app.pokihelp.core.domain.builder.ChoiceFixtures.choose
import app.pokihelp.core.domain.builder.ChoiceFixtures.meganium
import app.pokihelp.core.domain.builder.ChoiceFixtures.pinsir
import app.pokihelp.core.domain.builder.ChoiceFixtures.print
import app.pokihelp.core.domain.builder.ChoiceFixtures.request
import app.pokihelp.core.domain.builder.ChoiceFixtures.shown
import app.pokihelp.core.domain.displayName
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CancellationException

/** The three-part choice: a best pick, alternatives of other kinds, both sides told in battle terms (one builder, Task 2). */
class BuilderChoicesTest {
    private val rock by lazy { choose(request(pinsir, problem = BuilderProblem.Type("Rock"))) }
    private val plain by lazy { choose(request(pinsir)) }
    private val fire by lazy { choose(request(camerupt)) }

    /** What every choice must keep, whatever the team. */
    private fun sound(c: BuilderChoice, r: BuilderRequest, b: DefaultTeamBrain = brain) {
        val ids = c.all().map { it.speciesId }
        assertEquals("one place per Pokémon", ids.size, ids.toSet().size)
        for (p in c.all()) {
            val who = p.speciesId
            assertTrue("$who has a good line", p.good.isNotEmpty())
            (p.good + p.catches).forEach { assertFalse("$who: a type count: ${it.text}", isChecklistReason(it.text)); assertFalse("$who shorthand: ${it.text}", Regex("""KOs?\b|psychicterrain""") in it.text) }
            assertFalse("$who: ${p.good.first().text}", p.good.first().text.startsWith("Also"))
            (p.betterAt + p.worseAt).forEach { assertFalse(it, "up to nothing" in it) }
            assertTrue("$who runs no Hyper Beam", p.owned || p.set.moves.none { it in NEVER_SUGGESTED })
            // Each fact once: one line per foe beaten, one per attack taken.
            val foes = p.good.mapNotNull { Regex("^Beats ([^:,]+)").find(it.text)?.groupValues?.get(1) }
            assertEquals("$who beats each foe once: ${p.good.map { it.text }}", foes.size, foes.toSet().size)
            val taken = p.good.mapNotNull { Regex("^(?:Takes|Also takes) (.+?)(?: \\(|:)").find(it.text)?.groupValues?.get(1) }
            assertEquals("$who takes each attack once: ${p.good.map { it.text }}", taken.size, taken.toSet().size)
            foes.forEach { f -> assertFalse("$who: $f told twice", p.good.any { f in it.text && "and hits back" in it.text }) }
            if (p.gain < -0.05) assertTrue("$who says its cost", p.catches.isNotEmpty())
            assertEquals("$who is on the team", p.set, p.slots[p.place])
            r.slots.forEachIndexed { i, s -> if (i != p.place) assertEquals("$who changes nobody else", s, p.slots[i]) }
            val items = p.slots.mapNotNull { it.item }
            assertEquals("$who: one of each item", items.size, items.toSet().size)
            assertTrue("$who: one Mega", b.membersOf(p.slots).count { it.isMega } <= 1)
            assertEquals("$who: the gain is the real score", b.score(p.slots).total - b.score(r.slots).total, p.gain, 1e-6)
        }
        c.best?.let { assertNull(it.betterWhen); assertTrue(it.betterAt.isEmpty() && it.worseAt.isEmpty()) }
        for (p in c.alsoGood) {
            assertTrue("${p.speciesId} says when it is better", p.betterWhen!!.isNotBlank())
            // Its own lines never contradict the comparison, and a mirror match sets nobody apart.
            val lost = p.worseAt.firstOrNull { it.startsWith("Does not beat ") }.orEmpty().substringBefore(", which")
            p.good.mapNotNull { Regex("^Beats ([^:,]+)").find(it.text)?.groupValues?.get(1) }.forEach { f -> assertFalse("${p.speciesId}: $f beaten and not: $lost", f in lost) }
            for (l in p.betterAt + p.worseAt) if (", which" in l) {
                val named = l.substringBefore(", which").removePrefix("Beats ").removePrefix("Does not beat ").split(", ", " and ")
                for (id in listOf(c.best!!.speciesId, p.speciesId)) assertFalse(l, displayName(b.data, id) in named)
            }
            assertTrue("${p.speciesId} is compared", p.betterAt.isNotEmpty() || p.worseAt.isNotEmpty())
        }
        val whens = c.shown().mapNotNull { it.betterWhen }
        assertEquals("each alternative has its own case: $whens", whens.size, whens.toSet().size)
        whens.forEach { assertFalse(it, Regex("and \\d+ more") in it) }
        if (c.all().size < BuilderChoice.SHOWN) assertNotNull("a short list says why", c.shortBecause)
    }

    @Test fun pinsirAgainstRockShowsSwampertAndOtherKinds() {
        print("Mega Pinsir, Rock", rock)
        sound(rock, request(pinsir))
        assertTrue("Swampert first or among three: ${rock.shown().map { it.speciesId }}", rock.shown().any { it.speciesId == "swampert" })
        // The third kind was the plain Staraptor, which players only bring as its Mega (2026-12-30).
        assertTrue("other kinds: ${rock.shown().map { it.kind }}", rock.shown().map { it.kind }.toSet().size >= 2)
        for (c in listOf(rock, plain, fire)) assertTrue("weak and played by nobody: ${c.shown().map { it.speciesId }}",
            c.shown().all { p -> brain.usageRank(p.speciesId) != null || brain.data.speciesById.getValue(p.speciesId).baseStats.total >= 500 })
        val swampert = rock.all().first { it.speciesId == "swampert" }
        assertEquals(HelpKind.SAFE, swampert.kind)
        assertTrue(swampert.good.toString(), swampert.good.any { "Rock" in it.text })
        assertTrue("the kept moves stay", rock.all().all { it.slots[0] == pinsir })
    }

    @Test fun pinsirWithNoProblemNamedReadsItsOwnWeakSpots() {
        print("Mega Pinsir", plain)
        sound(plain, request(pinsir))
        assertTrue(plain.shown().map { it.kind }.toSet().size >= 3)
        assertTrue("nobody asks for Slow Start: ${plain.shown().map { it.speciesId }}", (plain.shown() + rock.shown()).none { it.set.ability == "slowstart" })
    }

    @Test fun cameruptGetsItsKnownPartners() {
        print("Mega Camerupt", fire)
        val water = choose(request(camerupt, problem = BuilderProblem.Type("Water")))
        print("Mega Camerupt, Water", water)
        sound(fire, request(camerupt))
        val data = brain.data
        fun known(p: BuilderPick) = p.speciesId in setOf("pelipper", "dragonite", "decidueyehisui") || "Grass" in data.speciesById.getValue(p.speciesId).types
        assertTrue("${fire.shown().map { it.speciesId }}", fire.shown().any(::known))
        assertTrue("${water.shown().map { it.speciesId }}", water.shown().any(::known))
    }

    @Test fun theMeganiumTeamKeepsItsSetterAndScreens() {
        val r = BuilderRequest(BuilderTask.BETTER, meganium)
        val c = choose(r)
        print("Meganium team", c)
        val poison = choose(r.copy(problem = BuilderProblem.Type("Poison")))
        print("Meganium team, Poison", poison)
        assertTrue("with nothing to solve the best pick costs no points: ${c.best!!.gain}", c.best!!.gain >= -0.05)
        for (x in listOf(c, poison)) {
            sound(x, r)
            for (p in x.all()) {
                val moves = p.slots.flatMap { it.moves }
                assertTrue("Trick Room stays", "trickroom" in moves)
                assertTrue("a screen stays", "reflect" in moves)
                assertEquals("the main Pokémon stays", meganium[0], p.slots[0])
                assertTrue("Farigiraf stays", p.slots.any { it.speciesId == "farigiraf" })
            }
        }
    }

    @Test fun theKindsMeanWhatTheySay() {
        val b = brain
        val main = b.member(pinsir)!!
        val garchomp = b.switches.threats.first { it.member.id == "garchomp" }
        val slide = garchomp.attacks.first { it.id == "rockslide" }
        val focus = Focus("", "Rock", listOf(Danger(garchomp, slide, "Rock", main, switchInModel(b).hit(garchomp.member, main, slide))))
        val reader = HelpReader(b, listOf(main), main, focus, SpeedPlan.NONE)
        fun kind(s: TeamSlot) = reader.read(b.member(s)!!).let { r -> println("${s.speciesId}: ${r.kind} ${r.help} ${r.ways.map { it.line }}"); r }
        // Neutral to Rock, survives it and knocks Garchomp out.
        val inteleon = kind(mon("inteleon", "hydropump", "icebeam", "protect", "darkpulse", item = "expertbelt", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "torrent"))
        assertEquals(HelpKind.HITS_BACK, inteleon.kind)
        // Weak to Rock, but first and it wins.
        val frail = kind(mon("froslass", "blizzard", "icebeam", "shadowball", "protect", item = "focussash", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32)))
        assertEquals(HelpKind.THREATENS, frail.kind)
        // Wide Guard, on a Pokémon that neither takes it well nor beats Garchomp.
        val wide = kind(mon("pelipper", "wideguard", "protect", "roost", "tailwind", item = "sitrusberry"))
        assertEquals(HelpKind.BLOCKS, wide.kind)
        assertTrue(wide.ways.any { "Wide Guard blocks" in it.line })
        val cat = kind(mon("incineroar", "fakeout", "partingshot", "protect", "flareblitz", item = "sitrusberry", ability = "intimidate"))
        assertEquals(HelpKind.BLOCKS, cat.kind)
        assertTrue(cat.ways.any { "Intimidate" in it.line && "drops from" in it.line })
    }

    @Test fun aWinIsOneAPlayerCanCountOn() {
        val b = brain
        val main = b.member(pinsir)!!
        val reader = HelpReader(b, listOf(main), main, Focus("", null, emptyList()), SpeedPlan.NONE)
        fun wins(s: TeamSlot) = b.member(s)!!.let { m -> b.threats.mapNotNull { reader.win(m, it) } }.onEach { println("${s.speciesId}: ${it.foe.name}: ${it.text}") }
        // Hyper Beam costs the next turn: Hyper Voice is what it wins with.
        val sylveon = wins(mon("sylveon", "hypervoice", "hyperbeam", "protect", "quickattack", item = "fairyfeather", nature = Nature.MODEST, sp = Stats(32, 0, 0, 32, 2, 0), ability = "pixilate"))
        assertTrue(sylveon.isNotEmpty() && sylveon.none { it.move.id == "hyperbeam" })
        // Steel Beam costs half its HP, so it is never used twice; a 90% move may miss once in two, not more.
        val heatran = wins(mon("heatran", "steelbeam", "overheat", "earthpower", "protect", item = "shucaberry", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "flashfire"))
        assertTrue(heatran.isNotEmpty() && heatran.none { it.move.id == "steelbeam" && it.uses > 1 })
        val charizard = wins(mon("charizard", "hurricane", "heatwave", "protect", "airslash", item = "lifeorb", nature = Nature.TIMID, sp = Stats(2, 0, 0, 32, 0, 32), ability = "blaze"))
        assertTrue(charizard.none { it.move.id == "hurricane" && it.uses > 1 })
        // Slow Start halves its Attack and Speed for five turns: fewer and slower wins than without it.
        val slow = wins(mon("regigigas", "doubleedge", "highhorsepower", "icepunch", "protect", item = "lifeorb", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32), ability = "slowstart"))
        val free = wins(mon("regigigas", "doubleedge", "highhorsepower", "icepunch", "protect", item = "lifeorb", nature = Nature.ADAMANT, sp = Stats(2, 32, 0, 0, 0, 32), ability = "innerfocus"))
        assertTrue("${slow.size} against ${free.size}", slow.size < free.size && slow.none { it.uses == 1 } && free.any { it.uses == 1 })
    }

    @Test fun costLinesAreWrittenOut() {
        assertEquals("a knock-out in one hit with Dark Pulse, Golisopod can't knock it out", plainKo("a OHKO with Dark Pulse, Golisopod can't KO it"))
    }

    @Test fun noPickCountsOnABlockedMove() {
        val lele = MetaBrainFixture.usualSets.getValue("indeedeef")
        val r = request(pinsir, lele)
        val c = choose(r)
        print("Pinsir beside Psychic Terrain", c)
        sound(c, r)
        for (p in c.all()) p.good.forEach { l ->
            assertFalse("${p.speciesId}: ${l.text}", l.text.startsWith("Fake Out"))
            for (id in p.set.moves.filterNotNull()) {
                val mv = brain.data.movesById.getValue(id)
                if (mv.priority > 0 && mv.category != "Status") assertFalse("${p.speciesId}: ${l.text}", "${mv.name} knocks" in l.text)
            }
        }
    }

    @Test fun notForMeBringsTheNextOne() {
        val gone = rock.best!!.speciesId
        val b = DefaultTeamBrain(brain.context.copy(blocks = setOf(Block(BlockKind.POKEMON, gone, "t1")), teamId = "t1"), brain.duels, brain.pairCache)
        val next = choose(request(pinsir, problem = BuilderProblem.Type("Rock")), b = b)
        assertTrue(next.all().none { it.speciesId == gone })
        assertNotNull(next.best)
        assertTrue("as many as before", next.all().size >= minOf(rock.all().size, BuilderChoice.SHOWN) - 1)
        val run = choose(request(pinsir, problem = BuilderProblem.Type("Rock")).copy(exclude = setOf(gone)))
        assertTrue(run.all().none { it.speciesId == gone })
    }

    @Test fun onlyTheirOwnPokemon() {
        val owned = listOf("swampert", "archaludon", "rillaboom").map { OwnedEntry(it) }
        val b = MetaBrainFixture.newBrain(owned)
        val r = request(pinsir, problem = BuilderProblem.Type("Rock")).copy(ownedOnly = true)
        val c = choose(r, b = b)
        print("own only", c)
        assertTrue(c.all().isNotEmpty() && c.all().all { it.owned && it.speciesId in owned.map { o -> o.speciesId } })
        assertTrue(c.shortBecause!!, "own Pokémon" in c.shortBecause!!)
        assertNotNull(choose(r).shortBecause) // nothing marked as owned: said, never an empty page
    }

    @Test fun locksAndLimitsHold() {
        val b = brain
        val locked = meganium.map { it.copy(locks = SlotLocks(pokemon = true)) }
        val none = choose(BuilderRequest(BuilderTask.BETTER, locked))
        assertNull(none.best)
        assertNotNull(none.shortBecause)
        val sets = choose(BuilderRequest(BuilderTask.BETTER, meganium, limit = ChangeLimit.SETS))
        assertNull(sets.best)
        // Only Heatran may go.
        val one = meganium.mapIndexed { i, s -> if (i == 4) s else s.copy(keep = setOf(0)) }
        val c = choose(BuilderRequest(BuilderTask.BETTER, one))
        assertTrue(c.all().all { it.place == 4 })
        val setter = choose(BuilderRequest(BuilderTask.BETTER, meganium), 3)
        assertNull(setter.best)
        assertTrue(setter.shortBecause!!, "only Trick Room setter" in setter.shortBecause!!)
        assertTrue(b.member(meganium[3])!!.roles.isNotEmpty())
    }

    @Test fun singlesOffersNoPartnerOnlyHelp() {
        val b = BrainFixtures.brain(doubles = false)
        val r = BuilderRequest(BuilderTask.AROUND, six(pinsir), problem = BuilderProblem.Type("Rock"))
        val c = choose(r, b = b)
        print("Singles without usage", c)
        assertNotNull(c.best)
        for (p in c.all()) (p.good + p.catches).forEach { l -> listOf("Wide Guard", "Follow Me", "Rage Powder", "Fake Out", "hits both", "both of you").forEach { assertFalse(l.text, it in l.text) } }
    }

    @Test fun offlineDoublesStillAnswers() {
        val c = choose(request(pinsir), b = BrainFixtures.brain())
        print("Doubles without usage", c)
        assertNotNull(c.best)
        assertTrue(c.alsoGood.isNotEmpty())
    }

    @Test fun aFoeAStyleAndALostMatchAreProblemsToo() {
        val foe = choose(request(pinsir, problem = BuilderProblem.Foe("incineroar")))
        print("against Incineroar", foe)
        assertTrue(foe.title, "Incineroar" in foe.title)
        val room = choose(request(pinsir, problem = BuilderProblem.Style(BuilderStyle.TRICK_ROOM)))
        print("against Trick Room", room)
        val lost = choose(request(pinsir, problem = BuilderProblem.LostMatch(listOf("garchomp", "whimsicott", "kingambit").map { BuilderProblem.Foe(it) })))
        print("lost match", lost)
        listOf(foe, room, lost).forEach { assertNotNull(it.best); sound(it, request(pinsir)) }
    }

    /** A slow phone that used up its time on the first look still offers several ways to help, not one answer. */
    @Test fun outOfTimeStillGivesAChoice() {
        for (type in listOf("Rock", "Fire")) {
            val c = builderChoose(brain, request(pinsir, problem = BuilderProblem.Type(type)), null, 0L) {}
            val picks = listOfNotNull(c.best) + c.alsoGood
            assertTrue("$type: ${picks.map { it.speciesId }}", picks.size >= 4)
            assertTrue("$type: ${picks.map { it.kind }}", picks.map { it.kind }.distinct().size >= 2)
        }
    }

    /** Every set that is offered can be played as it is: four moves, also where the team's rules took one out (a second Fake Out). */
    @Test fun everyOfferedSetHasFourMoves() {
        val team = MetaBrainFixture.usualTeam("dragonite", "garchomp", "sneasler", "heatran", "incineroar", "archaludon")
        val c = builderChoose(brain, BuilderRequest(BuilderTask.FIX, team, problem = BuilderProblem.Type("Ice")), null, 600_000L) {}
        val picks = listOfNotNull(c.best) + c.alsoGood
        assertTrue("${picks.map { it.speciesId }}", picks.size >= 4)
        for (p in picks) assertTrue("${p.speciesId}: ${p.set.moves}", p.set.moves.none { it == null })
    }

    @Test fun cancelStopsIt() {
        var n = 0
        assertThrows(CancellationException::class.java) { builderChoose(brain, request(pinsir)) { if (++n > 3) throw CancellationException() } }
    }
}
