package app.pokihelp.core.designsystem.components

import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.art.IconMeaning
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.koChanceBand
import app.pokihelp.core.domain.damage.VerdictKind
import app.pokihelp.feature.teams.page.teamMenu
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

    @Test fun theEditorsDeleteIsDestructiveAndLast() {
        val rows = teamMenu(false, "", null) {}
        assertEquals("Delete", rows.last().label)
        assertTrue(rows.last().destructive)
        assertEquals(1, rows.count { it.destructive })
        assertTrue(rows.first { it.label == "Tools" }.opensList)
        assertEquals(rows.map { it.label }, menuOrder(rows).map { it.label })
    }

    @Test fun confirmSheetsPutTheDestructiveRowBelowKeep() {
        val root = "src/main/java/app/pokihelp/feature/"
        listOf("teams/TeamDataUi.kt" to "SheetAction(\"Yes, start fresh\"").forEach { (f, key) ->
            val line = File(root + f).readLines().first { key in it }
            assertTrue("$f: $line", "destructive = true" in line)
        }
        // The dialogs: Cancel first, then the button in red.
        listOf("collection/BulkAddScreen.kt", "collection/CollectionScreen.kt").forEach { f ->
            val line = File(root + f).readLines().first { "ConfirmDialog(" in it && "\"Remove\"" in it }
            assertTrue("$f: $line", "delete = true" in line)
        }
        assertTrue("RemoveDialog(" in File(root + "collection/OwnedToggle.kt").readText()) // the Pokémon page asks with My Pokémon's dialog
    }

    @Test fun badgeBandFollowsKindAndHits() {
        assertEquals(KoBand.OHKO, koBadgeBand(VerdictKind.CHANCE, 1))
        assertEquals(KoBand.TWO_HKO, koBadgeBand(VerdictKind.CHANCE, null))
        assertEquals(KoBand.THREE_PLUS, koBadgeBand(VerdictKind.GUARANTEED, 3))
        assertEquals(KoBand.SURVIVES, koBadgeBand(VerdictKind.SURVIVES, null))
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
