package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.TAILWIND_FAST
import app.pokihelp.core.domain.brain.TeamStyle
import app.pokihelp.core.domain.brain.battleName
import app.pokihelp.core.domain.brain.isDual
import app.pokihelp.core.domain.brain.MODE_ATTACKERS
import app.pokihelp.core.domain.brain.perishNeeds
import app.pokihelp.core.domain.brain.perishPlan
import app.pokihelp.core.domain.brain.stylesOf
import app.pokihelp.core.domain.brain.wordList
import app.pokihelp.core.domain.displayName
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies

/** Attackers and fast attackers of a hyper offense team, as [stylesOf] counts them. */
private const val HYPER_ATTACKERS = 4
private const val HYPER_FAST = 3
/** Slow members a Trick Room team needs ([app.pokihelp.core.domain.brain.speedPlan]), and slow and fast ones for a team with both modes. */
private const val MODE_MEMBERS = 2

/** The one Pokémon that sings and the moves that keep a foe in, for Perish Song. */
private const val PERISH = "perishsong"
private val WEATHERS = FieldKind.entries.filter { it.weather }

/**
 * What a team still lacks of a style. [words]: each missing thing, ready for "needs …". [newcomers]: the least Pokémon it takes, when nobody
 * on the team can learn the job. [clash]: places whose Trick Room or Tailwind works against the style. [steps]: how far the team is from it, 0
 * when it has it; a change that brings it closer lowers this.
 */
internal class StyleGap(val words: List<String>, val newcomers: Int, val clash: Set<Int>, val steps: Int)

private val NO_GAP = StyleGap(emptyList(), 0, emptySet(), 0)

/** True when the member could be taught [move]: it learns it and has a place that is not locked. */
internal fun canLearn(data: GameData, slot: TeamSlot, move: String): Boolean =
    move in data.speciesById[slot.speciesId]?.learnset.orEmpty() && slot.moves.indices.any { it !in slot.keep || slot.moves[it] == null }

/** How far [slots] is from [style]; [facts] gives a place's member. */
internal fun styleGap(data: GameData, slots: List<TeamSlot>, style: BuilderStyle, facts: (TeamSlot) -> Member?): StyleGap {
    val ms = slots.map { s -> if (s.speciesId == null) null else facts(s) }
    fun having(role: Role) = ms.indices.filterTo(HashSet()) { i -> ms[i]?.let { role in it.roles } == true }
    fun members(n: (Member) -> Boolean) = ms.count { it != null && n(it) }
    fun taught(move: String) = slots.any { it.speciesId != null && canLearn(data, it, move) }
    val rooms = having(Role.TRICK_ROOM)
    val winds = having(Role.TAILWIND)
    val words = ArrayList<String>()
    fun setter(has: Boolean, move: String, what: String): Int {
        if (has) return 0
        words += what
        return if (taught(move)) 0 else 1
    }
    fun short(n: Int, what: String): Int { if (n > 0) words += if (n == 1) "one more $what Pokémon" else "$n more $what Pokémon"; return n.coerceAtLeast(0) }
    return when (style) {
        BuilderStyle.ANY -> NO_GAP
        BuilderStyle.TRICK_ROOM -> {
            val set = setter(rooms.isNotEmpty(), "trickroom", "a Pokémon that sets Trick Room")
            val slow = short(MODE_MEMBERS - members { it.slow }, "slow")
            StyleGap(words, maxOf(set, slow), winds, (if (rooms.isEmpty()) 1 else 0) + slow + winds.size)
        }
        BuilderStyle.TAILWIND -> {
            val set = setter(winds.isNotEmpty(), "tailwind", "a Pokémon that sets Tailwind")
            StyleGap(words, set, rooms, (if (winds.isEmpty()) 1 else 0) + rooms.size)
        }
        BuilderStyle.BOTH -> {
            val sets = setter(rooms.isNotEmpty(), "trickroom", "a Pokémon that sets Trick Room") + setter(winds.isNotEmpty(), "tailwind", "a Pokémon that sets Tailwind")
            // Those that attack, as a team with both modes is told by ([isDual]): a mode with nobody to use it is a wasted place.
            val slow = short(MODE_ATTACKERS - members { !it.support && it.slow }, "slow attacking")
            val fast = short(MODE_ATTACKERS - members { !it.support && it.planSpeed >= TAILWIND_FAST }, "fast attacking")
            StyleGap(words, maxOf(sets, slow + fast), emptySet(), (if (rooms.isEmpty()) 1 else 0) + (if (winds.isEmpty()) 1 else 0) + slow + fast)
        }
        BuilderStyle.HYPER_OFFENSE -> {
            val attackers = HYPER_ATTACKERS - members { !it.support }
            val fast = HYPER_FAST - members { !it.support && it.planSpeed >= TAILWIND_FAST }
            val need = maxOf(attackers, fast, 0)
            if (need > 0) short(need, if (fast >= attackers) "fast attacking" else "attacking")
            StyleGap(words, need, rooms, need + rooms.size)
        }
        BuilderStyle.BALANCE -> {
            val attackers = members { !it.support }
            val fast = members { it.planSpeed >= TAILWIND_FAST }
            // Balance is what is left when neither Tailwind nor three fast attackers make it hyper offense: fewer attackers, or fewer fast ones.
            val need = if (attackers < HYPER_ATTACKERS || winds.isEmpty() && fast < HYPER_FAST) 0 else minOf(attackers - HYPER_ATTACKERS + 1, if (winds.isEmpty()) fast - HYPER_FAST + 1 else TEAM_WIDE)
            if (need > 0) words += if (need == 1) "a supporting Pokémon for an attacker" else "$need supporting Pokémon for attackers"
            StyleGap(words, need, rooms, need + rooms.size)
        }
        BuilderStyle.WEATHER -> WEATHERS.map { f ->
            val setters = ms.indices.filter { i -> ms[i]?.sets?.containsKey(f) == true }
            val users = ms.indices.filter { i -> ms[i]?.uses?.containsKey(f) == true }
            val pair = setters.any { s -> users.any { it != s } }
            val lack = when { pair -> 0; setters.isEmpty() && users.isEmpty() -> 2; else -> 1 }
            StyleGap(if (lack == 0) emptyList() else listOf(if (setters.isEmpty()) "a Pokémon that sets ${f.label} and one that gains from it" else "a Pokémon that gains from ${f.label}"), lack, emptySet(), lack)
        }.minBy { it.steps }
        BuilderStyle.PERISH_SONG -> {
            val known = ms.filterNotNull()
            val sings = known.any { Role.PERISH_SONG in it.roles }
            val singer = setter(sings, PERISH, "a Pokémon that knows Perish Song")
            val trap = if (known.any { Role.TRAP in it.roles }) 0 else 1
            if (trap > 0) words += "one that stops the foe from switching"
            val stall = if (perishPlan(known) != null) 0 else (perishNeeds(known, moveTrap = true) - (if (sings) 0 else 1) - trap).coerceAtLeast(if (sings && trap == 0) 1 else 0)
            if (stall > 0) words += if (stall == 1) "one more that buys a turn (Protect, Fake Out or redirection)" else "$stall more that buy a turn (Protect, Fake Out or redirection)"
            StyleGap(words, maxOf(singer, trap) + stall, emptySet(), (if (sings) 0 else 1) + trap + stall)
        }
    }
}

/** The style at the start of a sentence: "Tailwind needs …". */
private val BuilderStyle.asNoun: String get() = when (this) {
    BuilderStyle.BOTH -> "A team with both speed modes"
    BuilderStyle.WEATHER -> "A weather team"
    BuilderStyle.HYPER_OFFENSE -> "A hyper offense team"
    BuilderStyle.BALANCE -> "A balanced team"
    else -> label
}

/** The style inside a sentence: "a Tailwind team". */
internal val BuilderStyle.aTeam: String get() = when (this) {
    BuilderStyle.BOTH, BuilderStyle.WEATHER, BuilderStyle.HYPER_OFFENSE, BuilderStyle.BALANCE -> asNoun.replaceFirstChar { it.lowercase() }
    else -> "a $label team"
}

/** More than a team: a way that is never the shorter one. */
private const val TEAM_WIDE = 99

/** Whether [slots] already plays [style], in the words the app uses for a team ([stylesOf]). */
internal fun hasStyle(data: GameData, slots: List<TeamSlot>, style: BuilderStyle, facts: (TeamSlot) -> Member?): Boolean {
    if (style == BuilderStyle.ANY) return true
    // These two have their own rules: the counts below only say how far a team is from them.
    if (style == BuilderStyle.BOTH) return isDual(slots.mapNotNull(facts))
    if (style == BuilderStyle.PERISH_SONG) return perishPlan(slots.mapNotNull(facts)) != null
    val now = stylesOf(data, slots)
    return when (style) {
        BuilderStyle.TRICK_ROOM -> TeamStyle.TRICK_ROOM in now
        BuilderStyle.TAILWIND -> TeamStyle.TAILWIND in now
        BuilderStyle.HYPER_OFFENSE -> TeamStyle.HYPER_OFFENSE in now
        BuilderStyle.BALANCE -> TeamStyle.BALANCE in now
        BuilderStyle.WEATHER -> listOf(TeamStyle.SUN, TeamStyle.RAIN, TeamStyle.SAND, TeamStyle.SNOW).any { it in now }
        else -> false
    } || styleGap(data, slots, style, facts).steps == 0
}

/**
 * What has to be settled before a search: locks that can't both hold or that the game doesn't allow, and a style that needs more than the
 * request allows. Quick: it reads the team, it searches nothing.
 */
fun builderCheck(brain: DefaultTeamBrain, r: BuilderRequest): BuilderCheck {
    val req = r.copy(slots = sixPlaces(r.slots))
    val conflicts = lockConflicts(brain.data, req.slots)
    if (conflicts.isNotEmpty() || req.style == BuilderStyle.ANY || req.task == BuilderTask.TUNE) return BuilderCheck(conflicts)
    val (blocked, need) = styleNeed(brain, req)
    return BuilderCheck(listOfNotNull(blocked), need)
}

/** The locks of [slots] that can't hold, one line each. */
internal fun lockConflicts(data: GameData, slots: List<TeamSlot>): List<LockConflict> = buildList {
    fun name(i: Int) = battleName(data, slots[i])
    fun names(places: List<Int>) = wordList(places.map(::name))
    val here = slots.indices.filter { slots[it].speciesId != null }
    here.filter { slots[it].locks.item && slots[it].item != null }.groupBy { slots[it].item!! }.filter { it.value.size > 1 }.forEach { (item, places) ->
        add(LockConflict(places.toSet(), "${data.itemsById[item]?.name ?: item} is locked on ${names(places)}, but only one Pokémon on a team may hold it. Unlock one of them."))
    }
    val megas = here.filter { battleSpecies(data, slots[it])?.isMega == true && (slots[it].locks.pokemon || slots[it].locks.item) }
    if (megas.size > 1) add(LockConflict(megas.toSet(), "${names(megas)} are locked with their Mega Stones, but only one Pokémon can Mega Evolve. Unlock one of them."))
    val num = { i: Int -> data.speciesById[slots[i].speciesId]?.num }
    here.filter { slots[it].anyLock }.groupBy(num).filter { it.key != null && it.value.size > 1 }.forEach { (_, places) ->
        add(LockConflict(places.toSet(), "${displayName(data, slots[places[0]].speciesId!!)} is locked twice, but a team may hold it only once. Unlock one of them."))
    }
    for (i in here) {
        val s = slots[i]
        val species = data.speciesById[s.speciesId] ?: continue
        val wrong = s.keep.sorted().mapNotNull { s.moves.getOrNull(it) }.filter { it !in species.learnset }.map { data.movesById[it]?.name ?: it }
        if (wrong.isNotEmpty()) add(LockConflict(setOf(i), "${displayName(species)} can't learn ${wordList(wrong, "or")}. Unlock ${if (wrong.size == 1) "that move" else "those moves"} or choose another."))
        if (s.locks.ability && s.ability != null && s.ability !in abilityIds(species)) {
            add(LockConflict(setOf(i), "${displayName(species)} can't have ${data.abilitiesById[s.ability]?.name ?: s.ability}. Unlock its ability or choose another."))
        }
    }
}

/** The style of [r] against its team: a lock that rules it out, or what it needs beyond the limit; both null when the search can start. */
private fun styleNeed(b: DefaultTeamBrain, r: BuilderRequest): Pair<LockConflict?, StyleNeed?> {
    val data = b.data
    val slots = r.slots
    if (hasStyle(data, slots, r.style, b::member)) return null to null
    val gap = styleGap(data, slots, r.style, b::member)
    val label = r.style.asNoun
    val move = { i: Int -> if ("trickroom" in slots[i].moves && r.style != BuilderStyle.TRICK_ROOM) "trickroom" else "tailwind" }
    // A locked Trick Room can't stay on a Tailwind team, whatever else changes.
    gap.clash.firstOrNull { i -> slots[i].keep.any { slots[i].moves.getOrNull(it) == move(i) } }?.let { i ->
        val name = data.movesById[move(i)]?.name ?: move(i)
        return LockConflict(setOf(i), "$name is locked on ${battleName(data, slots[i])}, and ${r.style.aTeam} doesn't play it. Unlock the move or choose another style.") to null
    }
    val main = mainSlotOf(data, slots, r.main)
    val guarded = (speedSetters(slots) + listOfNotNull(main)) - r.release
    val filled = slots.indices.filter { slots[it].speciesId != null }
    val swaps = (gap.newcomers - (slots.size - filled.size)).coerceAtLeast(0)
    val free = filled.filter { !slots[it].anyLock }
    if (swaps > free.size) {
        val locked = filled.filter { slots[it].anyLock }
        return LockConflict(locked.toSet(), "$label needs ${wordList(gap.words)}, and there is no room: ${wordList(locked.map { battleName(data, slots[it]) })} ${if (locked.size == 1) "is" else "are"} locked. Unlock one or choose another style.") to null
    }
    // Who has to give way: a setter of the other mode, then a protected member only when the free ones are too few.
    val going = gap.clash.filterTo(LinkedHashSet()) { it in guarded }
    val open = free.filter { it !in guarded || it in going }
    if (swaps > open.size) going += free.filter { it in guarded && it !in going }.sortedBy { it == main }.take(swaps - open.size)
    if (swaps <= r.limit.members && going.isEmpty()) return null to null
    val limit = ChangeLimit.entries.first { it.members >= maxOf(swaps, r.limit.members) }
    val text = buildList {
        if (gap.words.isNotEmpty()) add("$label needs ${wordList(gap.words)}.")
        if (swaps > 0) add("That takes ${if (swaps == 1) "1 swap" else "$swaps swaps"}" + when { swaps <= r.limit.members -> "."; r.limit.members == 0 -> ", and you allow none."; else -> ", and you allow ${r.limit.members}." })
        going.forEach { i -> add(protectedLine(data, slots, i, i == main, i in gap.clash, r.style, move(i))) }
    }.joinToString(" ")
    return null to StyleNeed(text, swaps, going, r.copy(limit = limit, release = r.release + going), r.copy(style = BuilderStyle.ANY))
}

private fun protectedLine(data: GameData, slots: List<TeamSlot>, i: Int, main: Boolean, clash: Boolean, style: BuilderStyle, move: String): String {
    val name = battleName(data, slots[i])
    return when {
        clash -> "$name, your only ${data.movesById[move]?.name ?: move} user, would have to go or drop that move: ${style.aTeam} doesn't play it."
        main -> "$name, your main Pokémon, would have to go."
        else -> "$name, your only speed setter, would have to go."
    }
}
