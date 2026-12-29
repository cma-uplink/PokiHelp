package app.pokihelp.core.domain.brain

import app.pokihelp.feature.teams.inWords

/*
 * Perish Song as a way to win (one builder 2026-12-29): everyone in battle who hears the song faints at the end of the third turn after
 * it, unless it leaves first. So a team needs a Pokémon that sings, one that keeps the foes in, and partners that buy the turns. The
 * battle simulation does not play it out: this file holds the rules, and the style, the plan and the search read them.
 */

const val PERISH_SONG = "perishsong"

/** Keeps every foe in while its holder is in battle: Ghost types leave anyway, as do foes with a move that switches. Only Mega Gengar has it. */
val TRAP_ABILITIES = setOf("shadowtag")

/**
 * Moves that keep the one foe they hit in for as long as the song needs. Not Fairy Lock (one turn), nor No Retreat and Ingrain (they
 * hold the user). Several of these are also plain attacks, so the move alone never makes a style: [perishPlan] needs a singer too.
 */
val TRAP_MOVES = setOf(
    "meanlook", "block", "spiritshackle", "jawlock", "octolock",
    "whirlpool", "firespin", "infestation", "sandtomb", "magmastorm", "wrap", "bind", "thundercage", "snaptrap",
)

/** Other members that must be able to buy a turn. */
internal const val PERISH_STALLERS = 2

/**
 * Who does what in a Perish Song team. [singer] and [trapper] may be the same Pokémon (Mega Gengar does both). [stallers]: the others
 * that can buy a turn, the best at it first.
 */
class PerishPlan(val singer: Member, val trapper: Member, val stallers: List<Member>) {
    /** It keeps both foes in, not only the one its move hit. */
    val holdsBoth: Boolean get() = trapper.holdsAll
}

internal val Member.holdsAll: Boolean get() = ability in TRAP_ABILITIES

/** It can buy a turn: Protect, Fake Out or redirection. */
internal val Member.buysTurns: Boolean get() = hasProtect || Role.FAKE_OUT in roles || Role.REDIRECTION in roles

/** How well a member buys turns: Fake Out first, then redirection, then a second singer or Intimidate, then Protect alone. */
private fun stallRank(m: Member): Int = when {
    Role.FAKE_OUT in m.roles -> 0
    Role.REDIRECTION in m.roles -> 1
    Role.PERISH_SONG in m.roles || Role.INTIMIDATE in m.roles -> 2
    else -> 3
}

/**
 * The Perish Song plan of [ms], or null: a singer, a trapper, and [PERISH_STALLERS] others that buy turns. An ability that keeps both
 * foes in goes before a move, and one Pokémon that does both jobs before two. The slots' order changes nothing.
 */
fun perishPlan(ms: List<Member>): PerishPlan? {
    if (ms.none { Role.PERISH_SONG in it.roles } || ms.none { Role.TRAP in it.roles }) return null
    val order = ms.sortedWith(BY_BUILD)
    val singers = order.filter { Role.PERISH_SONG in it.roles }
    return order.filter { Role.TRAP in it.roles }.flatMap { t -> singers.map { s -> s to t } }
        .sortedBy { (s, t) -> (if (t.holdsAll) 0 else 2) + if (s === t) 0 else 1 }
        .firstNotNullOfOrNull { (s, t) ->
            val rest = order.filter { it !== s && it !== t && it.buysTurns }.sortedBy(::stallRank)
            if (rest.size < PERISH_STALLERS) null else PerishPlan(s, t, rest)
        }
}

/**
 * The least members [ms] still need for a Perish Song team; 0 when it is one. For a new team the trapper must hold both foes
 * ([moveTrap] false); a team the user already plays with a trapping move ([moveTrap] true) keeps it.
 */
internal fun perishNeeds(ms: List<Member>, moveTrap: Boolean): Int {
    val plan = perishPlan(ms)
    if (plan != null && (plan.holdsBoth || moveTrap)) return 0
    val singer = ms.any { Role.PERISH_SONG in it.roles }
    val trapper = ms.any { if (moveTrap) Role.TRAP in it.roles else it.holdsAll }
    val core = if (!singer && !trapper) 1 else (if (singer) 0 else 1) + if (trapper) 0 else 1 // one Pokémon can do both
    val stall = ms.count { it.buysTurns && Role.TRAP !in it.roles && Role.PERISH_SONG !in it.roles }
    val spare = ms.count { it.buysTurns && Role.PERISH_SONG in it.roles && Role.TRAP !in it.roles }
    return maxOf(1, core + (PERISH_STALLERS - stall - spare).coerceAtLeast(0))
}

/** How many pieces of a Perish Song team [ms] lack: a singer, one that keeps both foes in, [PERISH_STALLERS] others that buy turns. */
internal fun perishGaps(ms: List<Member>): Int {
    val singers = ms.filter { Role.PERISH_SONG in it.roles }
    val holder = ms.firstOrNull { it.holdsAll }
    val singer = if (holder != null && holder in singers) holder else singers.firstOrNull()
    val stall = ms.count { it.buysTurns && it !== holder && it !== singer }
    return (if (singer == null) 1 else 0) + (if (holder == null) 1 else 0) + (PERISH_STALLERS - stall).coerceAtLeast(0)
}

/**
 * What a Perish Song team is worth to the search beyond its score, which doesn't play the song out: two Fake Outs, a redirector and
 * Intimidate buy the turns. In score points, for ranking only, never shown.
 */
internal fun stallWorth(ms: List<Member>): Double =
    STALL_POINTS * (minOf(2, ms.count { Role.FAKE_OUT in it.roles }) + (if (ms.any { Role.REDIRECTION in it.roles }) 1 else 0) + if (ms.any { Role.INTIMIDATE in it.roles }) 1 else 0)

private const val STALL_POINTS = 1.0

/** Why [foe] gets away from [plan], in one or two words; null when it is held. */
private fun getsOut(foe: Member): String? = when {
    "Ghost" in foe.types -> "Ghost type"
    foe.ability == "soundproof" -> "Soundproof"
    foe.slot.item == "shedshell" -> "Shed Shell"
    else -> null
}

/** [m]'s trapping move, or its ability's name: "Shadow Tag". */
private fun DefaultTeamBrain.holdName(m: Member): String =
    if (m.holdsAll) data.abilitiesById[m.ability]?.name ?: "Shadow Tag" else m.moves.first { it.id in TRAP_MOVES }.name

/** The win line of a Perish Song team: "Perish Song from Mega Gengar, whose Shadow Tag keeps the foes in: 16 of the top 20 can't escape it". */
internal fun perishWin(b: DefaultTeamBrain, p: PerishPlan): String {
    val foes = b.threats
    val held = foes.count { getsOut(it) == null }
    val who = if (p.singer === p.trapper) "whose ${b.holdName(p.trapper)} keeps" else "while ${p.trapper.name}'s ${b.holdName(p.trapper)} keeps"
    return "Perish Song from ${p.singer.name}, $who ${if (p.holdsBoth) "the foes" else "one foe"} in: ${if (held >= foes.size) "none" else "$held"} of the top ${foes.size} " +
        if (held >= foes.size) "gets away from it" else "can't get away from it"
}

/** The three turns in plain words, then who gets away. */
internal fun perishTurns(b: DefaultTeamBrain, p: PerishPlan): List<String> {
    val cover = p.stallers.first()
    val coverWords = when {
        Role.FAKE_OUT in cover.roles -> "${cover.name}'s Fake Out stops one foe"
        Role.REDIRECTION in cover.roles -> "${cover.name} draws the attacks with ${cover.moves.first { it.id in REDIRECT_MOVES }.name}"
        else -> "${cover.name} stands beside it"
    }
    val song = when {
        p.trapper === p.singer -> "$coverWords while ${p.singer.name} sings"
        p.holdsBoth -> "${p.singer.name} sings beside ${p.trapper.name}"
        else -> "${p.singer.name} sings once ${p.trapper.name}'s ${b.holdName(p.trapper)} has hit the foe you want to keep in"
    }
    val away = b.threats.groupBy(::getsOut)
    val ghosts = away.filterKeys { it != null }.entries.sortedBy { it.key }.map { (why, who) -> "${inWords(who.take(2).map { it.name })} ($why)" }
    val movers = b.threats.filter { getsOut(it) == null && it.moves.any { mv -> mv.id in SWITCH_MOVES } }
    return listOfNotNull(
        "Everyone in battle who hears the song faints at the end of the third turn after it, your own Pokémon too",
        "The turn of the song: $song" + if (p.trapper.isMega) ". ${p.trapper.name} must have Mega Evolved for ${b.holdName(p.trapper)}" else "",
        "First and second turn: Protect, or bring ${cover.name} in for the partner. ${p.trapper.name} has to stay in battle, or the foes can leave",
        "Third turn: switch out every Pokémon of yours that heard the song. The foes still can't leave, and they faint",
        ghosts.takeIf { it.isNotEmpty() }?.let { "Not held: ${inWords(it)}" },
        movers.takeIf { it.isNotEmpty() }?.let { ms -> "Still gets out with its own move: " + inWords(ms.take(2).map { m -> "${m.name} (${m.moves.first { mv -> mv.id in SWITCH_MOVES }.name})" }) },
    )
}
