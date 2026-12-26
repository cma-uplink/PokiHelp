package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.feature.teams.abilityIds

/**
 * Short battle notes for one bring against their team (wave 2, items 2 and 3): what each side's mechanics do to the other.
 * Priority blockers (Armor Tail, Queenly Majesty, Dazzling, Psychic Terrain), Trick Room against a fast plan, the weather and
 * terrain war (the slower setter's field stays when both come in together), Intimidate and the abilities it powers up, and
 * Pokémon Fake Out cannot flinch. Plain words, one fact per line; the planner and the Meta check show them as they are.
 */

/** Abilities that stop priority moves aimed at their holder's side. */
private val NOTE_PRIORITY_BLOCKERS = setOf("armortail", "queenlymajesty", "dazzling")

/** Abilities that cancel weather while their holder is in. */
private val NOTE_WEATHER_CANCEL = setOf("cloudnine", "airlock")

/** Targets that aim at the other side's Pokémon: a priority move with one of these is stopped by a blocker. */
private val NOTE_FOE_TARGETS = setOf("normal", "adjacentFoe", "allAdjacent", "allAdjacentFoes", "any", "randomNormal")

/** Moves that stop a Trick Room setter before it moves (besides Fake Out). */
private val NOTE_TR_STOPPERS = listOf("taunt", "imprison")

/** How many notes a plan shows at most. */
const val MATCH_NOTES_MAX = 4

private fun Member.abilityName(data: GameData): String = ability?.let { data.abilitiesById[it]?.name } ?: ""

/** Its priority moves that aim at foes: positive-priority moves, Prankster status moves and Gale Wings Flying moves (at full HP). */
internal fun priorityMoves(m: Member): List<Move> = m.moves.filter { mv ->
    if (mv.target !in NOTE_FOE_TARGETS) return@filter false
    mv.priority > 0 || (m.ability == "prankster" && mv.category == "Status") || (m.ability == "galewings" && mv.type == "Flying")
}

/** [m]'s ability when it is a blocker; with no ability chosen yet, a blocker it may have. Second: whether it is only possible. */
private fun blockerOf(m: Member): Pair<String, Boolean>? {
    m.ability?.let { return if (it in NOTE_PRIORITY_BLOCKERS) it to false else null }
    return abilityIds(m.form).firstOrNull { it in NOTE_PRIORITY_BLOCKERS }?.let { it to true }
}

private fun names(ms: List<Member>): String = inWordsNote(ms.map { it.name })

private fun inWordsNote(list: List<String>): String = if (list.size < 2) list.joinToString() else list.dropLast(1).joinToString() + " and " + list.last()

private fun moveNames(moves: List<Move>, max: Int = 2): String = inWordsNote(moves.map { it.name }.distinct().take(max))

/** Inner Focus, Shield Dust or a Covert Cloak: Fake Out still hits but does not flinch. */
private fun cannotFlinch(m: Member) = m.ability == "innerfocus" || m.ability == "shielddust" || m.slot.item == "covertcloak"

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
        // their Psychic Terrain on a grounded setter, and a setter that can't flinch shrugs it off.
        val shielded = blockerOf(theirSetter)?.second == false || (theirSetter.grounded && theirs.any(::setsPsychicTerrain)) || cannotFlinch(theirSetter)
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

/** The weather war and the terrain war (the slower setter's field stays when both lead), and weather cancelled by Cloud Nine or Air Lock. */
private fun fieldNotes(data: GameData, bring: List<Member>, theirs: List<Member>): List<Reason> {
    val out = mutableListOf<Reason>()
    for (weather in listOf(true, false)) {
        fun setter(side: List<Member>) = side.firstNotNullOfOrNull { m -> FIELD_SETTER_ABILITIES[m.ability]?.takeIf { it.weather == weather }?.let { m to it } }
        val mine = setter(bring) ?: continue
        val their = setter(theirs) ?: continue
        if (mine.second == their.second) continue
        val war = if (weather) "Weather war" else "Terrain war"
        val key = "note:${if (weather) "weather" else "terrain"}:${mine.first.id}:${their.first.id}"
        out += when {
            mine.first.speed < their.first.speed ->
                Reason(key, "$war: your ${mine.first.name} is slower, so your ${mine.second.label} stays if both lead", 0.0, Tone.GOOD)
            mine.first.speed > their.first.speed ->
                Reason(key, "$war: their ${their.first.name} is slower, so their ${their.second.label} stays if both lead", 0.0, Tone.WARN)
            else -> Reason(key, "$war with their ${their.first.name}: a Speed tie decides it", 0.0, Tone.WARN)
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
    // Scrappy and Mind's Eye let Normal moves hit Ghost types.
    val scrappy = fakers.all { it.ability == "scrappy" || it.ability == "mindseye" }
    val ghost = if (scrappy) emptyList() else theirs.filter { "Ghost" in it.types }
    val steady = theirs.filter { it !in ghost && cannotFlinch(it) }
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
