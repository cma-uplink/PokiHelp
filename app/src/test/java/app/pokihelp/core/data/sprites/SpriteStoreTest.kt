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

    @Test fun aniStillsAreWantedOnlyForFormsMissingFromGen5() {
        assertEquals(Sprites.animated("scrafty-mega", shiny = false), SpriteSet.Ani.url("scrafty-mega"))
        assertEquals(Sprites.animated("scrafty-mega", shiny = true), SpriteSet.AniShiny.url("scrafty-mega"))
        store.recordMissing(SpriteSet.Gen5, "b")
        val wanted = store.wanted(listOf("a", "b"))
        assertEquals(listOf(SpriteSet.Ani to "b"), wanted.filter { it.first == SpriteSet.Ani || it.first == SpriteSet.AniShiny })
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("b", shiny = false)))
        // An ani still is a GIF; a PNG is refused there, and the saved GIF is what the mapper serves offline.
        assertFalse(store.save(SpriteSet.Ani, "b", PNG))
        assertTrue(store.save(SpriteSet.Ani, "b", "GIF89a\u0000\u0000".toByteArray()))
        assertEquals(File(dir, "ani/b.gif"), store.localFile(SpriteSet.Ani.url("b")))
        assertTrue(store.wanted(listOf("a", "b")).none { it.first == SpriteSet.Ani })
        store.recordMissing(SpriteSet.AniShiny, "zz-ani-test")
        assertTrue(Sprites.isGen5Missing(Sprites.animated("zz-ani-test", shiny = true)))
    }

    @Test fun spriteIdsAreDistinctAndSafe() {
        val data = TestData.data(listOf(
            TestData.garchomp, TestData.gardevoir.copy(spriteId = "garchomp"),
            TestData.flabebe.copy(spriteId = "../evil"), TestData.garchompMega.copy(spriteId = "Garchomp"),
        ))
        assertEquals(listOf("garchomp"), spriteIds(data))
    }

    @Test fun wantedIsFourSetsPerIdInDownloadOrder() {
        assertEquals(
            listOf(
                SpriteSet.Gen5 to "a", SpriteSet.Gen5 to "b", SpriteSet.Gen5Shiny to "a", SpriteSet.Gen5Shiny to "b",
                SpriteSet.Home to "a", SpriteSet.Home to "b", SpriteSet.HomeShiny to "a", SpriteSet.HomeShiny to "b",
            ),
            store.wanted(listOf("a", "b")),
        )
    }

    @Test fun wantedSkipsSavedAndMissing() {
        assertTrue(store.save(SpriteSet.Gen5, "a", PNG))
        store.recordMissing(SpriteSet.Home, "b")
        val wanted = store.wanted(listOf("a", "b"))
        assertFalse(SpriteSet.Gen5 to "a" in wanted)
        assertFalse(SpriteSet.Home to "b" in wanted)
        assertEquals(6, wanted.size)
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
        assertTrue(SpriteSet.Gen5 to "a" in store.wanted(listOf("a")))
        store.deleteParts()
        assertFalse(part.exists())
    }

    @Test fun missingIsPersistedAndMarksGen5() {
        store.recordMissing(SpriteSet.Gen5, "zz-store-test")
        assertEquals(setOf("zz-store-test"), SpriteStore(dir).missingIds(SpriteSet.Gen5))
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("zz-store-test", shiny = false)))
    }

    @Test fun seedingReadsTheGen5MissingFiles() {
        File(dir, "gen5-shiny").mkdirs()
        File(dir, "gen5-shiny/missing.txt").writeText("zz-seed-test\n")
        assertFalse(Sprites.isGen5Missing(Sprites.gen5("zz-seed-test", shiny = true)))
        store.seedGen5Missing()
        assertTrue(Sprites.isGen5Missing(Sprites.gen5("zz-seed-test", shiny = true)))
    }

    @Test fun unsafeIdsAreNeverWritten() {
        assertFalse(store.save(SpriteSet.Gen5, "../evil", PNG))
        assertFalse(store.save(SpriteSet.Gen5, "Garchomp", PNG))
        store.recordMissing(SpriteSet.Home, "a\nb")
        store.recordMissing(SpriteSet.Gen5, "../x")
        assertTrue(tmp.root.walk().none { it.isFile })
        assertFalse(Sprites.isGen5Missing(SpriteSet.Gen5.url("../x")))
        assertTrue(runCatching { store.file(SpriteSet.Gen5, "../evil") }.exceptionOrNull() is IllegalArgumentException)
    }

    @Test fun wantedDropsDuplicateAndUnsafeIds() {
        assertEquals(
            listOf(SpriteSet.Gen5 to "a", SpriteSet.Gen5Shiny to "a", SpriteSet.Home to "a", SpriteSet.HomeShiny to "a"),
            store.wanted(listOf("a", "a", "../evil", "")),
        )
    }

    @Test fun bytesCountSavedPicturesOnly() {
        store.save(SpriteSet.Gen5, "a", PNG)
        store.save(SpriteSet.HomeShiny, "b", PNG)
        File(dir, "home").mkdirs()
        File(dir, "home/c.png.part").writeBytes(ByteArray(100))
        store.recordMissing(SpriteSet.Home, "d")
        assertEquals(2L * PNG.size, store.bytesSaved())
    }
}
