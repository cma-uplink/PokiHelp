package app.pokihelp.feature.teams

import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.Team
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.Nature

/** Jolly 32 Atk / 32 Spe Weavile with Triple Axel and Ice Shard: 194 Speed. */
val weavileSlot = TeamSlot(
    speciesId = "weavile", nature = Nature.JOLLY, sp = Stats(0, 32, 0, 0, 0, 32),
    moves = listOf("tripleaxel", "iceshard", null, null),
)

/** Hardy 0 SP Snorlax with a Choice Scarf and only Protect: 50 Speed, 75 with the Scarf; no damaging move. */
val snorlaxSlot = TeamSlot(speciesId = "snorlax", item = "choicescarf", moves = listOf("protect", null, null, null))

/** A six-slot team with [slots] first and empty slots after. */
fun teamOf(vararg slots: TeamSlot) = Team("t", "Test", slots.toList() + List(6 - slots.size) { TeamSlot() })
