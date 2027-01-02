package app.pokihelp.core.domain.brain

import app.pokihelp.RealData
import app.pokihelp.core.data.OwnedEntry
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.data.meta.parseUsageFile
import app.pokihelp.core.data.sample.MetaTeam
import app.pokihelp.core.data.sample.SampleRepository
import app.pokihelp.core.domain.Nature
import java.io.File

/** Shared fixtures for the engine tests: real data, the sample meta teams and a cached brain per context. */
object BrainFixtures {
    val data = RealData.data
    val meta: List<MetaTeam> by lazy { SampleRepository { File("src/main/assets/sample/$it").readText() }.metaTeams() }
    val sun get() = meta[0].slots
    private val brains = HashMap<Triple<Boolean, List<OwnedEntry>, Boolean>, DefaultTeamBrain>()

    /** A brain; the default ones are shared across tests so the lazy caches warm once. */
    fun brain(doubles: Boolean = true, owned: List<OwnedEntry> = emptyList(), withMeta: Boolean = true): DefaultTeamBrain =
        synchronized(brains) { brains.getOrPut(Triple(doubles, owned, withMeta)) { DefaultTeamBrain(BrainContext(data, doubles, owned, if (withMeta) meta else emptyList())) } }

    fun fresh(doubles: Boolean = true, owned: List<OwnedEntry> = emptyList()) = DefaultTeamBrain(BrainContext(data, doubles, owned, meta))

    private val usageBrains = HashMap<Boolean, DefaultTeamBrain>()

    /** A cached brain that reads the bundled Smogon usage file (no live sets), with the sample meta teams. */
    fun usageBrain(doubles: Boolean = true): DefaultTeamBrain = synchronized(usageBrains) {
        usageBrains.getOrPut(doubles) {
            val inputs = UsageInputs(parseUsageFile(File("src/test/resources/meta/usage-2026-11.json").readText()), null, null)
            DefaultTeamBrain(BrainContext(data, doubles, emptyList(), meta, usageFor = SlotUsageLookup(inputs, doubles, data)))
        }
    }

    /** A slot with slot-0 ability, Hardy, no SP unless given. */
    fun mon(id: String, vararg moves: String, item: String? = null, nature: Nature = Nature.HARDY, sp: Stats = Stats.ZERO, ability: String? = null) =
        TeamSlot(id, ability ?: data.speciesById.getValue(id).abilities.slot0, item, nature, sp, moves.toList() + List(4 - moves.size) { null })

    fun six(vararg slots: TeamSlot): List<TeamSlot> = slots.toList() + List(6 - slots.size) { TeamSlot() }

    /** The design review's imported "Team 1": no Stat Points spent, no item on Talonflame, Knock Off and Body Press they can't learn. */
    val reviewTeam1 = listOf(
        mon("incineroar", "fakeout", "flareblitz", "knockoff", "partingshot", item = "sitrusberry", nature = Nature.ADAMANT, ability = "intimidate"),
        mon("garchomp", "earthquake", "dragonclaw", "rockslide", "protect", item = "choicescarf", nature = Nature.JOLLY, ability = "roughskin"),
        mon("kingambit", "kowtowcleave", "suckerpunch", "ironhead", "protect", item = "blackglasses", nature = Nature.ADAMANT, ability = "defiant"),
        mon("talonflame", "bravebird", "tailwind", "willowisp", "protect", nature = Nature.JOLLY, ability = "galewings"),
        mon("pelipper", "hurricane", "weatherball", "tailwind", "protect", item = "focussash", nature = Nature.BOLD, ability = "drizzle"),
        mon("archaludon", "electroshot", "flashcannon", "dracometeor", "bodypress", item = "assaultvest", nature = Nature.MODEST, ability = "stamina"),
    )
}
