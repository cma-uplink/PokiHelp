package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.feature.calc.megaStones
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerLogicTest {
    private val items = RealData.data.items.sortedBy { it.name }
    private val megaIds = megaTypesByItem(RealData.data.species).keys
    private fun item(id: String) = Item(id, id, "")

    @Test fun sectionsComeInSpecOrderAndHoldEveryItemOnce() {
        val sections = itemSections(items, megaIds)
        assertEquals(listOf("Popular", "Berries", "Boosts and orbs", "Mega Stones"), sections.map { it.first })
        val ids = sections.flatMap { s -> s.second.map { it.id } }
        assertEquals(items.map { it.id }.sorted(), ids.sorted())
        val byTitle = sections.toMap().mapValues { (_, v) -> v.map { it.id } }
        assertTrue(byTitle.getValue("Berries").all { it.endsWith("berry") })
        assertTrue(byTitle.getValue("Boosts and orbs").containsAll(listOf("flameorb", "charcoal", "electricseed", "mentalherb", "damprock", "normalgem")))
        assertEquals(items.map { it.id }.filter { it in megaIds }, byTitle.getValue("Mega Stones"))
    }

    @Test fun popularFollowsTheStaplesOrder() {
        val present = items.mapTo(HashSet()) { it.id }
        val popular = itemSections(items, megaIds).first().second.map { it.id }
        assertEquals(POPULAR_IDS.filter { it in present }, popular)
        // King's Rock ends in "rock" but is a staple: Popular only.
        assertTrue(itemSections(items, megaIds).drop(1).none { s -> s.second.any { it.id == "kingsrock" } })
    }

    @Test fun popularHasLifeOrbAfterChoiceSpecsAndSitrusAfterLeftovers() {
        val popular = itemSections(items, megaIds).first().second.map { it.id }
        assertEquals(popular.indexOf("choicespecs") + 1, popular.indexOf("lifeorb"))
        assertEquals(popular.indexOf("leftovers") + 1, popular.indexOf("sitrusberry"))
        assertEquals(ItemIcons.STAPLE_IDS, POPULAR_IDS - setOf("lifeorb", "sitrusberry"))
    }

    @Test fun emptySectionsAreDroppedAndUnknownItemsGoToOther() {
        val sections = itemSections(listOf(item("sitrusberry"), item("oranberry"), item("leftovers"), item("choiceband"), item("mysteryitem")), emptySet())
        assertEquals(
            listOf("Popular" to listOf("choiceband", "leftovers", "sitrusberry"), "Berries" to listOf("oranberry"), "Other" to listOf("mysteryitem")),
            sections.map { (t, l) -> t to l.map { it.id } },
        )
    }

    @Test fun megaStonesComeFromTheIdSetNotTheName() {
        val sections = itemSections(listOf(item("eviolite"), item("newstone")), setOf("newstone")).toMap()
        assertEquals(listOf("newstone"), sections.getValue("Mega Stones").map { it.id })
        assertEquals(listOf("eviolite"), sections.getValue("Other").map { it.id })
    }

    @Test fun aShortPickerIsOneFlatList() {
        val five = listOf("lifeorb", "expertbelt", "choiceband", "choicespecs", "sitrusberry").map(::item)
        val group = { l: List<Item> -> itemSections(l, megaIds) }
        assertTrue(isShortPicker(five.size))
        assertTrue(isShortPicker(12))
        assertEquals(listOf(null to five), pickSections(five, "", { it.name }, group))
        val long = five + listOf("oranberry", "charcoal", "flameorb", "mysteryitem", "mentalherb", "metronome", "redcard", "zoomlens").map(::item)
        assertFalse(isShortPicker(long.size))
        assertEquals(listOf("Popular", "Berries", "Boosts and orbs", "Other"), pickSections(long, "", { it.name }, group).map { it.first })
        assertEquals(listOf<String?>(null), pickSections(long, "orb", { it.name }, group).map { it.first })
    }

    @Test fun naturesGroupByRaisedStat() {
        val groups = natureGroups()
        assertEquals(listOf("Attack", "Sp. Atk", "Defense", "Sp. Def", "Speed", "Neutral"), groups.map { it.first })
        assertEquals(listOf("Speed", "Attack", "Sp. Atk", "Defense", "Sp. Def", "Neutral"), natureGroups(Stat.SPE).map { it.first })
        assertTrue(groups.all { it.second.size == 4 || it.first == "Neutral" })
        assertEquals(Nature.entries.toSet(), groups.flatMap { it.second }.toSet())
        assertEquals(listOf(Nature.SERIOUS, Nature.HARDY, Nature.DOCILE, Nature.BASHFUL, Nature.QUIRKY), groups.last().second) // the four Champions lacks last
        assertTrue(groups.first().second.all { it.plus == Stat.ATK })
    }

    @Test fun everyNatureHasAHint() {
        Nature.entries.forEach { assertTrue(it.name, natureHint(it).isNotBlank()) }
        Nature.entries.filter { it.plus == null }.forEach { assertEquals("No stat change", natureHint(it)) }
        val raised = Nature.entries.filter { it.plus != null }
        assertEquals("each raised nature reads differently", raised.size, raised.map(::natureHint).toSet().size)
        assertEquals("Physical attacker; best with no special moves", natureHint(Nature.ADAMANT))
    }

    @Test fun natureFieldTextKeepsTheWords() {
        assertEquals("Adamant, raises Attack, lowers Sp. Atk", natureSpoken(Nature.ADAMANT))
        assertEquals("Hardy, no stat change", natureSpoken(Nature.HARDY))
    }

    @Test fun megaTypesComeFromTheMegaForm() {
        val types = megaTypesByItem(RealData.data.species)
        val mega = RealData.data.species.first { it.megaItem != null }
        assertEquals(mega.types, types[mega.megaItem])
    }

    private val data = RealData.data

    @Test fun golurkIsOfferedOnlyItsOwnStone() {
        val own = ownStones(data, data.speciesById.getValue("golurk"))
        val ids = itemsForSlot(data.items, megaStones(data), own, held = null).map { it.id }
        assertTrue("golurkite" in ids); assertFalse("garchompite" in ids); assertTrue("leftovers" in ids)
        assertEquals(data.items.count { it.id !in megaStones(data) } + 1, ids.size)
    }

    @Test fun garchompIsOfferedBothOwnStones() =
        assertEquals(setOf("garchompite", "garchompitez"), ownStones(data, data.speciesById.getValue("garchomp")))

    @Test fun aHeldForeignStoneStaysInTheList() =
        assertTrue("golurkite" in itemsForSlot(data.items, megaStones(data), emptySet(), "golurkite").map { it.id })
}
