package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.damage.CHOICE_ITEMS

/*
 * What a player would call wrong whatever the score says (0.78.0, from Improve run on real tournament teams): a move or item nobody runs,
 * a staple or a support item taken away, half of a Commander pair. Every search that changes a team obeys these.
 */

internal const val COMMANDER = "commander"
internal const val DONDOZO = "dondozo"

private val TERRAINS = setOf(FieldKind.ELECTRIC, FieldKind.GRASSY, FieldKind.PSYCHIC, FieldKind.MISTY)

/** True when this set brings Dondozo's Commander. It is the ability before any Mega Evolution that counts. */
private val Member.commands: Boolean get() = slot.ability == COMMANDER

/** The other half of [m]'s Commander pair in [others], or null. */
internal fun commanderPartner(m: Member, others: List<Member>): Member? = when {
    m.slot.speciesId == DONDOZO -> others.firstOrNull { it.commands }
    m.commands -> others.firstOrNull { it.slot.speciesId == DONDOZO }
    else -> null
}

/** What [inc] in [out]'s place does to a Commander pair, in plain words; null when nothing. The two may leave together. */
internal fun commanderBreak(out: Member?, inc: Member, others: List<Member>): String? {
    val partner = out?.let { commanderPartner(it, others) }
    if (partner != null && commanderPartner(inc, others) == null) return "${out.name} and ${partner.name} only work together"
    val lone = (inc.slot.speciesId == DONDOZO || inc.commands) && inc.slot.speciesId != out?.slot?.speciesId && commanderPartner(inc, others) == null
    return if (lone) "${inc.name} needs ${if (inc.commands) "Dondozo" else "Tatsugiri"} beside it" else null
}

/** True when a move or ability of [s] needs its item: Light Clay beside a screen, a weather rock on the one who sets that weather. */
internal fun itemSupportsSet(s: TeamSlot): Boolean {
    val item = s.item ?: return false
    val sets = listOfNotNull(FIELD_SETTER_ABILITIES[s.ability]) + s.moves.mapNotNull { FIELD_SETTER_MOVES[it] }
    return when (item) {
        "lightclay" -> s.moves.any { it in SCREEN_MOVES }
        "terrainextender" -> sets.any { it in TERRAINS }
        in CHOICE_ITEMS -> s.moves.any { it == "trick" || it == "switcheroo" }
        else -> WEATHER_ROCKS[item]?.let { it in sets } == true
    }
}

/** [id] (a move, or the item) is what a partner needs or what a partner sets off on this team: rare alone, a plan together. */
private fun partOfPlan(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, id: String): Boolean {
    val ms = b.membersOf(team)
    val m = ms.firstOrNull { it.slot == team[i] } ?: return false
    if (ms.any { t -> t.handUpFrom(ms)?.let { up -> !up.own && (t.ability !in SIDE_TAKERS || up.said) && (up.giver === m && up.move.id == id || up.third?.first === m && up.third.second.id == id || t === m && t.slot.item == id) } == true }) return true
    return combosOf(b, ms).any { c -> c.kind in PLAN_COMBOS && (c.giver === m && c.half == id || c.taker === m && c.takerHalf == id) && offered(b, c, m) }
}

/** Abilities a foe's drop sets off anyway: nobody spends a turn hitting their own Kingambit for Defiant. */
private val SIDE_TAKERS = setOf("defiant", "competitive")

private val PLAN_COMBOS = setOf(ComboKind.BEAT_UP, ComboKind.WEAKNESS_POLICY, ComboKind.SELF_KO, ComboKind.STEELY_SPIRIT)

/** Hardly anyone runs [move] on [team]'s Pokémon [i], and no partner makes a plan of it. */
internal fun oddMove(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, move: String): Boolean =
    b.choice.rareMove(team[i], move) && !(b.doubles && partOfPlan(b, team, i, move))

/** [s]'s moves worth trying on the team of [ms]: all but the ones hardly anyone runs, unless somebody there could make a plan of one. */
internal fun worthTrying(b: DefaultTeamBrain, ms: List<Member>, s: TeamSlot, move: String): Boolean =
    !b.choice.rareMove(s, move) || b.doubles && ms.any { it.raisable && it.ability !in SIDE_TAKERS }

/** Hardly anyone holds [team]'s item [i] on that Pokémon though a usual one is free ([had]: the one it held), and no partner makes a plan of it. */
internal fun oddItem(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, had: String? = null): Boolean {
    val s = team[i]
    val item = s.item ?: return false
    val usual = b.usualItems(s)
    if (usual.isEmpty() || item in usual || item in b.megaStones) return false
    val held = team.filterIndexed { j, _ -> j != i }.mapNotNullTo(HashSet()) { it.item }
    return (had != null && had in usual || b.usualFirst(s, emptyList(), held).isNotEmpty()) && !(b.doubles && partOfPlan(b, team, i, item))
}

/** Newcomer [s] for place [i] of [team] with an item players hold on it where its own is odd or missing and a usual one is not in [held]; else [s]. */
internal fun withUsualItem(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, s: TeamSlot, held: Set<String>): TeamSlot {
    if (s.item != null && !oddItem(b, team.toMutableList().also { it[i] = s }, i)) return s
    return b.usualFirst(s, emptyList(), held).firstOrNull { it !in TERRAIN_SEEDS }?.let { s.copy(item = it) } ?: s
}

/** Why no player would make place [i] of [from] what it is in [to], in plain words; null when it is fine. A new Pokémon's whole set is read. */
internal fun oddChange(b: DefaultTeamBrain, from: List<TeamSlot>, to: List<TeamSlot>, i: Int): String? {
    val was = from[i]
    val now = to[i]
    if (was == now || now.speciesId == null) return null
    val data: GameData = b.data
    fun move(id: String) = data.movesById[id]?.name ?: id
    fun item(id: String) = data.itemsById[id]?.name ?: id
    val inc = b.member(now) ?: return null
    val same = was.speciesId == now.speciesId
    val others = b.membersOf(to.filterIndexed { j, _ -> j != i })
    commanderBreak(b.member(was), inc, others)?.takeIf { b.doubles && (same || to.count { it.speciesId != null } == to.size) }?.let { return it }
    now.moves.firstOrNull { it != null && (!same || it !in was.moves) && oddMove(b, to, i, it) }?.let { return "Hardly anyone runs ${move(it)} on ${inc.name}" }
    if ((!same || was.item != now.item) && oddItem(b, to, i, was.item.takeIf { same })) return "Hardly anyone holds ${item(now.item!!)} on ${inc.name}"
    if (!same) return null
    val out = b.member(was) ?: return null
    val before = b.membersOf(from)
    was.moves.indices.firstOrNull { p -> was.moves[p]?.let { it !in now.moves } == true && stapleMove(b, before, was, out, p) }?.let { return "${move(was.moves[it]!!)} is why players bring ${inc.name}" }
    if (was.item != now.item && itemSupportsSet(was) && itemSupportsSet(now.copy(item = was.item))) return "${item(was.item!!)} supports the rest of the set"
    return null
}

/** [end] with every Pokémon [start] also has back in its old place, and the new ones in the places that became free: one that leaves is one row. */
internal fun inOldPlaces(start: List<TeamSlot>, end: List<TeamSlot>): List<TeamSlot> {
    val rest = end.toMutableList()
    fun take(k: Int): TeamSlot = rest[k].also { rest.removeAt(k) }
    val out = start.mapIndexed { i, s ->
        val id = s.speciesId ?: return@mapIndexed null
        if (end.getOrNull(i)?.speciesId == id) take(rest.indexOfFirst { it === end[i] || it == end[i] })
        else rest.indexOfFirst { it.speciesId == id }.takeIf { it >= 0 }?.let(::take)
    }
    // A newcomer keeps the place it was found for when that is free.
    val left = rest.toMutableList()
    val placed = out.toMutableList()
    for (i in placed.indices) if (placed[i] == null) left.indexOfFirst { it == end.getOrNull(i) }.takeIf { it >= 0 }?.let { placed[i] = left.removeAt(it) }
    return placed.map { it ?: left.removeFirstOrNull() ?: TeamSlot() }
}
