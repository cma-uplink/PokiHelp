package app.pokihelp.core.domain.builder

import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WHY_ALL_KEPT
import app.pokihelp.core.domain.brain.WHY_ON_TEAM
import app.pokihelp.core.domain.brain.jobBreak
import app.pokihelp.core.domain.brain.whyNot
import app.pokihelp.core.domain.displayName

/*
 * "Choose my own" (spec): any Pokémon the player likes, never blocked, with both sides told honestly. The place and the set come from
 * "Why not this one?"; the lines are the same the app's own picks get. Great fit, a catch or risky is decided from facts (a double weakness
 * shared with the main Pokémon that top foes carry, a clash with the Speed plan, a lost job), not from the grade.
 */

/** This many real catches together make a choice risky; a wrong speed mode alone never does. */
private const val RISKY_CATCHES = 3
/** A drop of the team score past this is a real catch by itself. */
private const val REAL_DROP = 2.0

/** The honest verdict on [speciesId] (a base or Mega form) for the team of [r]; [place] null finds the place that suits it best. */
fun builderOwnChoice(brain: DefaultTeamBrain, r: BuilderRequest, speciesId: String, place: Int? = null, cancel: () -> Unit = {}): OwnVerdict {
    val b = brain
    val slots = sixPlaces(r.slots)
    val name = displayName(b.data, speciesId)
    fun no(text: String) = OwnVerdict(speciesId, OwnFit.CATCH, emptyList(), emptyList(), null, null, null, text)
    // The player's own hand: only what is locked, the main Pokémon and the only speed setter stay when the app looks for the place.
    val hand = r.copy(limit = ChangeLimit.ANY)
    val stays = slots.indices.filterTo(HashSet()) { slots[it].speciesId != null && whyStays(b, slots, it, hand) != null }
    if (place != null && slots.getOrNull(place)?.let(::held) == true) return no("${b.member(slots[place])?.name} is locked in that place: unlock it first")
    val w = whyNot(b, slots, speciesId, place, if (place != null) stays - place else stays, cancel)
    val team = w.slots ?: return no(
        when (w.rule) {
            WHY_ON_TEAM -> "$name is already on the team"
            WHY_ALL_KEPT -> "Every place is locked or protected: unlock one to make room for $name"
            "Not in this format" -> "$name can't be used in this format"
            else -> "No legal set for $name on this team"
        },
    )
    val at = w.replaced!!
    cancel()
    val c = Chooser(b, slots, at, r, cancel)
    val m = b.member(team[at]) ?: return no("No legal set for $name on this team")
    val read = c.reader.read(m)
    val gain = w.after!! - w.before

    val catches = ArrayList(read.catches)
    val replaced = b.member(slots[at])
    if (replaced != null) {
        jobBreak(slots, at, team[at], b::member)?.let { catches += Catch(Weight.REAL, "catch:job", "$it, and $name takes its place", 4.0) }
        if (gain < -0.05) {
            val lost = w.loses.firstOrNull()?.text?.let(::plainKo)
            catches += Catch(if (gain <= -REAL_DROP) Weight.REAL else Weight.MINOR, "catch:cost", "Costs the team ${oneDecimal(-gain)} points in ${replaced.name}'s place" + (lost?.let { ". Gives up: ${it.removePrefix("Their ").removePrefix("their ")}" } ?: ""), 0.0)
        }
    }
    val sorted = catches.sortedByDescending { it.weight }
    val real = sorted.count { it.weight == Weight.REAL }
    val good = read.good.ifEmpty { listOf(Reason("own:taste", "The numbers show no strong point here. If you know how to play it, that is your edge", 0.0, Tone.INFO)) }
    val fit = when {
        sorted.any { it.weight == Weight.HEAVY } || real >= RISKY_CATCHES -> OwnFit.RISKY
        real > 0 -> OwnFit.CATCH
        read.help >= 0.2 || read.fill >= 0.1 || read.modeHelp > 0.0 || gain > 0 && replaced != null -> OwnFit.GREAT
        else -> OwnFit.CATCH
    }
    val shown = sorted.map { it.reason }.take(CATCH_LINES + 1)
        .ifEmpty { if (fit == OwnFit.CATCH) listOf(Reason("own:little", "It adds little here: it covers none of the gaps your team still has", 0.0, Tone.WARN)) else emptyList() }
    return OwnVerdict(speciesId, fit, good, shown, at, team, gain)
}
