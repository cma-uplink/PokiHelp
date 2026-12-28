package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.damage.FakeOutStop
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.QUICK_GUARD
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WEATHER_NEGATE
import app.pokihelp.core.domain.damage.WIDE_GUARD
import app.pokihelp.core.domain.damage.alwaysIgnoresRedirection
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.fieldSetterOrder
import app.pokihelp.core.domain.damage.fieldWarTie
import app.pokihelp.core.domain.damage.goodAsGoldBlocks
import app.pokihelp.core.domain.damage.ignoresRedirection
import app.pokihelp.core.domain.damage.isPowder
import app.pokihelp.core.domain.damage.powderBlock
import app.pokihelp.core.domain.damage.quickGuardBlocks
import app.pokihelp.core.domain.damage.wideGuardBlocks
import app.pokihelp.feature.teams.abilityIds

/**
 * Short battle notes for one bring against their team (wave 2, items 2 and 3): what each side's mechanics do to the other.
 * Priority blockers (Armor Tail, Queenly Majesty, Dazzling, Psychic Terrain), Trick Room against a fast plan, the weather and
 * terrain war (the slower setter's field stays when both come in together), Intimidate and the abilities it powers up, and
 * Pokémon Fake Out cannot flinch, then side guards (Wide Guard, Quick Guard), status moves that fail (Good as Gold, powder on Grass
 * types, Overcoat and Safety Goggles) and redirection their Pokémon ignore. Plain words, one fact per line; the planner and the Meta
 * check show them as they are. Every rule comes from its core/domain/damage file.
 */

/** Abilities that stop priority moves aimed at their holder's side. */
private val NOTE_PRIORITY_BLOCKERS = PRIORITY_BLOCKERS

/** Abilities that cancel weather while their holder is in. */
private val NOTE_WEATHER_CANCEL = WEATHER_NEGATE

/** Targets that aim at the other side's Pokémon: a priority move with one of these is stopped by a blocker. */
private val NOTE_FOE_TARGETS = setOf("normal", "adjacentFoe", "allAdjacent", "allAdjacentFoes", "any", "randomNormal")

/** Moves that stop a Trick Room setter before it moves (besides Fake Out). */
private val NOTE_TR_STOPPERS = listOf("taunt", "imprison")

/** How many notes a plan shows at most. */
const val MATCH_NOTES_MAX = 4

private fun Member.abilityName(data: GameData): String = ability?.let { data.abilitiesById[it]?.name } ?: ""

/** Its priority moves that aim at foes ([effectivePriority] at full HP: Prankster status moves, Gale Wings Flying moves, Triage heals). */
internal fun priorityMoves(m: Member): List<Move> = m.moves.filter { mv ->
    mv.target in NOTE_FOE_TARGETS && effectivePriority(mv, m.ability, 100.0, Terrain.NONE) > 0
}

/** [m]'s ability when it is a blocker; with no ability chosen yet, a blocker it may have. Second: whether it is only possible. */
private fun blockerOf(m: Member): Pair<String, Boolean>? {
    m.ability?.let { return if (it in NOTE_PRIORITY_BLOCKERS) it to false else null }
    return abilityIds(m.form).firstOrNull { it in NOTE_PRIORITY_BLOCKERS }?.let { it to true }
}

private fun names(ms: List<Member>): String = inWordsNote(ms.map { it.name })

private fun inWordsNote(list: List<String>): String = if (list.size < 2) list.joinToString() else list.dropLast(1).joinToString() + " and " + list.last()

private fun moveNames(moves: List<Move>, max: Int = 2): String = inWordsNote(moves.map { it.name }.distinct().take(max))


/** Psychic Terrain on [m]'s side: Psychic Surge, or the move. */
private fun setsPsychicTerrain(m: Member) = m.sets.containsKey(FieldKind.PSYCHIC)

/**
 * The notes for [bring] (the Pokémon you bring) against [theirs] (their team, builds given or guessed), most important first,
 * at most [max]. Empty when nothing stands out.
 */
fun matchNotes(data: GameData, bring: List<Member>, theirs: List<Member>, max: Int = MATCH_NOTES_MAX): List<Reason> {
    if (bring.isEmpty() || theirs.isEmpty()) return emptyList()
    val notes = mutableListOf<Reason>()
    notes += priorityNotes(data, bring, theirs)
    trickRoomNote(bring, theirs)?.let { notes += it }
    fieldNotes(data, bring, theirs).let { notes += it }
    intimidateNotes(data, bring, theirs).let { notes += it }
    fakeOutNote(data, bring, theirs)?.let { notes += it }
    notes += guardNotes(bring, theirs)
    notes += statusNotes(data, bring, theirs)
    notes += redirectNotes(data, bring, theirs)
    return notes.take(max)
}

/** Their blockers against your priority, Psychic Terrain, Prankster into Dark types, and your blockers against their priority. */
private fun priorityNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val out = mutableListOf<Reason>()
    val mine = bring.flatMap { m -> priorityMoves(m).map { m to it } }
    if (mine.isNotEmpty()) {
        // A known blocker before one it may only have.
        val blocker = theirs.mapNotNull { t -> blockerOf(t)?.let { t to it } }.minByOrNull { if (it.second.second) 1 else 0 }
        val moves = moveNames(mine.map { it.second })
        if (blocker != null) {
            val (t, b) = blocker
            val ability = data.abilitiesById[b.first]?.name ?: b.first
            out += if (b.second) Reason("note:block:maybe:${t.id}", "Their ${t.name} may have $ability: it blocks your $moves", 0.0, Tone.WARN)
            else Reason("note:block:${t.id}", "Their ${t.name}'s $ability blocks your $moves", 0.0, Tone.WARN)
        } else theirs.firstOrNull(::setsPsychicTerrain)?.let { t ->
            out += Reason("note:psychic:${t.id}", "Their ${t.name}'s Psychic Terrain blocks your $moves on grounded targets", 0.0, Tone.WARN)
        } ?: theirs.firstOrNull { QUICK_GUARD in it.moveIds }?.let { t ->
            // Quick Guard stops every priority move aimed at its side for the turn (quickGuardBlocks).
            val stopped = mine.filter { (m, mv) -> quickGuardBlocks(mv, effectivePriority(mv, m.ability, 100.0, Terrain.NONE)) }.map { it.second }
            if (stopped.isNotEmpty()) out += Reason("note:quickguard:${t.id}", "Their ${t.name}'s Quick Guard blocks your ${moveNames(stopped)} for a turn", 0.0, Tone.WARN)
        }
        // Prankster status moves fail on Dark types (when the Prankster boost is what makes them priority).
        val prankster = bring.firstOrNull { m -> m.ability == "prankster" && m.moves.any { it.category == "Status" && it.target in NOTE_FOE_TARGETS } }
        val dark = theirs.filter { "Dark" in it.types }
        if (prankster != null && dark.isNotEmpty() && blocker == null) {
            out += Reason("note:prankster:${prankster.id}", "Your ${prankster.name}'s Prankster moves fail on their ${names(dark.take(2))}", 0.0, Tone.WARN)
        }
    }
    val theirsPriority = theirs.flatMap(::priorityMoves)
    val myBlocker = bring.firstOrNull { it.ability in NOTE_PRIORITY_BLOCKERS }
    if (theirsPriority.isNotEmpty() && myBlocker != null) {
        out += Reason("note:myblock:${myBlocker.id}", "Your ${myBlocker.name}'s ${myBlocker.abilityName(data)} blocks their ${moveNames(theirsPriority)}", 0.0, Tone.GOOD)
    }
    return out
}

/** Their Trick Room against your plan, or yours against their stoppers and Tailwind. */
private fun trickRoomNote(bring: List<Member>, theirs: List<Member>): Reason? {
    val plan = speedPlan(bring)
    val theirSetter = theirs.firstOrNull { Role.TRICK_ROOM in it.roles }
    if (theirSetter != null && plan != SpeedPlan.TRICK_ROOM) {
        val key = "note:tr:${theirSetter.id}"
        val who = "Their ${theirSetter.name} sets Trick Room"
        if (bring.any { Role.TRICK_ROOM in it.roles }) return Reason(key, "$who: setting yours while it is up ends it", 0.0, Tone.WARN)
        bring.firstNotNullOfOrNull { m -> m.moves.firstOrNull { it.id in NOTE_TR_STOPPERS }?.let { m to it } }?.let { (m, mv) ->
            return Reason(key, "$who: ${mv.name} it with ${m.name} on turn 1", 0.0, Tone.WARN)
        }
        val fakeOut = bring.firstOrNull { Role.FAKE_OUT in it.roles }
        // A setter with a blocker of its own stops Fake Out (another blocker only does while it stands beside it), as does
        // their Psychic Terrain on a grounded setter; a Ghost-type setter takes nothing and one that can't flinch shrugs it off.
        val shielded = fakeOut != null && fakeOutStopOn(fakeOut, theirSetter) != null || (theirSetter.grounded && theirs.any(::setsPsychicTerrain))
        if (fakeOut != null && !shielded) {
            return Reason(key, "$who: Fake Out it with ${fakeOut.name} on turn 1", 0.0, Tone.WARN)
        }
        return Reason(key, "$who: hit it hard on turn 1", 0.0, Tone.WARN)
    }
    if (plan == SpeedPlan.TRICK_ROOM) {
        val stoppers = theirs.filter { t -> Role.FAKE_OUT in t.roles || t.moves.any { it.id == "taunt" } }
        val myBlocker = bring.any { it.ability in NOTE_PRIORITY_BLOCKERS }
        // Your blocker stops Fake Out and a Prankster Taunt; the note above names it.
        val live = stoppers.filter { t -> !myBlocker || (Role.FAKE_OUT !in t.roles && t.ability != "prankster") }
        if (live.isNotEmpty()) return Reason("note:trstop:${live.first().id}", "Their ${names(live.take(2))} can stop your Trick Room", 0.0, Tone.WARN)
        theirs.firstOrNull { Role.TAILWIND in it.roles }?.let { t ->
            return Reason("note:trtw:${t.id}", "Under your Trick Room, their ${t.name}'s Tailwind makes them slower", 0.0, Tone.GOOD)
        }
    }
    return null
}

/**
 * The weather war and the terrain war (the setter whose ability goes last keeps its field when both lead: the slower one, or a Mega
 * setter, which goes when it Mega Evolves; [fieldSetterOrder]), and weather cancelled by Cloud Nine or Air Lock.
 */
private fun fieldNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val out = mutableListOf<Reason>()
    for (weather in listOf(true, false)) {
        fun setter(side: List<Member>) = side.firstNotNullOfOrNull { m -> FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it.weather == weather }?.let { m to it } }
        val mine = setter(bring) ?: continue
        val their = setter(theirs) ?: continue
        if (mine.second == their.second) continue
        val war = if (weather) "Weather war" else "Terrain war"
        val key = "note:${if (weather) "weather" else "terrain"}:${mine.first.id}:${their.first.id}"
        val speed = { m: Member -> m.speed }
        val mega = { m: Member -> m.isMega }
        // Before it evolves it goes by its species: "your Charizard Mega Evolves after both are out".
        val why = { m: Member -> "${displayName(m.species)} ${if (m.isMega) "Mega Evolves after both are out" else "is slower"}" }
        out += when {
            fieldWarTie(mine.first, their.first, speed, mega) -> Reason(key, "$war with their ${their.first.name}: a Speed tie decides it", 0.0, Tone.WARN)
            fieldSetterOrder(listOf(mine.first, their.first), speed, mega).last() === mine.first ->
                Reason(key, "$war: your ${why(mine.first)}, so your ${mine.second.label} stays if both lead", 0.0, Tone.GOOD)
            else -> Reason(key, "$war: their ${why(their.first)}, so their ${their.second.label} stays if both lead", 0.0, Tone.WARN)
        }
    }
    val usesWeather = bring.any { m -> m.sets.keys.any { it.weather } || m.uses.keys.any { it.weather } }
    theirs.firstOrNull { it.ability in NOTE_WEATHER_CANCEL }?.takeIf { usesWeather }?.let { t ->
        out += Reason("note:cancel:${t.id}", "Their ${t.name}'s ${t.abilityName(data)} stops your weather while it is in", 0.0, Tone.WARN)
    }
    return out
}

/** Their Intimidate against your physical attackers (or powering up your Defiant or Competitive), and yours into theirs. */
private fun intimidateNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val out = mutableListOf<Reason>()
    theirs.firstOrNull { it.ability == INTIMIDATE }?.let { t ->
        val punished = bring.filter { it.ability in INTIMIDATE_PUNISHERS }
        val hit = bring.filter { it.physical && it.coverage.isNotEmpty() && it.ability !in INTIMIDATE_PROOF && it.ability !in INTIMIDATE_PUNISHERS }
        when {
            punished.isNotEmpty() -> out += Reason("note:intim:up:${t.id}", "Their ${t.name}'s Intimidate powers up your ${punished.first().name} (${punished.first().abilityName(data)})", 0.0, Tone.GOOD)
            hit.size >= 2 -> out += Reason("note:intim:${t.id}", "Their ${t.name}'s Intimidate weakens your ${names(hit.take(2))}", 0.0, Tone.WARN)
        }
    }
    bring.firstOrNull { it.ability == INTIMIDATE }?.let { m ->
        theirs.firstOrNull { it.ability in INTIMIDATE_PUNISHERS }?.let { t ->
            out += Reason("note:myintim:${t.id}", "Your ${m.name}'s Intimidate powers up their ${t.name} (${t.abilityName(data)})", 0.0, Tone.WARN)
        }
    }
    return out
}

/** Their Pokémon your Fake Out does nothing to (Ghost types) or cannot flinch (Inner Focus, Shield Dust, Covert Cloak). */
private fun fakeOutNote(data: GameData, bring: List<Member>, theirs: List<Member>): Reason? {
    val fakers = bring.filter { Role.FAKE_OUT in it.roles }
    if (fakers.isEmpty()) return null
    // Scrappy and Mind's Eye let Normal moves hit Ghost types (fakeOutStop): a foe counts when every Fake Out user meets the same wall.
    fun all(t: Member, stop: FakeOutStop) = fakers.all { fakeOutStopOn(it, t) == stop }
    val ghost = theirs.filter { all(it, FakeOutStop.GHOST) }
    val steady = theirs.filter { it !in ghost && all(it, FakeOutStop.NO_FLINCH) }
    if (ghost.isEmpty() && steady.isEmpty()) return null
    val parts = listOfNotNull(
        ghost.takeIf { it.isNotEmpty() }?.let { "does nothing to their ${names(it.take(2))}" },
        steady.takeIf { it.isNotEmpty() }?.let { s ->
            val why = s.first().let { if (it.slot.item == "covertcloak") data.itemsById["covertcloak"]?.name ?: "Covert Cloak" else it.abilityName(data) }
            "can't flinch their ${s.first().name} ($why)"
        },
    )
    return Reason("note:fakeout:${(ghost + steady).first().id}", "Fake Out ${parts.joinToString(" and ")}", 0.0, Tone.INFO)
}

/** Their Wide Guard against your spread attacks ([wideGuardBlocks]); Quick Guard is a priority note. */
private fun guardNotes(bring: List<Member>, theirs: List<Member>): List<Reason> {
    val guard = theirs.firstOrNull { WIDE_GUARD in it.moveIds } ?: return emptyList()
    val spread = bring.flatMap { m -> m.damaging.filter(::wideGuardBlocks) }
    if (spread.isEmpty()) return emptyList()
    return listOf(Reason("note:wideguard:${guard.id}", "Their ${guard.name}'s Wide Guard blocks your ${moveNames(spread)} for a turn", 0.0, Tone.WARN))
}

/**
 * Your status moves that fail on one of theirs: Good as Gold stops Taunt, Encore, Thunder Wave, Will-O-Wisp and Spore aimed at it
 * ([goodAsGoldBlocks]); Spore and the other powder moves do nothing to Grass types, Overcoat and Safety Goggles ([powderBlock]).
 * Rage Powder is a redirection note.
 */
private fun statusNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val out = mutableListOf<Reason>()
    val status = bring.flatMap { m -> m.status.map { m to it } }
    theirs.firstNotNullOfOrNull { t -> status.filter { (m, mv) -> goodAsGoldBlocks(mv, t.ability, m.ability) }.map { it.second }.takeIf { it.isNotEmpty() }?.let { t to it } }
        ?.let { (t, moves) -> out += Reason("note:gold:${t.id}", "Their ${t.name}'s ${t.abilityName(data)} blocks your ${moveNames(moves)}", 0.0, Tone.WARN) }
    val powder = status.filter { (_, mv) -> isPowder(mv) && mv.target in NOTE_FOE_TARGETS }
    if (powder.isNotEmpty()) {
        val safe = theirs.filter { t -> powder.all { (m, mv) -> powderBlock(mv, t.types, t.ability, t.slot.item, m.ability) != null } }
        if (safe.isNotEmpty()) {
            out += Reason("note:powder:${safe.first().id}", "Your ${moveNames(powder.map { it.second })} can't touch their ${names(safe.take(2))} (${powderWhy(data, safe.first())})", 0.0, Tone.WARN)
        }
    }
    return out
}

/** "Grass type", "Overcoat" or "Safety Goggles": why powder moves miss [t]. */
private fun powderWhy(data: GameData, t: Member): String = when {
    "Grass" in t.types -> "Grass type"
    t.slot.item == "safetygoggles" -> data.itemsById["safetygoggles"]?.name ?: "Safety Goggles"
    else -> t.abilityName(data)
}

/**
 * Their Pokémon your Follow Me or Rage Powder can't pull: Stalwart and Propeller Tail always ignore it, Snipe Shot too
 * ([alwaysIgnoresRedirection]); Rage Powder, a powder move, misses Grass types, Overcoat and Safety Goggles ([powderBlock]).
 */
private fun redirectNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val redirector = bring.firstOrNull { Role.REDIRECTION in it.roles } ?: return emptyList()
    val move = redirector.moves.first { it.id in REDIRECT_MOVES }
    fun aimsPast(t: Member) = t.moves.firstOrNull { ignoresRedirection(it, null) }
    val ignore = theirs.filter { t -> alwaysIgnoresRedirection(t.ability) || aimsPast(t) != null || isPowder(move) && powderBlock(move, t.types, t.ability, t.slot.item) != null }
    if (ignore.isEmpty()) return emptyList()
    val t = ignore.first()
    val why = when {
        alwaysIgnoresRedirection(t.ability) -> t.abilityName(data)
        aimsPast(t) != null -> aimsPast(t)!!.name
        else -> powderWhy(data, t)
    }
    return listOf(Reason("note:redirect:${t.id}", "Your ${redirector.name}'s ${move.name} can't pull their ${names(ignore.take(2))} ($why)", 0.0, Tone.WARN))
}
