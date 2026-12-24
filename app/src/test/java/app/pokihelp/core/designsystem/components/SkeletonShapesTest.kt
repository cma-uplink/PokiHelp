package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Spec item 20: skeletons look like what is loading, not one tall slab. */
class SkeletonShapesTest {
    @Test fun lineWidthsVaryAndStayInside() {
        val w = (0 until 8).map { skeletonLineWidth(it) }
        assertTrue(w.all { it > 0.4f && it <= 1f })
        w.zipWithNext().forEach { (a, b) -> assertNotEquals(a, b) }
        assertTrue(skeletonLineWidth(-1) in w) // never throws on a negative index
    }

    /** A single SkeletonBlock 120dp or taller standing in for a whole screen is the slab this item replaced. */
    @Test fun noScreenWaitsOnOneTallSlab() {
        val roots = listOf(File("src/main/java/app/pokihelp/feature"), File("src/main/java/app/pokihelp/ui"))
        roots.forEach { assertTrue(it.isDirectory) }
        val slab = Regex("""SkeletonBlock\([^\n]*\b(height|heightIn)\((min = )?(1[2-9]\d|[2-9]\d\d)\.dp\)""")
        val hits = roots.flatMap { r -> r.walkTopDown().filter { it.extension == "kt" }.toList() }
            .flatMap { f -> f.readLines().mapIndexedNotNull { i, l -> if (slab.containsMatchIn(l)) "${f.name}:${i + 1}" else null } }
        // The Calc compare card and the team share picture keep a block the size of the thing itself (a card, an image).
        val allowed = setOf("CompareCard.kt", "TeamShareUi.kt", "TeamEditorScreen.kt")
        val left = hits.filter { h -> allowed.none { h.startsWith(it) } }
        assertTrue("use SkeletonRows / SkeletonCard / SkeletonPage: $left", left.isEmpty())
    }
}
