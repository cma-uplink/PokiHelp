package app.pokihelp.feature.dex

import app.pokihelp.core.domain.displayName
import app.pokihelp.RealData
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.data.Stats
import app.pokihelp.core.designsystem.components.BarSegmentKind
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.MetaFixtures.tournament
import app.pokihelp.core.data.meta.MetaFixtures.tournamentFile
import app.pokihelp.core.data.meta.MetaFixtures.usageFile
import app.pokihelp.core.data.meta.LegalIds
import app.pokihelp.core.data.meta.MetaFixtures
import app.pokihelp.core.data.meta.BATTLE_DATA_NAME
import app.pokihelp.core.data.meta.BATTLE_DATA_SITE
import app.pokihelp.core.data.meta.Share
import app.pokihelp.core.data.meta.ShownUsage
import app.pokihelp.core.data.meta.topSet
import app.pokihelp.core.data.meta.SpreadShare
import app.pokihelp.core.data.meta.TourTeam
import app.pokihelp.feature.meta.trendPoints
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class DetailLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun formGroups() {
        val chomp = listOf("garchomp", "garchompmega", "garchompmegaz")
        assertEquals(chomp, formGroup(data, sp("garchomp")).map { it.id })
        assertEquals(chomp, formGroup(data, sp("garchompmega")).map { it.id })
        assertEquals(listOf("charizard", "charizardmegax", "charizardmegay"), formGroup(data, sp("charizard")).map { it.id })
        assertEquals(listOf("darkraimega"), formGroup(data, sp("darkraimega")).map { it.id }) // base Darkrai isn't in the data
        assertEquals(listOf("rotomwash"), formGroup(data, sp("rotomwash")).map { it.id })
        assertEquals(listOf("meowsticf"), formGroup(data, sp("meowsticf")).map { it.id }) // Megas hang off the default forme only
        assertEquals(listOf("aegislashblade"), formGroup(data, sp("aegislashblade")).map { it.id })
    }

    @Test fun namesAndLabels() {
        assertEquals("Garchomp", displayName(sp("garchomp")))
        assertEquals("Mega Garchomp", displayName(sp("garchompmega")))
        assertEquals("Mega Charizard X", displayName(sp("charizardmegax")))
        assertEquals("Base", formLabel(sp("garchomp")))
        assertEquals("Mega", formLabel(sp("garchompmega")))
        assertEquals("Mega Z", formLabel(sp("garchompmegaz")))
        assertEquals("#0445", dexNumber(445))
    }

    @Test fun statRowsMatchTheHandoffAndMocks() {
        val zero = statRows(sp("garchomp"), Stats.ZERO, null, null, 32)
        assertEquals(listOf(183, 150, 115, 100, 105, 122), zero.map { it.value })
        assertEquals(zero.map { it.value }, zero.map { it.zeroSp })
        assertEquals(listOf(108, 130, 95, 80, 85, 102), zero.map { it.base })
        val atk = statRows(sp("garchomp"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 200, 150, 130, 182), atk) // detail-stats mock: "Atk 150 → 200"
        val mega = statRows(sp("garchompmega"), Stats(0, 32, 0, 0, 0, 0), Stat.ATK, null, 32).first { it.stat == Stat.ATK }
        assertEquals(StatRow(Stat.ATK, 244, 190, 170, 222), mega) // detail-mega-shiny mock: "Atk 190 → 244"
    }

    @Test fun natureEdits() {
        assertEquals(Nature.ADAMANT, natureOf(Stat.ATK, Stat.SPA))
        assertNull(natureOf(Stat.ATK, null))
    }

    @Test fun matchupsKeepAllFiveGroups() {
        val g = matchupGroups(data.typeChart, sp("garchomp"))
        assertEquals(listOf(4.0, 2.0, 0.5, 0.25, 0.0), g.map { it.first })
        assertEquals(listOf("Ice"), g[0].second)
        assertEquals(listOf("Dragon", "Fairy"), g[1].second)
        assertEquals(listOf("Fire", "Poison", "Rock"), g[2].second)
        assertTrue(g[3].second.isEmpty())
        assertEquals(listOf("Electric"), g[4].second)
    }

    @Test fun movesSortAndFilter() {
        val moves = learnsetMoves(data, sp("garchomp"))
        assertEquals(sp("garchomp").learnset.size, moves.size)
        val damaging = moves.count { it.category != "Status" }
        assertTrue(moves.take(damaging).none { it.category == "Status" }) // status moves come last
        assertEquals("Draco Meteor", moves.first().name) // strongest STAB move first
        assertEquals(
            setOf("outrage", "dragonrush", "dragonclaw", "breakingswipe", "dragontail", "scaleshot"),
            filterMoves(moves, "Dragon", setOf("Physical")).map { it.id }.toSet(),
        )
        assertEquals(moves, filterMoves(moves, null, emptySet()))
        assertTrue(learnsetMoves(data, sp("zygardemega")).isEmpty())
    }

    @Test fun abilitiesAndMegaNotes() {
        assertEquals(
            listOf("Sand Veil", "Rough Skin"),
            abilityRows(data, sp("garchomp")).map { it.name },
        )
        val group = formGroup(data, sp("garchomp"))
        // Each Mega form's name and its fixed ability (the editor's line is drawn from these), none on a Mega's own page.
        val notes = megaNotes(data, group, sp("garchomp"))
        assertEquals(listOf("Mega Garchomp" to "Sand Force", "Mega Garchomp Z" to "Levitate"), notes.map { it.form to it.ability.name })
        assertTrue(megaNotes(data, group, sp("garchompmega")).isEmpty())
        // One Mega: the editor's own line. Several: each names its form, so the two never read alike. The lead is the plain part.
        assertEquals(listOf("After Mega Evolving: Sand Force" to "After Mega Evolving: ".length), megaAbilityLines(notes.take(1)))
        assertEquals(listOf("Mega Garchomp: Sand Force" to "Mega Garchomp: ".length, "Mega Garchomp Z: Levitate" to "Mega Garchomp Z: ".length), megaAbilityLines(notes))
        assertTrue(megaAbilityLines(emptyList()).isEmpty())
        assertEquals(AbilitySlot.HIDDEN, abilitySlot(sp("garchomp"), "roughskin"))
        assertNull(abilitySlot(sp("garchomp"), "levitate"))
        assertEquals(
            listOf("sharpedo" to AbilitySlot.FIRST, "garchomp" to AbilitySlot.HIDDEN),
            abilityHolders(data, "roughskin").map { it.first.id to it.second },
        )
    }

    @Test fun repeatedAbilityListedOnce() {
        assertEquals(listOf("levitate"), abilityIds(Abilities(slot0 = "levitate", hidden = "levitate")))
        assertEquals(listOf("a", "b", "c"), abilityIds(Abilities(slot0 = "a", slot1 = "b", hidden = "c")))
    }

    @Test fun learnersSkipMegasAndBattleFormes() {
        val ids = moveLearners(data, "earthquake").map { it.id }
        assertTrue("garchomp" in ids)
        assertFalse("garchompmega" in ids)
        assertFalse("charizardmegax" in ids)
        assertFalse("aegislashblade" in ids) // battle-only forme
        assertTrue("charizard" in ids)
    }

    private val chompUsage = mon(
        "garchomp", 3, 0.187, prevUsage = 0.16, items = listOf(Share("lifeorb", 0.6), Share("", 0.1), Share("notanitem", 0.05)),
        abilities = listOf(Share("roughskin", 0.9)), moves = listOf(Share("dragonclaw", 0.9), Share("earthquake", 0.8)),
        spreads = listOf(SpreadShare("Jolly:2/32/0/0/0/32", 0.5)),
    ).copy(lead = 0.05, trend = listOf(null, 0.12, 0.187), teammates = listOf(Share("incineroar", 0.4), Share("notapokemon", 0.2)))
    private val usage = usageFile(doubles = format(chompUsage, mon("sneasler", 1, 0.41)).copy(regulation = "Reg M-C", months = listOf("2026-09", "2026-10", "2026-11")))

    @Test fun usageViewMapsTheRealFileToNames() {
        val u = usageView(DetailMeta(true, usage, null), sp("garchomp"), data)!!
        assertEquals("Doubles", u.formatName)
        assertEquals("Usage from Reg M-C. Pokémon new in Reg M-D have no numbers yet.", u.regulationNote)
        val e = u.entry!!
        assertEquals(3, e.rank)
        assertEquals(listOf("Life Orb", "No item"), e.items.map { it.label }) // unknown ids are skipped
        assertEquals(listOf("Rough Skin"), e.abilities.map { it.label })
        assertEquals(listOf("Dragon Claw", "Earthquake"), e.moves.map { it.label })
        assertEquals(listOf("Jolly · 2 HP / 32 Atk / 32 Spe"), e.spreads.map { it.label })
        assertEquals(listOf("Incineroar"), e.teammates.map { it.label })
        assertEquals("Rank 3 on the ladder · last month 16.0% · lead share 5.0%", usageSummary(e))
        assertEquals(listOf(0.12, 0.187), trendPoints(e.trend))
    }

    /** A regulation removed an item the old usage file still names: shown by its recorded name and marked, never put on a set. */
    @Test fun usageViewNamesAnItemARegulationRemoved() {
        val regs = MetaFixtures.regulationFile().let { f ->
            f.copy(names = mapOf("oldorb" to "Old Orb"), regulations = f.regulations.map { it.copy(removed = LegalIds(items = listOf("oldorb"))) })
        }
        val m = chompUsage.copy(items = listOf(Share("oldorb", 0.7)) + chompUsage.items)
        val e = usageView(DetailMeta(true, usageFile(doubles = format(m)), null, regs), sp("garchomp"), data)!!.entry!!
        assertEquals(listOf("Old Orb (removed)", "Life Orb", "No item"), e.items.map { it.label }) // ids unknown everywhere are still skipped
        assertEquals("lifeorb", topSet(m, data)!!.item)
    }

    @Test fun usageViewSaysWhenThePokemonOrFormatHasNoNumbers() {
        val u = usageView(DetailMeta(true, usage, null), sp("gardevoir"), data)!!
        assertNull(u.entry) // the page shows "No usage data yet"
        assertNull(usageView(DetailMeta(false, usage, null), sp("garchomp"), data)) // no Singles numbers in this file
        assertNull(usageView(DetailMeta(true, null, null), sp("garchomp"), data))
    }

    @Test fun theDetailPageHasFourTabs() =
        assertEquals(listOf("Stats", "Usage", "Matchups", "Moves"), DetailTab.entries.map { it.label })

    @Test fun unrankedWhileLiveSaysSoUnderTheLiveCredit() {
        val liveFormat = format(mon("rillaboom", 1, 0.0, null), mon("sneasler", 2, 0.0, null)).copy(rankOnly = true)
        val meta = DetailMeta(true, usage, null, null, ShownUsage(liveFormat, live = true, updated = "2026-12-22"))
        val v = usageView(meta, sp("gardevoir"), data)!! // the live fixture does not list it
        assertEquals(BATTLE_DATA_NAME, v.label); assertEquals(BATTLE_DATA_SITE, v.url)
        assertNull(v.entry); assertTrue(v.notInLiveList)
    }

    @Test fun smogonStillShowsWhenNothingIsLive() {
        val v = usageView(DetailMeta(true, usage, null, null, null), sp("garchomp"), data)!!
        assertFalse(v.notInLiveList); assertEquals("Smogon", v.label)
    }

    @Test fun spreadWords() {
        assertEquals("Adamant · 2 HP / 32 Atk / 32 Spe", spreadText("Adamant:2/32/0/0/0/32"))
        assertEquals("Serious · no SP", spreadText("Hardy:0/0/0/0/0/0")) // Champions has no Hardy
        assertEquals("broken", spreadText("broken"))
    }

    @Test fun tournamentUseCountsMegasByTheirStone() {
        val stoneSlot = TeamSlot("garchomp", item = "garchompite")
        val plain = TeamSlot("garchomp", item = "lifeorb")
        val file = tournamentFile(tournaments = listOf(
            tournament("a", 100, teams = listOf(TourTeam(2, 5, 1, 0, listOf(stoneSlot)), TourTeam(1, 6, 0, 0, listOf(TeamSlot("sneasler"))))),
            tournament("b", 50, teams = listOf(TourTeam(1, 6, 0, 0, listOf(plain)))),
        ))
        val base = tourPresence(file, sp("garchomp"))!!
        assertEquals(TourPresence(2, 3, 2, listOf("1st · Cup b", "2nd · Cup a")), base) // every Garchomp slot, Mega or not
        val mega = tourPresence(file, sp("garchompmega"))!!
        assertEquals(TourPresence(1, 3, 1, listOf("2nd · Cup a")), mega)
        assertNull(tourPresence(null, sp("garchomp")))
    }

    @Test fun aTabRequestAppliesOnceTheLastTapWinsAndItExpires() {
        DetailTabRequest.request("garchomp", DetailTab.USAGE, now = 0)
        assertNull(DetailTabRequest.take("sneasler", now = 10))           // another page leaves it alone
        assertEquals(DetailTab.USAGE, DetailTabRequest.take("garchomp", now = 20))
        assertNull(DetailTabRequest.take("garchomp", now = 30))           // once only
        DetailTabRequest.request("garchomp", DetailTab.USAGE, now = 0)
        DetailTabRequest.request("sneasler", DetailTab.USAGE, now = 5)    // last tap wins
        assertNull(DetailTabRequest.take("garchomp", now = 10))
        assertEquals(DetailTab.USAGE, DetailTabRequest.take("sneasler", now = 10))
        DetailTabRequest.request("garchomp", DetailTab.USAGE, now = 0)    // a dropped tap...
        assertNull(DetailTabRequest.take("garchomp", now = DetailTabRequest.TAB_REQUEST_TTL_MS + 1)) // ...never applies later
    }

    @Test fun buildDetailWiresItTogether() {
        val s = buildDetail(DetailInputs("garchompmega"), data, DetailMeta(true, usage, null), setOf("garchomp"), setOf("garchompmega"))
        assertEquals("Mega Garchomp", s.name)
        assertEquals("garchomp", s.rootId)
        assertTrue(s.favorite) // favourites are stored by the base form
        assertTrue(s.canOpenInCalc)
        assertNull(s.usage!!.entry) // the file has numbers for base Garchomp only
        assertEquals(700, s.bst)
        assertEquals(66, s.spLeft)
        assertEquals("garchompmega", s.inputs.openedId)
        assertEquals(s.moves.size, s.shownMoves.size)
        assertTrue("Dragon" in s.moveTypes && "Ice" !in s.moveTypes)
    }

    /** Kinds narrow the Type/Category list; the kind chips count within that list, not the whole learnset. */
    @Test fun buildDetailFiltersKindsWithinTypeAndCategory() {
        val inputs = DetailInputs("sylveon", categories = setOf("Special"), kinds = setOf(MoveKind.SOUND))
        val s = buildDetail(inputs, data, DetailMeta(true, usage, null), emptySet(), emptySet())
        val special = s.moves.filter { it.category == "Special" }
        assertTrue(s.shownMoves.isNotEmpty())
        assertTrue(s.shownMoves.all { MoveKind.SOUND.matches(it) && it.category == "Special" })
        assertEquals(special.count(MoveKind.SOUND::matches), s.shownMoves.size)
        assertEquals(kindChips(special, inputs.kinds, doubles = true), s.kindChips)
        // Counted from the Special list: a Status sound move (if any) is not in the Sound chip's count.
        assertEquals(special.count(MoveKind.SOUND::matches), s.kindChips.first { it.first == MoveKind.SOUND }.second)
    }

    @Test fun braveLowersSpeedAndNaughtyLowersSpDef() {
        val g = sp("garchomp") // base 102 Spe, 85 SpD; 122 and 105 at Lv 50, no SP, neutral
        val brave = statRows(g, Stats.ZERO, Nature.BRAVE.plus, Nature.BRAVE.minus, 32).associateBy { it.stat }
        val naughty = statRows(g, Stats.ZERO, Nature.NAUGHTY.plus, Nature.NAUGHTY.minus, 32).associateBy { it.stat }
        assertEquals(109, brave.getValue(Stat.SPE).value) // 122 * 90 / 100
        assertEquals(122, naughty.getValue(Stat.SPE).value)
        assertEquals(105, brave.getValue(Stat.SPD).value)
        assertEquals(94, naughty.getValue(Stat.SPD).value) // 105 * 90 / 100
        assertEquals(165, brave.getValue(Stat.ATK).value) // 150 * 110 / 100, both natures
        assertEquals(165, naughty.getValue(Stat.ATK).value)
        // The lowered stat keeps its neutral reference, so the bar can show what the nature took away.
        assertEquals(122, brave.getValue(Stat.SPE).withSp)
        assertEquals(listOf(BarSegmentKind.BASE, BarSegmentKind.NATURE_DOWN), brave.getValue(Stat.SPE).segments().map { it.kind })
        assertEquals(listOf(BarSegmentKind.BASE, BarSegmentKind.NATURE_UP, BarSegmentKind.NATURE_DOWN), statLegendKinds(brave.values.toList()))
    }
}
