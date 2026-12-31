package app.pokihelp.core.domain.brain

import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.feature.teams.megaTeamForm
import java.util.concurrent.ConcurrentHashMap

/*
 * Who really holds a Choice item (owner 2026-12-31: "see which mons normally use choice items rather than just throwing it on mons because
 * it picks up a KO"). A Choice item locks its holder into one move, which no damage count sees, so the app only brings one in where
 * players run it. One the user chose stays.
 */

/** A Choice item is normal on a Pokémon when at least this share of its sets, or of its tournament sets, holds it. */
const val CHOICE_SHARE_MIN = 0.10

/** One tournament team is one player's idea: it takes this many. */
private const val CHOICE_TEAMS_MIN = 2

/** The Choice items [usage] shows as normal; none without usage. */
fun usualChoiceItems(usage: SlotUsage?): Set<String> =
    usage?.items.orEmpty().filter { (item, share) -> item.id in CHOICE_ITEMS && share >= CHOICE_SHARE_MIN }.mapTo(HashSet()) { it.first.id }

/** The Choice items that are normal per species in [context]: on the ladder, in the monthly file or on its tournament teams. */
internal class ChoiceUse(private val context: BrainContext) {
    private val known = ConcurrentHashMap<String, Set<String>>()
    private val onTeams by lazy { context.played.groupBy({ it.speciesId!! }, { it.item }) }

    fun of(speciesId: String): Set<String> = known.getOrPut(speciesId) {
        val species = context.data.speciesById[speciesId]
        val id = if (species?.isMega == true) megaTeamForm(context.data, species) ?: speciesId else speciesId
        val items = onTeams[id].orEmpty()
        val teams = CHOICE_ITEMS.filter { c -> items.count { it == c }.let { it >= CHOICE_TEAMS_MIN && it >= CHOICE_SHARE_MIN * items.size } }
        usualChoiceItems(context.usageFor(id)) + usualChoiceItems((context.usageFor as? SlotUsageLookup)?.fromFile(id)) + teams
    }

    /** [u], [speciesId]'s row, without the Choice items that few run on it: a free place in the list never makes one a suggestion. */
    fun filter(speciesId: String, u: SlotUsage): SlotUsage {
        if (u.items.none { it.first.id in CHOICE_ITEMS }) return u
        val normal = of(speciesId)
        return if (u.items.all { it.first.id !in CHOICE_ITEMS || it.first.id in normal }) u
        else u.copy(items = u.items.filter { it.first.id !in CHOICE_ITEMS || it.first.id in normal })
    }
}
