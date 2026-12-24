package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SwipeTabsTest {
    private fun target(selected: Int, drag: Float, velocity: Float = 0f, count: Int = 4, rtl: Boolean = false) =
        swipeTabTarget(selected, count, drag, velocity, distancePx = 200f, flingPx = 1000f, rtl = rtl)

    @Test fun fingerLeftOpensTheNextTab() = assertEquals(2, target(1, -250f))
    @Test fun fingerRightOpensThePreviousTab() = assertEquals(0, target(1, 250f))
    @Test fun aShortSlowDragStays() = assertNull(target(1, -150f, velocity = -300f))
    @Test fun aQuickFlickCountsEvenWhenShort() = assertEquals(2, target(1, -80f, velocity = -1500f))
    @Test fun aFlickTooShortStays() = assertNull(target(1, -40f, velocity = -1500f))
    @Test fun aFlickBackAgainstTheDragStays() = assertNull(target(1, -80f, velocity = 1500f))
    @Test fun theFirstTabHasNothingBeforeIt() = assertNull(target(0, 250f))
    @Test fun theLastTabHasNothingAfterIt() = assertNull(target(3, -250f))
    @Test fun oneTabNeverSwipes() = assertNull(target(0, -250f, count = 1))
    @Test fun rightToLeftLayoutsMirror() {
        assertEquals(2, target(1, 250f, rtl = true))
        assertEquals(0, target(1, -250f, rtl = true))
    }

    @Test fun theNudgeIsSmallAndCapped() {
        assertEquals(-25f, swipeTabNudge(-100f, hasNext = true, capPx = 40f), 0.01f)
        assertEquals(-8f, swipeTabNudge(-100f, hasNext = false, capPx = 40f), 0.01f)
        assertEquals(40f, swipeTabNudge(1000f, hasNext = true, capPx = 40f), 0.01f)
    }

    // Every screen with page tabs can be swiped (owner, 0.19.3).
    @Test fun everyTabbedScreenSwipes() {
        val screens = listOf(
            "feature/dex/DexScreen.kt", "feature/dex/DetailScreen.kt", "feature/meta/MetaScreen.kt",
            "feature/teams/page/TeamPage.kt", "feature/collection/CollectionScreen.kt", "feature/calc/CalcScreen.kt",
        )
        assertEquals(emptyList<String>(), screens.filterNot { ".swipeTabs(" in File("src/main/java/app/pokihelp/$it").readText() })
    }
}
