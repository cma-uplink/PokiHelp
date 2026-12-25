package app.pokihelp.feature.teams.share

import app.pokihelp.RealData
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.sprites.SpriteSet
import app.pokihelp.feature.export.sheetSpriteOrder
import app.pokihelp.feature.export.sheetSpriteSets
import app.pokihelp.feature.teams.teamListItems
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ShinySpritesTest {
    @Test fun teamListItemsCarryShiny() {
        val t = Team("a", "Rain", listOf(TeamSlot("garchomp", shiny = true), TeamSlot("golurk")))
        assertEquals(listOf(true, false), teamListItems(listOf(t), RealData.data).single().members.take(2).map { it.shiny })
    }

    @Test fun shareCardAsksForTheShinyFiles() {
        assertTrue(shareSpriteUrls("garchomp", true).all { "-shiny/" in it })
        assertTrue(shareSpriteUrls("garchomp", false).none { "shiny" in it })
        // Farigiraf's gen5-shiny is the plain sprite, so a shiny card goes straight to the HOME shiny picture.
        assertEquals(listOf(app.pokihelp.core.domain.Sprites.home("farigiraf", true)), shareSpriteUrls("farigiraf", true))
    }

    @Test fun shinyCardFallsBackToPlainFiles() {
        val t = shareSpriteTries("garchomp", true)
        assertTrue("-shiny/" in t.first())
        assertTrue(t.drop(t.size / 2).none { "shiny" in it })
        assertEquals(shareSpriteUrls("garchomp", false), shareSpriteTries("garchomp", false))
    }

    @Test fun aMegaWithNoPictureFallsBackToItsBaseForm() {
        val t = shareSpriteTries("raichu-megay", false)
        assertEquals(shareSpriteUrls("raichu-megay", false), t.take(t.size / 2))
        assertEquals(shareSpriteUrls("raichu", false), t.drop(t.size / 2))
        assertEquals(shareSpriteUrls("staraptor", false), shareSpriteTries("staraptor-mega", false).takeLast(2))
    }

    @Test fun sheetFallsBackToPlainSets() {
        assertEquals(listOf(SpriteSet.Gen5Shiny, SpriteSet.HomeShiny, SpriteSet.Gen5, SpriteSet.Home), sheetSpriteOrder(true))
        assertEquals(listOf(SpriteSet.Gen5, SpriteSet.Home), sheetSpriteOrder(false))
    }

    @Test fun cardMembersCarryShiny() {
        val t = Team("a", "Rain", listOf(TeamSlot("garchomp", shiny = true), TeamSlot("golurk")))
        assertEquals(listOf(true, false), cardMembers(t, RealData.data).map { it.shiny })
    }

    @Test fun teamSheetReadsTheShinySets() {
        assertEquals(listOf(SpriteSet.Gen5Shiny, SpriteSet.HomeShiny), sheetSpriteSets(true))
        assertEquals(listOf(SpriteSet.Gen5, SpriteSet.Home), sheetSpriteSets(false))
    }
}
