package app.pokihelp.feature.home

import org.junit.Assert.assertEquals
import org.junit.Test

class TeamPagerHeightTest {
    private val heights = mapOf(0 to 400, 1 to 300, 2 to 500)

    @Test fun `at rest the pager is as tall as the page shown`() {
        assertEquals(300, teamPagerHeight(heights, page = 1, offset = 0f, measured = 500))
        assertEquals(400, teamPagerHeight(heights, page = 0, offset = 0f, measured = 500))
    }

    @Test fun `mid swipe the height moves between the two pages`() {
        assertEquals(350, teamPagerHeight(heights, page = 1, offset = -0.5f, measured = 500)) // halfway back to page 0
        assertEquals(400, teamPagerHeight(heights, page = 1, offset = 0.5f, measured = 500))  // halfway on to page 2
    }

    @Test fun `a page not measured yet keeps the pager's own height`() {
        assertEquals(500, teamPagerHeight(emptyMap(), page = 0, offset = 0f, measured = 500))
        assertEquals(450, teamPagerHeight(mapOf(0 to 400), page = 0, offset = 0.5f, measured = 500))
    }

    @Test fun `never taller than what the pager measured`() =
        assertEquals(500, teamPagerHeight(mapOf(0 to 900), page = 0, offset = 0f, measured = 500))
}
