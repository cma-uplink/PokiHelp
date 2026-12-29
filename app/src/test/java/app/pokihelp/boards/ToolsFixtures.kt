package app.pokihelp.boards

import app.pokihelp.RealData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.asBest
import app.pokihelp.core.data.meta.parseRegulationFile
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.domain.Nature
import java.io.File
import java.time.LocalDate

/** The teams and files the tools pages are drawn and checked with: a real usage month and the bundled regulations. */
internal object ToolsFixtures {
    val data = RealData.data
    val usage by lazy { parseUsageFile(File("src/test/resources/meta/real_usage_2026-12-21.json").readText()) }
    val best by lazy { usage.asBest(true) }
    val regs by lazy { parseRegulationFile(File("src/main/assets/meta/regulations.json").readText()) }
    val today: LocalDate = LocalDate.of(2026, 12, 28)

    private fun slot(id: String, item: String, ability: String, nature: Nature, sp: Stats, vararg moves: String) =
        TeamSlot(speciesId = id, item = item, ability = ability, nature = nature, sp = sp, moves = moves.toList())
    val rain = Team("t1", "Rain Balance", listOf(
        slot("garchomp", "lifeorb", "roughskin", Nature.JOLLY, Stats(2, 32, 0, 0, 0, 32), "earthquake", "dragonclaw", "rockslide", "protect"),
        slot("basculegion", "choicescarf", "swiftswim", Nature.ADAMANT, Stats(2, 32, 0, 0, 0, 32), "wavecrash", "lastrespects", "aquajet", "flipturn"),
        slot("archaludon", "leftovers", "stamina", Nature.MODEST, Stats(32, 0, 2, 32, 0, 0), "electroshot", "dracometeor", "flashcannon", "protect"),
        slot("rillaboom", "miracleseed", "grassysurge", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "grassyglide", "woodhammer", "fakeout", "uturn"),
        slot("pelipper", "focussash", "drizzle", Nature.MODEST, Stats(32, 0, 2, 32, 0, 0), "hurricane", "weatherball", "tailwind", "protect"),
        slot("incineroar", "sitrusberry", "intimidate", Nature.CAREFUL, Stats(32, 0, 2, 0, 32, 0), "fakeout", "flareblitz", "partingshot", "knockoff"),
    ))
    val sun = Team("t2", "Sun Offense", listOf(slot("kingambit", "blackglasses", "defiant", Nature.ADAMANT, Stats(32, 32, 0, 0, 2, 0), "kowtowcleave", "suckerpunch", "ironhead", "protect")))
}
