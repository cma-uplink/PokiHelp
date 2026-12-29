package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.meta.SAMPLE_LABEL
import app.pokihelp.core.designsystem.KoBand
import app.pokihelp.core.designsystem.components.StatusTone
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.damage.verdict
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.calc.MAX_HITS
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.abilityOf
import app.pokihelp.feature.calc.formatRange
import app.pokihelp.feature.meta.dateText
import app.pokihelp.feature.pro.monthText
import app.pokihelp.feature.speed.Order
import app.pokihelp.feature.speed.orderOf
import app.pokihelp.feature.teams.Hit
import app.pokihelp.feature.teams.Matchup

/** Where the foe's set comes from, as the summary sentence names it. */
internal enum class SetOrigin(val words: String) {
    USAGE("most common set"), BUILD("hard-hitting build"), TEAM("its team's set"), EDITED("your changes"),
}

/** [foe]'s set origin: the player's changes, a chosen team's own set ([inTeam]), the most used real set, or the typical build. */
internal fun setOrigin(foe: Foe, inTeam: Boolean): SetOrigin = when {
    foe.edited -> SetOrigin.EDITED
    inTeam -> SetOrigin.TEAM
    foe.fromUsage -> SetOrigin.USAGE
    else -> SetOrigin.BUILD
}

/** The foe's item, ability and nature, as the set line ([setLine]) names them. */
internal fun setParts(data: GameData, foe: Foe): List<String> = setLine(data, foe).split(" · ")

/** "most common set (Floettite, Flower Veil, Modest)". */
internal fun setPhrase(origin: SetOrigin, parts: List<String>): String =
    origin.words + parts.takeIf { it.isNotEmpty() }?.joinToString(", ", " (", ")").orEmpty()

/**
 * What changes [side]'s Speed beside its stats, by the Speed tab's rules ([app.pokihelp.core.domain.damage.finalSpeed]): Iron Ball, Choice
 * Scarf, or a weather or terrain ability in its weather or terrain. Null when nothing does.
 */
internal fun speedCause(data: GameData, side: Side, field: Field): String? {
    val ability = abilityOf(side, data.speciesById.getValue(side.speciesId))
    return when {
        side.item == "ironball" -> "Iron Ball"
        side.item == "choicescarf" -> "Choice Scarf"
        doublesSpeedIn(ability, field.weather) || ability == "surgesurfer" && field.terrain == Terrain.ELECTRIC -> data.abilitiesById[ability]?.name ?: ability
        else -> null
    }
}

/**
 * Who moves first with the moves the duel picks: "Garchomp moves first, 169 vs 154", with Trick Room and what changes either Speed in
 * brackets ("(Trick Room, Iron Ball)"); "Incineroar moves first with Fake Out (priority)" when priority turns the Speed order round;
 * "speed tie at 154". [mineCause], [foeCause]: [speedCause] of each side.
 */
internal fun speedPhrase(d: DamageDuel, mineCause: String? = null, foeCause: String? = null): String {
    val order = d.verdict.order
    if (order == Order.TIE) return "speed tie at ${d.mySpeed}"
    val first = order == Order.FIRST
    val who = displayName(if (first) d.verdict.species else d.foe)
    if (orderOf(d.mySpeed, d.foeSpeed, reversed = d.trickRoom) != order) {
        val move = (if (first) d.verdict.mine else d.verdict.theirs)?.move?.name
        if (move != null) return "$who moves first with $move (priority)"
    }
    val (a, b) = if (first) d.mySpeed to d.foeSpeed else d.foeSpeed to d.mySpeed
    val why = listOfNotNull("Trick Room".takeIf { d.trickRoom }, if (first) mineCause else foeCause, if (first) foeCause else mineCause).distinct()
    return "$who moves first, $a vs $b" + if (why.isEmpty()) "" else why.joinToString(", ", " (", ")")
}

/** The sentence under the two rows: "Mega Floette · most common set (Floettite, Flower Veil, Modest) · Garchomp moves first, 169 vs 154". */
internal fun damageSummary(foeName: String, set: String, speed: String?): String = listOfNotNull(foeName, set, speed).joinToString(" · ")

/** The muted caption under the summary: where the sets come from and how fresh they are ("Battle data · 25 Dec", "Smogon · Nov 2026"). */
internal fun sourceCaption(foes: Foes): String = when (foes) {
    is Foes.Team -> "Sets from ${foes.name.ifBlank { "the chosen team" }}"
    else -> {
        val top = foes as Foes.Top
        when {
            top.updated != null -> "Battle data · ${dateText(top.updated)}"
            top.label == null || top.label == SAMPLE_LABEL -> "Sample sets, not real usage"
            top.usage != null -> "${top.label} · ${monthText(top.usage.month)}"
            else -> top.label
        }
    }
}

private fun turns(n: Int) = if (n == 1) "1 turn" else "$n turns"

/**
 * The one-line verdict above the attacks with its status mark: "Garchomp KOs first, in 2 turns" (✓), "Sneasler KOs in 1 turn,
 * Garchomp needs 2" (!), a Speed tie that decides it (▲), or neither KOs (no mark).
 */
internal fun verdictLine(d: DamageDuel): Pair<StatusTone, String> {
    val me = displayName(d.verdict.species)
    val foe = displayName(d.foe)
    val (m, t) = d.mineTurns to d.theirsTurns
    if (m == null && t == null) return StatusTone.NEUTRAL to "Neither KOs within $MAX_HITS turns"
    if (d.verdict.matchup == Matchup.SPEED_TIE) return StatusTone.WARN to "Speed tie decides it: KO in ${turns(m ?: t!!)}"
    val won = d.verdict.matchup == Matchup.WINS
    val (winner, loser) = if (won) me to foe else foe to me
    val w = (if (won) m else t) ?: return StatusTone.BAD to "$foe wins this one"
    val l = if (won) t else m
    val text = when {
        l == null -> "$winner KOs in ${turns(w)}; $loser has no KO"
        l == w -> "$winner KOs first, in ${turns(w)}"
        else -> "$winner KOs in ${turns(w)}, $loser needs $l"
    }
    return (if (won) StatusTone.GOOD else StatusTone.BAD) to text
}

/**
 * The colour step of an attack's bar: a likely OHKO (half the rolls or more) is the danger red, a likely 2HKO amber, slower the quiet
 * sand. Null for an attack that does nothing here (no bar).
 */
internal fun koBand(hit: Hit): KoBand? = when {
    hit.damage.effectiveness == 0.0 -> null
    hit.uses == 1 -> KoBand.OHKO
    hit.uses == 2 -> KoBand.TWO_HKO
    else -> KoBand.THREE_PLUS
}

/** The engine's KO words for an attack: "Guaranteed 2HKO", "73.4% chance to OHKO", "Not a KO within 5 hits". */
internal fun koWords(hit: Hit): String = verdict(hit.ko, MAX_HITS)

/** What a row says under its bar: the KO words, then effectiveness (not "Neutral"), priority, accuracy and a catch; or why it does nothing. */
internal fun rowNotes(l: DamageLine): List<String> {
    val d = l.hit.damage
    if (d.effectiveness == 0.0) return lineNotes(l)
    return listOfNotNull(
        koWords(l.hit),
        // Owner 2026-12-26: a 155% hit that reads "2HKO" needs its reason on the row.
        d.takeIf { it.holdsOn }?.let { if (it.sturdy) "Sturdy holds at 1 HP" else "Focus Sash holds at 1 HP" },
        effectWords(d.effectiveness).takeIf { d.effectiveness != 1.0 },
        l.priority.takeIf { it != 0 }?.let { "priority ${if (it > 0) "+$it" else "−${-it}"}" },
        d.accuracy?.takeIf { it < 100 }?.let { "$it% accurate" },
        l.hit.catch,
    )
}

/** How many of this attack KO, from any luck to the worst: "2 hits", "4 or 5 hits", "4+ hits" when five may not be enough. */
internal fun hitsWords(l: DamageLine): String = when {
    !l.sure -> "${l.fewest}+ hits"
    l.fewest == l.most -> if (l.most == 1) "1 hit" else "${l.most} hits"
    l.most == l.fewest + 1 -> "${l.fewest} or ${l.most} hits"
    else -> "${l.fewest} to ${l.most} hits"
}

/** What the number at a row's end needs beside it: what keeps the target standing, a catch, then the spread and item multipliers. */
internal fun rowNote(l: DamageLine): String = listOfNotNull(
    l.hit.damage.takeIf { it.holdsOn }?.let { if (it.sturdy) "Sturdy holds" else "Focus Sash holds" }, l.hit.catch, SPREAD_NOTE.takeIf { l.spread }, itemNote(l),
).joinToString(" · ")

/** "item ×1.5": Knock Off while the target holds an item it can lose. */
internal fun itemNote(l: DamageLine): String? = l.hit.damage.effects.firstOrNull { it.id == "knockoff" }?.let { "item ${it.note}" }

/** The note at a spread attack's end: it does three quarters when it hits both foes. */
internal const val SPREAD_NOTE = "spread ×0.75"

/** TalkBack's one sentence for an attack row. */
internal fun moveRowSpoken(l: DamageLine): String {
    val d = l.hit.damage
    val head = "${l.hit.move.name}, ${l.hit.move.type}, ${l.hit.move.category}"
    if (d.effectiveness == 0.0) return "$head: ${rowNotes(l).joinToString(", ")}."
    return "$head: ${formatRange(d.minPercent, d.maxPercent).replace("–", " to ")}, ${rowNotes(l).joinToString(", ")}" +
        (if (l.spread) ", spread move, three quarters damage" else "") + "."
}
