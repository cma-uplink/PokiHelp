package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.koChanceBand
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BadgesAndMenusTest {
    @Test fun destructiveRowsGoLast() {
        val a = SheetAction("Delete", PixelIcons.cross, null, null, destructive = true) {}
        val b = SheetAction("Rename", PixelIcons.plus, null, null) {}
        assertEquals(listOf("Rename", "Delete"), menuOrder(listOf(a, b)).map { it.label })
    }

    @Test fun orderIsKeptWithoutDestructiveRows() {
        val rows = listOf("One", "Two", "Three").map { SheetAction(it, PixelIcons.plus) {} }
        assertEquals(listOf("One", "Two", "Three"), menuOrder(rows).map { it.label })
    }

    @Test fun otherRowsKeepTheirOrderAroundDestructiveOnes() {
        val rows = listOf(
            SheetAction("Remove", PixelIcons.cross, null, null, destructive = true) {}, SheetAction("A", PixelIcons.plus) {},
            SheetAction("Delete", PixelIcons.cross, null, null, destructive = true) {}, SheetAction("B", PixelIcons.plus) {},
        )
        assertEquals(listOf("A", "B", "Remove", "Delete"), menuOrder(rows).map { it.label })
    }

    @Test fun aRowWithAMeaningKeepsItForTheThemeAwareIcon() {
        assertEquals(IconMeaning.Restore, SheetAction("Restore", IconMeaning.Restore) {}.meaning)
        assertNotNull(SheetAction("Restore", IconMeaning.Restore) {}.icon)
    }

    @Test fun guessTagSaysGuess() = assertEquals("? Guess", GUESS_TAG_TEXT)

    @Test fun chanceBadgeBorderFollowsHits() {
        assertEquals(KoBand.OHKO, koChanceBand(1))
        assertEquals(KoBand.TWO_HKO, koChanceBand(2))
    }

    @Test fun onlyTheGuessTagIsDashed() {
        val dashed = File("src/main/java/app/pokihelp/core/designsystem/components").listFiles { f -> f.extension == "kt" }!!
            .filter { "PathEffect.dashPathEffect" in it.readText() }.map { it.name }
        assertEquals(listOf("GuessTag.kt"), dashed)
    }

    @Test fun menusAndBadgesLiveInTheDesignSystem() {
        val ds = File("src/main/java/app/pokihelp/core/designsystem/components")
        assertTrue(File(ds, "ActionSheet.kt").exists() && File(ds, "StatusBadge.kt").exists())
        assertTrue(!File("src/main/java/app/pokihelp/feature/teams/ActionSheet.kt").exists())
    }
}
