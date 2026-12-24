package app.pokihelp.core.designsystem

import org.junit.Assert.assertEquals
import org.junit.Test

class LazyKeysTest {
    @Test fun aRepeatedIdGetsItsCountAndEveryKeyIsUnique() {
        val keys = occurrenceKeys(listOf("garchomp", "incineroar", "garchomp", "garchomp"), "team:")
        assertEquals(listOf("team:garchomp", "team:incineroar", "team:garchomp#2", "team:garchomp#3"), keys)
        assertEquals(keys.size, keys.toSet().size)
    }

    @Test fun aRowKeepsItsKeyWhenTheListIsResorted() {
        val before = occurrenceKeys(listOf("a", "b", "c"))
        val after = occurrenceKeys(listOf("c", "a", "b"))
        assertEquals(before.toSet(), after.toSet())
        assertEquals("c", after[0])
    }

    @Test fun noIdsNoKeys() = assertEquals(emptyList<String>(), occurrenceKeys(emptyList()))
}
