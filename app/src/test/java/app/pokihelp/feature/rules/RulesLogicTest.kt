package app.pokihelp.feature.rules

import app.pokihelp.RealData
import app.pokihelp.core.data.Rules
import app.pokihelp.core.data.meta.MetaFixtures.format
import app.pokihelp.core.data.meta.MetaFixtures.mon
import app.pokihelp.core.data.meta.Share
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RulesLogicTest {
    private val data = RealData.data
    private val file by lazy { parseRules(File("src/main/assets/$RULES_ASSET").readText(Charsets.UTF_8)) }

    @Test fun theFileParsesWithAboutTwentyRules() {
        assertTrue(file.checked.matches(Regex("""\d{4}-\d{2}-\d{2}""")))
        assertTrue("${file.rules.size} rules", file.rules.size in 20..30)
        assertEquals(file.rules.size, file.rules.map { it.id }.toSet().size)
    }

    @Test fun everyRuleHasATitleAndABody() = file.rules.forEach { r ->
        assertTrue(r.id, r.title.isNotBlank()); assertTrue(r.id, r.body.isNotBlank())
        assertTrue("${r.id}: title fits one line", r.title.length <= 24)
    }

    /** Spec 13: the guide covers the plan's topics. */
    @Test fun thePlannedTopicsAreThere() {
        val ids = file.rules.map { it.id }.toSet()
        listOf(
            "spread-moves", "protect", "fake-out", "intimidate", "tailwind", "trick-room", "weather", "terrain", "screens", "priority",
            "critical-hits", "burn", "paralysis", "sleep", "helping-hand", "redirection", "mega-evolution", "item-clause", "stat-stages",
            "choice-items", "assault-vest", "focus-sash", "stat-points",
        ).forEach { assertTrue(it, it in ids) }
    }

    /** A number where Champions may differ from the main games is only written with a source; any digit in a body counts. */
    @Test fun rulesWithNumbersHaveASource() = file.rules.forEach { r ->
        val digits = fillRuleText(r.body, Rules(0, 0, 0)).replace("0", "").any { it.isDigit() } // placeholders filled with 0 don't count
        if (digits || r.numbers.isNotEmpty()) assertTrue("${r.id} has numbers but no source", r.sources.isNotEmpty())
        r.numbers.forEach { n -> assertTrue("${r.id}: $n is not in the body", n in r.body) }
        r.sources.forEach { assertTrue("${r.id}: $it", it.startsWith("https://")) }
    }

    @Test fun theChampionsStatusNumbersAreSourced() {
        val byId = file.rules.associateBy { it.id }
        assertTrue("12.5%" in byId.getValue("paralysis").numbers)
        assertTrue("1 in 3" in byId.getValue("sleep").numbers)
        assertTrue("25%" in byId.getValue("freeze").numbers)
        listOf("paralysis", "sleep", "freeze").forEach { assertTrue(it, byId.getValue(it).sources.any { u -> "serebii.net" in u }) }
    }

    /** SP numbers come from data.rules at runtime, never from the JSON. */
    @Test fun spNumbersAreNeverHardcoded() = file.rules.forEach { r ->
        assertFalse(r.id, Regex("""\b(66|32)\b""").containsMatchIn(r.title + " " + r.body))
        assertFalse("${r.id}: unknown placeholder", Regex("""\{[^}]*}""").containsMatchIn(fillRuleText(r.body, data.rules)))
    }

    @Test fun placeholdersUseDataRules() {
        assertEquals("66 SP, 32 a stat, level 50", fillRuleText("{maxSpTotal} SP, {maxSpPerStat} a stat, level {level}", Rules(50, 32, 66)))
        assertEquals("20 SP, 10 a stat, level 100", fillRuleText("{maxSpTotal} SP, {maxSpPerStat} a stat, level {level}", Rules(100, 10, 20)))
        val sp = file.rules.first { it.id == "stat-points" }.filled(Rules(50, 10, 20))
        assertTrue(sp.body, "20" in sp.body && "10" in sp.body)
        assertTrue(file.rules.first { it.id == "stat-points" }.filled(data.rules).body.contains("${data.rules.maxSpTotal}"))
    }

    @Test fun movesAbilitiesAndItemsExist() = file.rules.forEach { r ->
        r.moves.forEach { assertTrue("${r.id}: move $it", it in data.movesById) }
        r.abilities.forEach { assertTrue("${r.id}: ability $it", it in data.abilitiesById) }
        r.items.forEach { assertTrue("${r.id}: item $it", it in data.itemsById) }
    }

    private val protect = Rule("p", "Protect", "Blocks a move.", moves = listOf("protect", "detect"))
    private fun withProtect(id: String, rank: Int) = mon(id, rank, 0.1, moves = listOf(Share("protect", 0.9), Share("earthquake", 0.5)))

    @Test fun usedByCapsAtSixAndKeepsRankOrder() {
        val f = format(
            withProtect("dragonite", 7), withProtect("garchomp", 1), withProtect("farigiraf", 8), withProtect("incineroar", 2),
            mon("charizard", 3, 0.1, moves = listOf(Share("flamethrower", 0.9))), withProtect("rillaboom", 4), withProtect("kingambit", 5),
            withProtect("sneasler", 6), withProtect("whimsicott", 9),
        )
        val users = usedBy(protect, data, f)
        assertEquals(listOf("garchomp", "incineroar", "rillaboom", "kingambit", "sneasler", "dragonite"), users.map { it.pageId })
        assertEquals(2, usedBy(protect, data, f, max = 2).size)
    }

    @Test fun usedByReadsAbilitiesItemsAndMegas() {
        val f = format(
            mon("charizardmegay", 1, 0.2, base = "charizard", items = listOf(Share("charizarditey", 1.0)), abilities = listOf(Share("drought", 1.0))),
            mon("incineroar", 2, 0.2, abilities = listOf(Share("intimidate", 1.0)), items = listOf(Share("sitrusberry", 1.0))),
            mon("garchomp", 3, 0.2, items = listOf(Share("choicescarf", 1.0))),
        )
        assertEquals(listOf("incineroar"), usedBy(Rule("i", "I", "b", abilities = listOf("intimidate")), data, f).map { it.pageId })
        assertEquals(listOf("garchomp"), usedBy(Rule("c", "C", "b", items = listOf("choicescarf")), data, f).map { it.pageId })
        val megas = usedBy(Rule("m", "M", "b", megas = true), data, f)
        assertEquals(listOf("charizardmegay"), megas.map { it.species.id })
        assertEquals("charizard", megas.single().pageId)
    }

    @Test fun usedByIsEmptyWithoutUsageOrHooks() {
        assertTrue(usedBy(protect, data, null).isEmpty())
        assertTrue(usedBy(Rule("x", "X", "b"), data, format(withProtect("garchomp", 1))).isEmpty())
        assertFalse(Rule("x", "X", "b").hasUsers)
    }

    @Test fun searchMatchesTitleOrBody() {
        val rules = listOf(Rule("a", "Tailwind", "Doubles your side's Speed."), Rule("b", "Trick Room", "Slower Pokémon move first."))
        assertEquals(listOf("a"), searchRules(rules, "tail").map { it.id })
        assertEquals(listOf("b"), searchRules(rules, "SLOWER").map { it.id })
        assertEquals(listOf("a"), searchRules(rules, "speed").map { it.id })
        assertEquals(rules, searchRules(rules, "  "))
        assertTrue(searchRules(rules, "zzz").isEmpty())
        assertEquals(listOf("b"), searchRules(rules, "pokemon").map { it.id }) // accents don't matter
    }

    @Test fun searchFindsTheRealGuideByMoveName() {
        val filled = file.rules.map { it.filled(data.rules) }
        assertTrue(searchRules(filled, "spore", data).any { it.id == "sleep" })
        assertTrue(searchRules(filled, "Drought", data).any { it.id == "weather" })
    }

    @Test fun sourceNamesAreShortHosts() {
        assertEquals("serebii.net", sourceName("https://www.serebii.net/attackdex-champions/protect.shtml"))
        assertEquals("victoryroad.pro", sourceName("https://victoryroad.pro/champions-regulations/"))
        assertEquals("bad", sourceName("bad"))
    }

    @Test fun everyRuleIsUnderOneChipAndEveryChipHasRules() {
        val labels = RuleCategory.entries.map { it.label }
        file.rules.forEach { assertTrue("${it.id}: ${it.category}", it.category in labels) }
        RuleCategory.entries.forEach { c -> assertTrue(c.label, rulesIn(file.rules, c).isNotEmpty()) }
        assertEquals(file.rules, rulesIn(file.rules, null))
        assertEquals(file.rules.size, RuleCategory.entries.sumOf { rulesIn(file.rules, it).size })
    }

    @Test fun aShortVersionIsShorterThanTheWholeAndSearched() {
        file.rules.forEach { r -> r.brief?.let { assertTrue(r.id, it.isNotBlank() && it.length < r.body.length) } }
        val r = Rule("a", "A", "All of it.", brief = "Level {level}")
        assertEquals("Level 50", r.filled(Rules(50, 32, 66)).brief)
        assertEquals(listOf(r), searchRules(listOf(r), "level"))
    }

    @Test fun sourceLinksSayWhatTheyHold() {
        assertEquals("Move data", sourceLabel("https://www.serebii.net/attackdex-champions/protect.shtml"))
        assertEquals("victoryroad.pro", sourceLabel("https://victoryroad.pro/"))
        file.rules.flatMap { it.sources }.forEach { assertTrue(it, sourceLabel(it).isNotBlank()) }
    }
}
