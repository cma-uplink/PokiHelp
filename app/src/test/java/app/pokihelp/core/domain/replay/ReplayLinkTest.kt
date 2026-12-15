package app.pokihelp.core.domain.replay

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ReplayLinkTest {
    private val id = "gen9championsvgc2026regmd-1000000001"

    @Test fun acceptsLinksWithOrWithoutSchemeSuffixOrQuery() {
        listOf(
            "https://replay.pokemonshowdown.com/$id", "http://replay.pokemonshowdown.com/$id", "replay.pokemonshowdown.com/$id",
            "https://replay.pokemonshowdown.com/$id.json", "https://replay.pokemonshowdown.com/$id.log", "https://replay.pokemonshowdown.com/$id?p2",
            "https://Replay.PokemonShowdown.com/$id/", "replay.pokemonshowdown.com/$id.", "(replay.pokemonshowdown.com/$id),", "Watch this: https://replay.pokemonshowdown.com/$id it was close",
        ).forEach { assertEquals(it, id, replayIdOf(it)) }
    }

    @Test fun keepsThePasswordSuffix() {
        assertEquals("$id-abc123pw", replayIdOf("https://replay.pokemonshowdown.com/$id-abc123pw"))
    }

    @Test fun rejectsOtherHostsAndBadIds() {
        listOf(
            "https://replay.pokemonshowdown.com.evil.com/$id", "https://evil.com/replay.pokemonshowdown.com/$id",
            "https://replay.pokemonshowdown.com@evil.com/$id", "https://replay.pokemonshowdown.com:8080/$id",
            "https://pokepast.es/abc123", "https://replay.pokemonshowdown.com/", "https://replay.pokemonshowdown.com/Gen9-123",
            "https://replay.pokemonshowdown.com/gen9", "just text",
        ).forEach { assertNull(it, replayIdOf(it)) }
    }

    @Test fun jsonUrl() = assertEquals("https://replay.pokemonshowdown.com/$id.json", replayJsonUrl(id))
}
