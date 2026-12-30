package app.pokihelp.feature.dex

import app.pokihelp.RealData
import app.pokihelp.core.data.Abilities
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.speed.Order
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CompareLogicTest {
    private val data = RealData.data
    private fun sp(id: String) = data.speciesById.getValue(id)

    @Test fun statDiffsGarchompVsDragonite() { // 108/130/95/80/85/102 vs 91/134/95/100/100/80, both 600
        val d = statDiffs(sp("garchomp"), sp("dragonite"))
        assertEquals(Stat.entries + listOf(null), d.map { it.stat })
        val hp = d.first { it.stat == Stat.HP }
        assertEquals(17, hp.diff); assertEquals(CompareSide.A, hp.winner)
        val atk = d.first { it.stat == Stat.ATK }
        assertEquals(-4, atk.diff); assertEquals(CompareSide.B, atk.winner)
        assertNull(d.first { it.stat == Stat.DEF }.winner) // 95 each
        val total = d.last()
        assertEquals(600, total.a); assertEquals(600, total.b); assertNull(total.winner)
    }

    @Test fun speedBenchmarksAndWhoMovesFirst() {
        val s = speedCompare(sp("garchomp"), sp("dragonite")) // 122/154/169 vs 100/132/145
        assertEquals(listOf("0 SP", "32 SP", "Max"), s.lines.map { it.label })
        assertEquals(listOf(122, 154, 169), s.lines.map { it.a })
        assertEquals(listOf(100, 132, 145), s.lines.map { it.b })
        assertTrue(s.lines.all { it.order == Order.FIRST })
        assertEquals(SpeedSummary.DEPENDS, s.summary) // 0 SP Garchomp (122) is slower than max Dragonite (145)
        assertEquals("Garchomp moves first", speedLineVerdict(s.lines[0], "Garchomp", "Dragonite"))
    }

    @Test fun speedSummaryAlwaysWhenSlowestBeatsFastest() {
        assertEquals(SpeedSummary.A_ALWAYS, speedCompare(sp("garchomp"), sp("snorlax")).summary) // 122 > Snorlax max 90
        val swapped = speedCompare(sp("snorlax"), sp("garchomp"))
        assertEquals(SpeedSummary.B_ALWAYS, swapped.summary)
        assertTrue(swapped.lines.all { it.order == Order.LAST })
        assertEquals("Garchomp moves first", speedLineVerdict(swapped.lines[2], "Snorlax", "Garchomp"))
        assertEquals("Garchomp is faster in every build.", speedSummaryText(swapped.summary, "Snorlax", "Garchomp"))
    }

    @Test fun slowestBuildTieIsNotAlways() { // -Speed Dragonite (0 SP) is 90, max Snorlax is 90
        assertEquals(SpeedSummary.DEPENDS, speedCompare(sp("dragonite"), sp("snorlax")).summary)
        assertEquals(SpeedSummary.DEPENDS, speedCompare(sp("snorlax"), sp("dragonite")).summary)
    }

    @Test fun abilitiesCountOnlyWhenEveryAbilityDoesIt() {
        val ch = data.typeChart
        assertEquals(0.0, damageTaken(ch, sp("rotomwash"), "Ground"), 0.0) // Levitate only
        assertEquals(1.0, damageTaken(ch, sp("venusaurmega"), "Fire"), 0.0) // ×2 halved by Thick Fat
        assertEquals(0.0, damageTaken(ch, sp("flygon"), "Ground"), 0.0)
        // Bronzong isn't in the Champions data: built here with its real abilities. Only one of them is Levitate.
        val bronzong = sp("rotomwash").copy(id = "bronzong", types = listOf("Steel", "Psychic"), abilities = Abilities("levitate", "heatproof", "heavymetal"))
        assertNull(sureAbilityFactor(bronzong, "Ground"))
        assertEquals(2.0, damageTaken(ch, bronzong, "Ground"), 0.0) // types only: Steel is weak to Ground
        assertEquals("Levitate", sureAbilityName(data, sp("rotomwash"), "Ground"))
        val row = matchupTable(data, sp("rotomwash"), bronzong).rows.first { it.type == "Ground" }
        assertEquals(0.0, row.a, 0.0); assertEquals("Levitate", row.aAbility); assertNull(row.bAbility)
        // The Pokémon page uses the same rule.
        assertTrue("Ground" in matchupGroups(ch, sp("rotomwash")).first { it.first == 0.0 }.second)
    }

    @Test fun everyCountedMultiplierHasAGroup() = data.species.forEach { s ->
        app.pokihelp.core.domain.ALL_TYPES.forEach { t -> assertTrue("${s.id} $t", damageTaken(data.typeChart, s, t) in app.pokihelp.core.domain.GROUP_ORDER + 1.0) }
    }

    @Test fun mirrorIsAllTies() {
        val s = speedCompare(sp("garchomp"), sp("garchomp"))
        assertTrue(s.lines.all { it.order == Order.TIE })
        assertEquals(SpeedSummary.DEPENDS, s.summary)
        assertEquals("Speed tie", speedLineVerdict(s.lines[1], "Garchomp", "Garchomp"))
        assertTrue(statDiffs(sp("garchomp"), sp("garchomp")).all { it.winner == null && it.diff == 0 })
    }

    @Test fun matchupTableKeepsOnlyRowsThatDiffer() { // Dragon/Ground vs Dragon/Flying
        val t = matchupTable(data, sp("garchomp"), sp("dragonite"))
        val byType = t.rows.associateBy { it.type }
        assertEquals(4.0, byType.getValue("Ice").a, 0.0); assertEquals(4.0, byType.getValue("Ice").b, 0.0)
        assertEquals(0.0, byType.getValue("Electric").a, 0.0); assertEquals(1.0, byType.getValue("Electric").b, 0.0)
        assertEquals(1.0, byType.getValue("Ground").a, 0.0); assertEquals(0.0, byType.getValue("Ground").b, 0.0)
        assertFalse("Normal" in byType) // neutral for both
        assertTrue(t.rows.none { it.a == 1.0 && it.b == 1.0 })
        assertEquals(ALL_TYPES.size, t.rows.size + t.neutral)
    }

    @Test fun matchupRowsReadWorstFirst() { // bigger multiplier first, then the smaller one, then type order
        val t = matchupTable(data, sp("garchomp"), sp("dragonite"))
        assertEquals(
            listOf("Ice", "Dragon", "Fairy", "Rock", "Water", "Fighting", "Poison", "Bug", "Grass", "Electric", "Ground", "Fire"),
            t.rows.map { it.type },
        )
    }

    @Test fun matchupSummaryCountsWeaknessesAndSharedOnes() {
        val s = matchupSummary(matchupTable(data, sp("garchomp"), sp("dragonite")))
        assertEquals(listOf("Ice", "Dragon", "Fairy"), s.shared)
        assertEquals(3, s.aWeak); assertEquals(4, s.bWeak) // Dragonite is also weak to Rock
        assertEquals("Both weak to Ice, Dragon and Fairy", sharedWeaknessText(s))
        val r = matchupSummary(matchupTable(data, sp("rotomwash"), sp("garchomp"))) // Levitate: only Grass hurts Rotom-Wash
        assertEquals("No shared weakness", sharedWeaknessText(r))
    }

    /** The table lists only what tells the two apart; the words under it cover every other type once. */
    @Test fun damageTakenListsDifferencesAndTellsTheRest() {
        val t = matchupTable(data, sp("garchomp"), sp("dragonite"))
        val differ = differingRows(t).map { it.type }
        assertFalse("Ice" in differ); assertTrue("Electric" in differ && "Ground" in differ)
        val words = sameDamageText(t)
        assertTrue(words, words.startsWith("Both take ×4 damage from Ice."))
        assertTrue(words, words.endsWith("Both take normal damage from the other ${t.neutral} types."))
        t.rows.forEach { assertEquals(it.type, it.type !in differ, it.type in words) }
        assertEquals("Both take normal damage from the other type.", sameDamageText(MatchupTable(emptyList(), 1)))
        assertEquals(listOf("", "Ice", "Ice and Fairy", "Ice, Rock and Fairy"), listOf(emptyList(), listOf("Ice"), listOf("Ice", "Fairy"), listOf("Ice", "Rock", "Fairy")).map(::wordList))
    }

    @Test fun cellsSayTheWordForTalkBack() {
        assertEquals("Rotom-Wash: immune to Ground (Levitate)", matchupSpoken("Rotom-Wash", "Ground", 0.0, "Levitate"))
        assertEquals("Garchomp: weak to Ice, 4 times damage", matchupSpoken("Garchomp", "Ice", 4.0, null))
        assertEquals("Garchomp: weak to Dragon, 2 times damage", matchupSpoken("Garchomp", "Dragon", 2.0, null))
        assertEquals("Dragonite: resists Fire, half damage", matchupSpoken("Dragonite", "Fire", 0.5, null))
        assertEquals("Dragonite: resists Grass, quarter damage", matchupSpoken("Dragonite", "Grass", 0.25, null))
        assertEquals("Garchomp: normal damage from Water", matchupSpoken("Garchomp", "Water", 1.0, null))
    }

    @Test fun abilityFootnoteNamesEachCountedAbilityOnce() {
        val t = matchupTable(data, sp("rotomwash"), sp("garchomp"))
        assertEquals("* Counted because every ability it can have does it: Rotom-Wash (Levitate).", abilityFootnote(t, "Rotom-Wash", "Garchomp"))
        assertNull(abilityFootnote(matchupTable(data, sp("garchomp"), sp("dragonite")), "Garchomp", "Dragonite"))
        val both = matchupTable(data, sp("rotomwash"), sp("flygon"))
        assertEquals("* Counted because every ability it can have does it: Rotom-Wash (Levitate), Flygon (Levitate).", abilityFootnote(both, "Rotom-Wash", "Flygon"))
    }

    @Test fun matchupWords() {
        assertEquals("×4" to "Weak", matchupWord(4.0))
        assertEquals("×½" to "Resists", matchupWord(0.5))
        assertEquals("×0" to "Immune", matchupWord(0.0))
        assertEquals("×1" to "Neutral", matchupWord(1.0))
        assertEquals("×0.125" to "Resists", matchupWord(0.125)) // never throws
        assertEquals("×1.25" to "Weak", matchupWord(1.25))
    }

    /** The same Pokémon as the Dex lists; one that is not in Champions yet is compared from its own page. */
    @Test fun rosterIsTheDexWithoutTheExcluded() {
        val r = compareRoster(data, exclude = "garchomp").map { it.id }
        assertFalse("garchomp" in r)
        assertTrue("aegislashblade" in r) // its two forms can stand side by side
        assertTrue("garchompmega" in r) // Megas stay
        assertFalse("darkraimega" in r)
        assertTrue("dragonite" in r)
        assertEquals(r.size + 1, compareRoster(data).size)
        assertEquals(dexRows(data, DexFilters(showForms = true)).species.map { it.id }.toSet(), compareRoster(data).map { it.id }.toSet())
    }
}
