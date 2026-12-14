package app.pokihelp.core.data.sprites

import app.pokihelp.core.domain.Sprites
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

/** SpriteFileMapper is a one-line delegate to SpriteStore.localFile (Coil's Options needs an Android Context), so this is its test. */
class SpriteFileMapperTest {
    @get:Rule val tmp = TemporaryFolder()
    private lateinit var dir: File
    private lateinit var store: SpriteStore

    @Before fun setUp() {
        dir = tmp.newFolder("sprites")
        store = SpriteStore(dir)
        store.save(SpriteSet.Gen5Shiny, "garchomp", PNG)
    }

    @Test fun savedSpriteUrlMapsToItsFile() =
        assertEquals(store.file(SpriteSet.Gen5Shiny, "garchomp"), store.localFile(Sprites.gen5("garchomp", shiny = true)))

    @Test fun unsavedSpriteUrlStaysOnTheNetwork() {
        assertNull(store.localFile(Sprites.gen5("garchomp", shiny = false)))
        assertNull(store.localFile(Sprites.home("garchomp", shiny = true)))
    }

    @Test fun partFileDoesNotMap() {
        File(dir, "home").mkdirs()
        File(dir, "home/gardevoir.png.part").writeBytes(PNG)
        assertNull(store.localFile(Sprites.home("gardevoir", shiny = false)))
    }

    @Test fun otherUrlsAreUntouched() {
        listOf(
            Sprites.animated("garchomp", shiny = true),
            "https://example.com/sprites/gen5-shiny/garchomp.png",
            "${Sprites.BASE}/gen5-shiny/../gen5-shiny/garchomp.png",
            "${Sprites.BASE}/gen5-shiny/garchomp.gif",
            "${Sprites.BASE}/gen5-shiny",
            "${Sprites.BASE}/trainers/garchomp.png",
        ).forEach { assertNull(it, store.localFile(it)) }
    }
}
