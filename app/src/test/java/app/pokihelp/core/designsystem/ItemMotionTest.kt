package app.pokihelp.core.designsystem

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

// Item 13: keyed lists the user changes step items in and out; reduced motion snaps them.
class ItemMotionTest {
    @Test fun reducedMotionSnapsEverything() = assertTrue(itemMotion(reduced = true).still)

    @Test fun otherwiseEveryPartSteps() {
        val m = itemMotion(reduced = false)
        assertNotNull(m.fadeIn); assertNotNull(m.placement); assertNotNull(m.fadeOut); assertNotNull(m.size)
        assertFalse(m.still)
    }

    private fun src(path: String) = File("src/main/java/app/pokihelp/$path").readText()

    @Test fun theUserChangedListsAnimateTheirItems() {
        val lazy = listOf("feature/teams/TeamsScreen.kt", "feature/collection/CollectionScreen.kt", "feature/ranked/MatchLogScreen.kt")
        assertEquals(emptyList<String>(), lazy.filterNot { val s = src(it); "rememberItemMotion()" in s && ".animateItem(" in s })
        // Saved calcs are not a lazy list: keyed rows, and the card steps to its new height.
        val saved = src("feature/calc/SavedTab.kt")
        assertTrue("key(row.id)" in saved && "animateContentSize(motion.size)" in saved)
    }

    // Every animateItem call takes the shared specs, so none slides smoothly or ignores reduced motion.
    @Test fun noBareAnimateItem() {
        val root = File("src/main/java/app/pokihelp")
        val bare = root.walk().filter { it.extension == "kt" }.flatMap { f ->
            Regex("""\.animateItem\(([^)]*)\)""").findAll(f.readText()).filterNot { "Motion.fadeIn" in it.groupValues[1] || "motion.fadeIn" in it.groupValues[1] }
                .map { "${f.name}: ${it.value}" }
        }.toList()
        assertEquals(emptyList<String>(), bare)
    }
}
