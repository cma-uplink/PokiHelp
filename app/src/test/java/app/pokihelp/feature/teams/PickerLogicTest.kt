package app.pokihelp.feature.teams

import app.pokihelp.RealData
import app.pokihelp.core.data.Item
import app.pokihelp.core.designsystem.art.ItemIcons
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PickerLogicTest {
    private val items = RealData.data.items.sortedBy { it.name }
    private fun item(id: String) = Item(id, id, "")

    @Test fun sectionsComeInSpecOrderAndHoldEveryItemOnce() {
        val sections = itemSections(items)
        assertEquals(listOf("Popular", "Berries", "Boosts and orbs", "Mega Stones"), sections.map { it.first })
        val ids = sections.flatMap { s -> s.second.map { it.id } }
        assertEquals(items.map { it.id }.sorted(), ids.sorted())
        val byTitle = sections.toMap().mapValues { (_, v) -> v.map { it.id } }
        assertTrue(byTitle.getValue("Berries").all { it.endsWith("berry") })
        assertTrue(byTitle.getValue("Boosts and orbs").containsAll(listOf("lifeorb", "charcoal", "electricseed", "mentalherb", "damprock", "normalgem")))
        assertEquals(items.map { it.id }.filter(ItemIcons::isMegaStone), byTitle.getValue("Mega Stones"))
    }

    @Test fun popularFollowsTheStaplesOrder() {
        val present = items.mapTo(HashSet()) { it.id }
        assertEquals(ItemIcons.STAPLE_IDS.filter { it in present }, itemSections(items).first().second.map { it.id })
        // King's Rock ends in "rock" but is a staple: Popular only.
        assertTrue(itemSections(items).drop(1).none { s -> s.second.any { it.id == "kingsrock" } })
    }

    @Test fun emptySectionsAreDroppedAndUnknownItemsGoToOther() {
        val sections = itemSections(listOf(item("sitrusberry"), item("leftovers"), item("choiceband"), item("mysteryitem")))
        assertEquals(listOf("Popular" to listOf("choiceband", "leftovers"), "Berries" to listOf("sitrusberry"), "Other" to listOf("mysteryitem")),
            sections.map { (t, l) -> t to l.map { it.id } })
    }

    @Test fun naturesGroupByRaisedStat() {
        val groups = natureGroups()
        assertEquals(listOf("Attack", "Sp. Atk", "Speed", "Defense", "Sp. Def", "No change"), groups.map { it.first })
        assertTrue(groups.all { it.second.size == 4 || it.first == "No change" })
        assertEquals(Nature.entries.toSet(), groups.flatMap { it.second }.toSet())
        assertEquals(listOf(Nature.HARDY, Nature.DOCILE, Nature.SERIOUS, Nature.BASHFUL, Nature.QUIRKY), groups.last().second)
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
}
