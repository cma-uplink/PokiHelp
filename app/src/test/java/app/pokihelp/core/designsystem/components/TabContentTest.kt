package app.pokihelp.core.designsystem.components

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Test

class TabContentTest {
    @Test fun aLaterTabStepsInFromTheRight() = assertEquals(1, tabEnterSide(from = 0, to = 2, rtl = false))
    @Test fun anEarlierTabStepsInFromTheLeft() = assertEquals(-1, tabEnterSide(from = 2, to = 1, rtl = false))
    @Test fun rightToLeftMirrors() {
        assertEquals(-1, tabEnterSide(from = 0, to = 1, rtl = true))
        assertEquals(1, tabEnterSide(from = 1, to = 0, rtl = true))
    }
    @Test fun theSameTabDoesNotMove() = assertEquals(0, tabEnterSide(3, 3, rtl = false))

    // A swipe to the left (finger moving left, the content nudged left) opens the next tab, which then comes in from the right:
    // one motion to the left, never a bounce back.
    @Test fun aSwipeAndItsTabMoveOneWay() {
        val to = swipeTabTarget(1, 4, -250f, 0f, 200f, 1000f, rtl = false)!!
        val nudge = swipeTabNudge(-250f, hasNext = true, capPx = 40f)
        assertEquals(-1f, Math.signum(nudge))
        assertEquals(1, tabEnterSide(1, to, rtl = false)) // starts right of its place and steps left
    }

    @Test fun theStepInLandsInThreeWholeJumps() {
        val frames = listOf(0f, 0.1f, 0.34f, 0.5f, 0.7f, 1f).map { tabStepFrame(it, side = 1, startPx = 30f) }
        assertEquals(listOf(30f, 20f, 10f, 10f, 0f, 0f), frames.map { it.offsetPx })
        listOf(0.25f, 0.5f, 0.75f, 0.75f, 1f, 1f).zip(frames) { want, f -> assertEquals(want, f.alpha, 0.001f) }
    }

    @Test fun offsetsAreWholePixels() {
        val f = tabStepFrame(0.2f, side = -1, startPx = 31.5f)
        assertEquals(f.offsetPx, Math.round(f.offsetPx).toFloat())
        assertEquals(-21f, f.offsetPx)
    }

    @Test fun settledIsInPlaceAndOpaque() = assertEquals(TabFrame(0f, 1f), tabStepFrame(1f, side = 1, startPx = 30f))

    // Item 11: one shared wrapper on all six tabbed screens, fed by the screen's motion so a swipe hands over to the step-in.
    @Test fun everyTabbedScreenUsesTheTabContentWrapper() {
        val screens = listOf(
            "feature/dex/DexScreen.kt", "feature/dex/DetailScreen.kt", "feature/meta/MetaScreen.kt",
            "feature/teams/page/TeamPage.kt", "feature/collection/CollectionScreen.kt", "feature/calc/CalcScreen.kt",
        )
        val missing = screens.filterNot { s ->
            val text = File("src/main/java/app/pokihelp/$s").readText()
            "rememberTabMotion(" in text && ".tabContent(" in text && "motion = tabMotion" in text
        }
        assertEquals(emptyList<String>(), missing)
        // The cross-fade it replaced is gone; nothing else fades tabs its own way.
        assertEquals(false, "Crossfade(tab" in File("src/main/java/app/pokihelp/feature/teams/page/TeamPage.kt").readText())
    }

    // The Moves tab is a long lazy list: the wrapper goes on each of its items, never around the list.
    @Test fun theMovesTabStaysLazy() {
        val moves = File("src/main/java/app/pokihelp/feature/dex/DetailMoves.kt").readText()
        assert(Regex("""items\(state\.shownMoves[^\n]*\n\s*SideInsets\(tabItem\)""").containsMatchIn(moves))
    }
}
