package app.pokihelp.core.data.sprites

import app.pokihelp.TestData
import app.pokihelp.core.domain.Sprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** The smallest body that passes the PNG signature check. Shared by the sprite tests in this package. */
internal val PNG = byteArrayOf(0x89.toByte(), 0x50, 0x4E, 0x47, 0x0D, 0x0A, 0x1A, 0x0A, 0, 0, 0, 0)
internal val GIF = "GIF89a".toByteArray()

class SpriteStoreTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private lateinit var store: SpriteStore

    @Before fun setUp() { dir = tmp.newFolder("sprites"); store = SpriteStore(dir) }

    @Test fun setUrlsAreTheOnesSpritesBuilds() {
        assertEquals(Sprites.gen5("garchomp", shiny = false), SpriteSet.Gen5.url("garchomp"))
        assertEquals(Sprites.gen5("garchomp", shiny = true), SpriteSet.Gen5Shiny.url("garchomp"))
        assertEquals(Sprites.home("garchomp", shiny = false), SpriteSet.Home.url("garchomp"))
        assertEquals(Sprites.home("garchomp", shiny = true), SpriteSet.HomeShiny.url("garchomp"))
    }

    @Test fun standInSetsAreWantedOnlyForFormsWithNoPixelSprite() {
        assertEquals(Sprites.animated("scrafty-mega", shiny = false), SpriteSet.Ani.url("scrafty-mega"))
        assertEquals(Sprites.animated("scrafty-mega", shiny = true), SpriteSet.AniShiny.url("scrafty-mega"))
        store.recordMissing(SpriteSet.Gen5, "b", 1)
        val shelf = store.shelf(listOf("a", "b"), 1)
        assertEquals(listOf("a"), shelf.wanted(SpriteSet.Gen5, full = false))
        assertEquals(listOf("b"), shelf.wanted(SpriteSet.Ani, full = false))
        assertEquals(listOf("b"), shelf.wanted(SpriteSet.Home, full = false))
        assertEquals(listOf("a", "b"), shelf.wanted(SpriteSet.Home, full = true))
        assertEquals(listOf("b"), shelf.wanted(SpriteSet.Ani, full = true)) // never every form's GIF
        assertEquals(emptyList<String>(), shelf.wanted(SpriteSet.HomeShiny, full = false))
        // An ani still is a GIF; a PNG is refused there, and the saved GIF is what the mapper serves offline.
        assertFalse(store.save(SpriteSet.Ani, "b", PNG))
        assertTrue(store.save(SpriteSet.Ani, "b", GIF))
        assertEquals(File(dir, "ani/b.gif"), store.localFile(SpriteSet.Ani.url("b")))
    }

    @Test fun spriteIdsAreDistinctAndSafe() {
        val data = TestData.data(listOf(
            TestData.garchomp, TestData.gardevoir.copy(spriteId = "garchomp"),
            TestData.flabebe.copy(spriteId = "../evil"), TestData.garchompMega.copy(spriteId = "Garchomp"),
        ))
        assertEquals(listOf("garchomp"), spriteIds(data))
    }

    @Test fun wantedSkipsSavedAndMissing() {
        assertTrue(store.save(SpriteSet.Gen5, "a", PNG))
        store.recordMissing(SpriteSet.Home, "b", 1)
        val shelf = store.shelf(listOf("a", "b"), 1)
        assertEquals(listOf("b"), shelf.wanted(SpriteSet.Gen5, full = true))
        assertEquals(listOf("a"), shelf.wanted(SpriteSet.Home, full = true))
    }

    @Test fun saveLeavesOnlyTheFinishedFile() {
        assertTrue(store.save(SpriteSet.Home, "a", PNG))
        assertEquals(listOf("a.png"), File(dir, "home").list()!!.toList())
        assertEquals(setOf("a"), store.savedIds(SpriteSet.Home))
        assertTrue(PNG.contentEquals(store.file(SpriteSet.Home, "a").readBytes()))
    }

    @Test fun nonPngIsNotSaved() {
        assertFalse(store.save(SpriteSet.Home, "a", "<html>sign in</html>".toByteArray()))
        assertTrue(store.savedIds(SpriteSet.Home).isEmpty())
    }

    @Test fun partFileIsNeverSavedAndIsCleanedUp() {
        File(dir, "gen5").mkdirs()
        val part = File(dir, "gen5/a.png.part").apply { writeBytes(PNG) }
        assertTrue(store.savedIds(SpriteSet.Gen5).isEmpty())
        assertEquals(listOf("a"), store.shelf(listOf("a"), 1).wanted(SpriteSet.Gen5, full = false))
        store.deleteParts()
        assertFalse(part.exists())
    }

    @Test fun missingIsPersistedMarksGen5AndGoesOnceThePictureIsSaved() {
        val url = Sprites.gen5("zz-store-test", shiny = false)
        store.recordMissing(SpriteSet.Gen5, "zz-store-test", 7)
        store.recordMissing(SpriteSet.Gen5, "zz-store-test", 8) // a second 404 replaces the line
        assertEquals(setOf("zz-store-test"), SpriteStore(dir).missingIds(SpriteSet.Gen5))
        assertEquals(1, File(dir, "gen5/missing.txt").readLines().size)
        assertTrue(Sprites.isGen5Missing(url))
        assertFalse(Sprites.isGen5Missing(url, now = System.currentTimeMillis() + RECHECK_MS + 1)) // never permanent
        assertTrue(store.save(SpriteSet.Gen5, "zz-store-test", PNG))
        assertTrue(store.missingIds(SpriteSet.Gen5).isEmpty())
        assertFalse(Sprites.isGen5Missing(url))
    }

    @Test fun missingIsDueAfterAWeekADataUpdateOrAClockChange() {
        val m = Missing(at = 1_000, version = 3)
        assertFalse(m.due(now = 1_000 + RECHECK_MS - 1, dataVersion = 3))
        assertTrue(m.due(now = 1_000 + RECHECK_MS, dataVersion = 3))
        assertTrue(m.due(now = 1_000, dataVersion = 4))
        assertTrue(m.due(now = 999, dataVersion = 3))
    }

    @Test fun seedingReadsTheMissingFilesThatStillHold() {
        File(dir, "gen5-shiny").mkdirs()
        val now = System.currentTimeMillis()
        File(dir, "gen5-shiny/missing.txt").writeText("zz-seed-test $now 1\nzz-seed-old ${now - RECHECK_MS} 1\n")
        store.seedGen5Missing()
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("zz-seed-test", shiny = true)))
        assertFalse(Sprites.isGen5Missing(Sprites.gen5("zz-seed-old", shiny = true)))
    }

    @Test fun aPartialLastLineIsIgnoredAndAnOlderAppsBareIdsAreDue() {
        File(dir, "gen5").mkdirs()
        File(dir, "gen5/missing.txt").writeText("raichu-megax\n\nraichu-meg") // the write was cut off inside raichu-megay
        assertEquals(setOf("raichu-megax"), store.missingIds(SpriteSet.Gen5))
        assertEquals(listOf("raichu-megax"), store.shelf(listOf("raichu-megax"), 1).wanted(SpriteSet.Gen5, full = false))
        store.recordMissing(SpriteSet.Gen5, "raichu-megay", 1)
        assertEquals(setOf("raichu-megax", "raichu-megay"), store.missingIds(SpriteSet.Gen5))
    }

    @Test fun unsafeIdsAreNeverWritten() {
        assertFalse(store.save(SpriteSet.Gen5, "../evil", PNG))
        assertFalse(store.save(SpriteSet.Gen5, "Garchomp", PNG))
        store.recordMissing(SpriteSet.Home, "a\nb", 1)
        store.recordMissing(SpriteSet.Gen5, "../x", 1)
        assertTrue(tmp.root.walk().none { it.isFile })
        assertFalse(Sprites.isGen5Missing(SpriteSet.Gen5.url("../x")))
        assertTrue(runCatching { store.file(SpriteSet.Gen5, "../evil") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun bytesCountSavedPicturesOnly() {
        store.save(SpriteSet.Gen5, "a", PNG)
        store.save(SpriteSet.HomeShiny, "b", PNG)
        File(dir, "home").mkdirs()
        File(dir, "home/c.png.part").writeBytes(ByteArray(100))
        store.recordMissing(SpriteSet.Home, "d", 1)
        assertEquals(2L * PNG.size, store.bytesSaved())
    }
}
