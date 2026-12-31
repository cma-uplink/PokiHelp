package app.pokihelp.feature.teams.page

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.ALLY_ABILITIES
import app.pokihelp.core.domain.brain.ALLY_MOVES
import app.pokihelp.core.domain.brain.CheckKind
import app.pokihelp.core.domain.brain.DISRUPT_MOVES
import app.pokihelp.core.domain.brain.FAKE_OUT
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FIELD_SETTER_MOVES
import app.pokihelp.core.domain.brain.FIELD_USER_ABILITIES
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.HEAL_MOVES
import app.pokihelp.core.domain.brain.INTIMIDATE
import app.pokihelp.core.domain.brain.MORE_SPEED_DROPS
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.attackMix
import app.pokihelp.core.domain.brain.PROTECT_MOVES
import app.pokihelp.core.domain.brain.REDIRECT_ABILITIES
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.SCREEN_MOVES
import app.pokihelp.core.domain.brain.SETUP_MOVES
import app.pokihelp.core.domain.brain.SPEED_CONTROL
import app.pokihelp.core.domain.brain.SWITCH_MOVES
import app.pokihelp.core.domain.brain.memberFacts
import app.pokihelp.core.domain.damage.CHOICE_ITEMS
import app.pokihelp.core.domain.damage.PRIORITY_BLOCKERS
import app.pokihelp.core.domain.damage.choiceLocked
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.feature.teams.abilityIds
import kotlin.math.ceil

/** [check]: the checklist item whose fixes answer this job, or null when the brain has none. */
enum class JobKind(val label: String, val check: CheckKind? = null, val doublesOnly: Boolean = false) {
    SPEED("Speed control", CheckKind.SPEED_CONTROL), FAKE_OUT("Fake Out", CheckKind.FAKE_OUT, true), PIVOT("Pivoting"),
    REDIRECTION("Redirection", CheckKind.REDIRECTION, true), INTIMIDATE("Intimidate", CheckKind.INTIMIDATE), PROTECT("Protect", CheckKind.PROTECT),
    SPREAD("Spread moves", CheckKind.SPREAD, true), PRIORITY("Priority"), FIELD("Weather and terrain"), SUPPORT("Healing and support"),
    BALANCE("Physical and special"), ATTACKS("Every Pokémon attacks"), TRICK_ROOM_ANSWER("Trick Room answer", doublesOnly = true),
}

/** [NOT_YET]: nobody does it, but a choice that is still open could: never shown as missing. */
enum class JobStatus(val label: String) { DONE("Done"), PARTLY("Partly"), NOT_YET("Not yet"), MISSING("Missing") }

/** Who does a job, by the move or ability they do it with. */
data class JobLine(val how: String, val names: List<String>)

/** [note]: what is missing or still open, or why a missing job matters for this team; null when it doesn't. */
data class Job(val kind: JobKind, val status: JobStatus, val who: List<JobLine> = emptyList(), val note: String? = null)

/** What the team brings, in [JobKind] order, with what nobody does yet last. Empty for an empty team. [blockedMoves] are never offered as a free move. */
fun teamJobs(data: GameData, slots: List<TeamSlot>, doubles: Boolean, blockedMoves: Set<String> = emptySet()): List<Job> {
    val team = slots.mapNotNull { memberFacts(data, it) }
    if (team.isEmpty()) return emptyList()
    val jobs = Jobs(data, team, doubles, blockedMoves)
    return JobKind.entries.filter { (doubles || !it.doublesOnly) && (it != JobKind.ATTACKS || team.size == TEAM_SIZE) }.map(jobs::job)
        .sortedBy { when (it.status) { JobStatus.DONE, JobStatus.PARTLY -> 0; JobStatus.NOT_YET -> 1; JobStatus.MISSING -> 2 } }
}

private class Jobs(private val data: GameData, private val team: List<Member>, private val doubles: Boolean, private val blockedMoves: Set<String>) {
    private fun ability(id: String) = data.abilitiesById[id]?.name ?: id
    private val Member.mainAttacks get() = coverage.filter { it.id != FAKE_OUT }

    fun job(kind: JobKind): Job = when (kind) {
        JobKind.SPEED -> speed
        JobKind.FAKE_OUT -> fakeOut
        JobKind.PIVOT -> byMoves(kind, { it.id in SWITCH_MOVES }) { pivotReason() }
        JobKind.REDIRECTION -> redirection
        JobKind.INTIMIDATE -> intimidate()
        JobKind.PROTECT -> protect()
        JobKind.SPREAD -> spread()
        JobKind.PRIORITY -> priority()
        JobKind.FIELD -> field()
        JobKind.SUPPORT -> support()
        JobKind.BALANCE -> balance()
        JobKind.ATTACKS -> attacks()
        JobKind.TRICK_ROOM_ANSWER -> trickRoomAnswer()
    }

    /** Lines by move or ability, in team order: "Protect: Garchomp, Incineroar". */
    private fun lines(how: (Member) -> List<String>): List<JobLine> =
        team.flatMap { m -> how(m).distinct().map { it to m.name } }.groupBy({ it.first }, { it.second }).map { (h, n) -> JobLine(h, n) }
            .groupBy { it.names }.map { (names, ls) -> JobLine(nameList(ls.map { it.how }), names) } // "Earthquake and Rock Slide: Garchomp"

    /** The choice still open that could bring a job: an ability nobody picked, or a free move. Null when every choice is made. */
    private fun open(abilities: Set<String> = emptySet(), moves: (Move) -> Boolean = { false }): String? {
        team.filter { it.ability == null }.firstNotNullOfOrNull { m -> abilityIds(m.form).firstOrNull { it in abilities }?.let { m to it } }
            ?.let { (m, id) -> return "${m.name} can have ${ability(id)}. Its ability isn't chosen yet." }
        return team.filter { m -> m.slot.moves.any { it == null } }
            .firstNotNullOfOrNull { m -> m.species.learnset.mapNotNull(data.movesById::get).filter { it.id !in m.moveIds && it.id !in blockedMoves && moves(it) }.minByOrNull { PREFERRED.indexOf(it.id).let { i -> if (i < 0) PREFERRED.size else i } }?.let { m to it } }
            ?.let { (m, mv) -> "${m.name} learns ${mv.name} and has a free move." }
    }

    private fun nobody(kind: JobKind, open: String?, reason: String? = null) =
        if (open != null) Job(kind, JobStatus.NOT_YET, note = open) else Job(kind, JobStatus.MISSING, note = reason)

    // A Missing job with no [Job.note] doesn't matter for this team; the tab says "Nobody on your team does this."

    private fun byMoves(kind: JobKind, ok: (Move) -> Boolean, reason: () -> String? = { null }): Job {
        val who = lines { m -> m.moves.filter(ok).map { it.name } }
        return if (who.isNotEmpty()) Job(kind, JobStatus.DONE, who) else nobody(kind, open(moves = ok), reason())
    }

    private val speed: Job by lazy {
        val ok = { m: Move -> m.id in SPEED_CONTROL || m.id in MORE_SPEED_DROPS }
        val moves = lines { m -> m.moves.filter(ok).map { it.name } }
        val scarf = team.filter { it.scarf }.map { it.name }
        val set = team.flatMap { it.sets.keys }.toSet()
        val weather = lines { m -> listOfNotNull(m.ability?.let { id -> FASTER_IN[id]?.takeIf { it in set }?.let { "${ability(id)} in ${it.label}" } }) }
        val who = moves + weather + if (scarf.isEmpty()) emptyList() else listOf(JobLine(data.itemsById["choicescarf"]?.name ?: "Choice Scarf", scarf))
        val slow = team.count { it.slow }
        val onlyTrickRoom = team.flatMap { it.moves }.filter(ok).let { l -> l.isNotEmpty() && l.all { it.id == "trickroom" } }
        val open = open(moves = ok)
        when {
            onlyTrickRoom && slow < 2 -> Job(JobKind.SPEED, JobStatus.PARTLY, who, "Trick Room helps slow Pokémon, and " + if (slow == 0) "none of yours is slow." else "only one of yours is slow.")
            // Before "only one way": a single Mud Shot or Thunder Wave is no Tailwind, whoever carries it.
            moves.isNotEmpty() && team.flatMap { it.moves }.filter(ok).none { it.id in WHOLE_SIDE_SPEED } && scarf.isEmpty() && weather.isEmpty() -> Job(JobKind.SPEED, JobStatus.PARTLY, who, "Slows one foe at a time.")
            moves.size == 1 && moves[0].names.size == 1 && " and " !in moves[0].how && who.size == 1 -> Job(JobKind.SPEED, JobStatus.DONE, who, "Only one way: Taunt, Fake Out or a knockout stops it.")
            moves.isNotEmpty() -> Job(JobKind.SPEED, JobStatus.DONE, who)
            weather.isNotEmpty() -> Job(JobKind.SPEED, JobStatus.PARTLY, who, "It speeds up only its user.")
            scarf.isNotEmpty() -> Job(JobKind.SPEED, JobStatus.PARTLY, who, "A Choice Scarf speeds up only its holder.")
            else -> {
                val fast = team.count { it.stats.spe >= FAST }
                nobody(JobKind.SPEED, open, if (fast >= 3) null else "Faster foes stay faster.")
            }
        }
    }

    /** Somebody who needs a safe turn, and the move they need it for. Prankster's Tailwind usually goes first anyway. */
    private val setup: Pair<String, String>? = team.firstNotNullOfOrNull { m ->
        m.moves.firstOrNull { it.id == "trickroom" || it.id in SETUP_MOVES || it.id == "tailwind" && m.ability != "prankster" }?.let { m.name to it.name }
    }

    /** Psychic Surge on the team: Psychic Terrain is up on turn 1, and priority moves can't hit grounded Pokémon, foes' or yours. */
    private val psychicSurge = team.any { it.ability == PSYCHIC_SURGE }

    private val fakeOut: Job by lazy {
        byMoves(JobKind.FAKE_OUT, { it.id == FAKE_OUT }) { setup?.takeIf { redirection.who.isEmpty() }?.let { (who, move) -> "Nothing keeps $who safe while it uses $move." } }
            .let { j -> if (j.status == JobStatus.DONE && psychicSurge) j.copy(note = "Your Psychic Terrain stops it on grounded foes.") else j }
    }

    private val redirection: Job by lazy {
        val moves = lines { m -> m.moves.filter { it.id in REDIRECT_MOVES }.map { it.name } }
        val abilities = lines { m -> listOfNotNull(m.ability?.takeIf { it in REDIRECT_ABILITIES }?.let(::ability)) }
        when {
            moves.isNotEmpty() -> Job(JobKind.REDIRECTION, JobStatus.DONE, moves + abilities)
            abilities.isNotEmpty() -> Job(JobKind.REDIRECTION, JobStatus.PARTLY, abilities, "It only draws in one type of move.")
            else -> nobody(JobKind.REDIRECTION, open(REDIRECT_ABILITIES) { it.id in REDIRECT_MOVES })
        }
    }

    private fun intimidate(): Job {
        val has = team.filter { it.ability == INTIMIDATE }.map { it.name }
        // The base form's own ability works on its first switch in, before it Mega Evolves.
        val before = team.filter { it.isMega && it.ability != INTIMIDATE && it.slot.ability == INTIMIDATE }.map { it.name }
        val who = if (has.isEmpty()) emptyList() else listOf(JobLine(ability(INTIMIDATE), has))
        return when {
            has.isNotEmpty() -> Job(JobKind.INTIMIDATE, JobStatus.DONE, who)
            before.isNotEmpty() -> Job(JobKind.INTIMIDATE, JobStatus.PARTLY, listOf(JobLine(ability(INTIMIDATE), before)), "Only until it Mega Evolves.")
            else -> nobody(JobKind.INTIMIDATE, open(setOf(INTIMIDATE)))
        }
    }

    private fun protect(): Job {
        // A Choice holder can't switch moves (choiceLocked): its Protect would lock it into Protect, so it never counts as cover.
        val locked = team.filter { it.hasProtect && choiceLocked(it.slot.item) }
        val who = lines { m -> if (m in locked) emptyList() else m.moves.filter { it.id in PROTECT_MOVES }.map { it.name } }
        // A Choice or Assault Vest holder has a reason not to carry Protect.
        val exempt = team.filter { !it.hasProtect && it.slot.item in NO_PROTECT_ITEMS || it in locked }
        val without = team.filter { !it.hasProtect && it !in exempt }
        val open = open { it.id in PROTECT_MOVES }
        val why = listOfNotNull(
            "Choice and Assault Vest holders don't need it".takeIf { exempt.any { it !in locked } },
            locked.takeIf { it.isNotEmpty() }?.let { l -> "${nameList(l.map { it.name })} can't use Protect and attack: a Choice item locks one move" },
        ).joinToString(". ")
        return when {
            team.size - without.size >= ceil(team.size * 2 / 3.0).toInt() -> Job(JobKind.PROTECT, JobStatus.DONE, who, why.ifEmpty { null })
            who.isNotEmpty() || exempt.isNotEmpty() -> Job(JobKind.PROTECT, JobStatus.PARTLY, who, "Not on ${nameList(without.map { it.name })}." + if (why.isEmpty()) "" else " $why.")
            else -> nobody(JobKind.PROTECT, open)
        }
    }

    private fun spread(): Job {
        val ok = { m: Move -> m.category != "Status" && m.power > 0 && m.target in SPREAD_TARGETS }
        val job = byMoves(JobKind.SPREAD, ok)
        return if (team.count { it.spreadMoves.isNotEmpty() } == 1) job.copy(status = JobStatus.PARTLY, note = "Only one Pokémon can hit both foes.") else job
    }

    private fun priority(): Job {
        val grassy = team.any { it.ability == "grassysurge" }
        val attack = { m: Move -> m.category != "Status" && m.priority > 0 && m.id != FAKE_OUT }
        val attacks = lines { m ->
            m.moves.filter(attack).map { it.name } +
                m.moves.filter { it.id == "grassyglide" && grassy && m.grounded }.map { "${it.name} in Grassy Terrain" } +
                m.moves.filter { it.type == "Flying" && it.category != "Status" && m.ability == "galewings" }.map { "${it.name} at full HP" }
        }
        val prankster = lines { m -> if (m.ability == "prankster" && m.status.any { it.id !in PROTECT_MOVES }) listOf("Prankster") else emptyList() }
        // What stops the foes' priority: Armor Tail and the like (for its partner too), and your own Psychic Terrain on the ground.
        val guards = lines { m ->
            listOfNotNull(
                m.ability?.takeIf { it in PRIORITY_BLOCKERS }?.let { "${ability(it)} blocks foe priority" },
                m.ability?.takeIf { it == PSYCHIC_SURGE }?.let { "${ability(it)} stops priority on grounded Pokémon" },
            )
        }
        val own = if (psychicSurge) " Your Psychic Terrain also stops yours on grounded foes." else ""
        return when {
            attacks.isNotEmpty() -> Job(JobKind.PRIORITY, JobStatus.DONE, attacks + prankster + guards, own.trim().ifEmpty { null })
            prankster.isNotEmpty() -> Job(JobKind.PRIORITY, JobStatus.PARTLY, prankster + guards, "Status moves only. No attack goes first.$own")
            guards.isNotEmpty() -> Job(JobKind.PRIORITY, JobStatus.PARTLY, guards, "Foe priority is blocked, but no attack of yours goes first.")
            else -> nobody(JobKind.PRIORITY, open(moves = attack), if (speed.status == JobStatus.MISSING && fakeOut.who.isEmpty()) "There is no speed control either, so faster foes always act first." else null)
        }
    }

    private fun field(): Job {
        val who = lines { m ->
            listOfNotNull(m.ability?.let { id -> FIELD_SETTER_ABILITIES[id]?.let { "${ability(id)} (${it.label})" } }) +
                m.moves.mapNotNull { mv -> FIELD_SETTER_MOVES[mv.id]?.let { mv.name } }
        }
        val set = team.flatMap { it.sets.keys }.distinct()
        val clash = listOf(set.filter { it.weather }, set.filter { !it.weather }).firstOrNull { it.size > 1 }
        fun helped(f: FieldKind) = team.filter { f in it.uses }.map { it.name }
        return when {
            clash != null -> Job(JobKind.FIELD, JobStatus.PARTLY, who, "Only one can be up at a time: ${nameList(clash.map { it.label })}.")
            set.isNotEmpty() -> set.filter { helped(it).isEmpty() }.let { unused ->
                if (unused.isEmpty()) Job(JobKind.FIELD, JobStatus.DONE, who, set.joinToString(" ") { f -> "${f.label.replaceFirstChar { it.uppercase() }} helps ${nameList(helped(f))}." } + quaking(set))
                else Job(JobKind.FIELD, JobStatus.PARTLY, who, "Nobody on your team gains from ${nameList(unused.map { it.label })}.")
            }
            else -> {
                val needs = team.firstNotNullOfOrNull { m -> FIELD_USER_ABILITIES[m.ability]?.takeIf { it.second >= 1.0 }?.let { m to it.first } }
                nobody(
                    JobKind.FIELD, open(FIELD_SETTER_ABILITIES.keys.filterTo(HashSet()) { needs == null || FIELD_SETTER_ABILITIES[it] == needs.second }) { FIELD_SETTER_MOVES[it.id] == needs?.second && needs != null },
                    needs?.let { (m, f) -> "${m.name}'s ${ability(m.ability!!)} needs ${f.label}." },
                )
            }
        }
    }

    /** Grassy Terrain works against the team's own ground-shaking moves. */
    private fun quaking(set: List<FieldKind>): String {
        val moves = team.flatMap { it.moves }.filter { it.id == "earthquake" || it.id == "bulldoze" }.map { it.name }.distinct()
        return if (FieldKind.GRASSY in set && moves.isNotEmpty()) " It halves your own ${nameList(moves)}." else ""
    }

    private fun support(): Job {
        val ok = { m: Move -> m.id in HEAL_MOVES || m.id in SCREEN_MOVES || m.id in DISRUPT_MOVES || doubles && m.id in ALLY_MOVES }
        val abilities = if (doubles) ALLY_ABILITIES else emptySet()
        val who = lines { m -> listOfNotNull(m.ability?.takeIf { it in abilities }?.let(::ability)) + m.moves.filter(ok).map { it.name } }
        return if (who.isNotEmpty()) Job(JobKind.SUPPORT, JobStatus.DONE, who) else nobody(JobKind.SUPPORT, open(abilities, ok))
    }

    private fun balance(): Job {
        val (physical, special) = team.filter { it.mainAttacks.isNotEmpty() }.partition { it.physical }
        val who = listOf("Physical" to physical, "Special" to special).filter { it.second.isNotEmpty() }.map { (h, ms) -> JobLine(h, ms.map { it.name }) }
        val wall = if (special.isEmpty()) "Reflect" else "Light Screen"
        val mix = attackMix(team)
        return when {
            mix != null -> Job(JobKind.BALANCE, JobStatus.PARTLY, who, mix.text)
            physical.isNotEmpty() && special.isNotEmpty() -> Job(JobKind.BALANCE, JobStatus.DONE, who)
            who.isEmpty() -> nobody(JobKind.BALANCE, open { it.category != "Status" && it.power > 0 })
            else -> Job(JobKind.BALANCE, JobStatus.PARTLY, who, if (physical.size + special.size >= 3) "One $wall weakens every attacker you have." else "Only ${who.single().how.lowercase()} attackers so far.")
        }
    }

    private fun attacks(): Job {
        val none = team.filter { it.coverage.isEmpty() }
        // A free move place can still take an attack: "Not yet", never "Missing".
        val (open, full) = none.partition { m -> m.slot.moves.any { it == null } }
        return when {
            none.isEmpty() -> Job(JobKind.ATTACKS, JobStatus.DONE, note = "All six have an attacking move.")
            full.isEmpty() -> Job(JobKind.ATTACKS, JobStatus.NOT_YET, note = "${nameList(open.map { it.name })} ${if (open.size == 1) "has" else "have"} a free move for an attack.")
            else -> Job(JobKind.ATTACKS, JobStatus.MISSING, note = "${nameList(full.map { it.name })} ${if (full.size == 1) "has" else "have"} no attacking move")
        }
    }

    /** Doubles only. Taunt, Imprison or a Trick Room of your own beats it; so do two slow members; Roar, Whirlwind and Encore only blunt it. */
    private fun trickRoomAnswer(): Job {
        val slow = team.filter { it.slow }.map { it.name }
        val answers = lines { m -> m.moves.filter { it.id in TR_ANSWERS }.map { it.name } }
        val blunt = lines { m -> m.moves.filter { it.id in TR_BLUNTS }.map { it.name } }
        val slowLine = if (slow.isEmpty()) emptyList() else listOf(JobLine("Slow", slow))
        return when {
            answers.isNotEmpty() || slow.size >= 2 -> Job(JobKind.TRICK_ROOM_ANSWER, JobStatus.DONE, answers + slowLine)
            slow.size == 1 -> Job(JobKind.TRICK_ROOM_ANSWER, JobStatus.PARTLY, blunt + slowLine, "Only one of yours is slow.")
            blunt.isNotEmpty() -> Job(JobKind.TRICK_ROOM_ANSWER, JobStatus.PARTLY, blunt, "These only slow it down for a turn.")
            else -> Job(JobKind.TRICK_ROOM_ANSWER, JobStatus.MISSING, note = TR_MISSING_NOTE)
        }
    }

    /** Whose arrival does something every time, so a pivot brings it back: said as the reason a missing switch move matters. */
    private fun pivotReason(): String? = team.firstNotNullOfOrNull { m ->
        m.ability?.takeIf { it == INTIMIDATE || it in FIELD_SETTER_ABILITIES || doubles && it == "hospitality" }?.let { "No switching move: one like U-turn would bring ${m.name}'s ${ability(it)} back each time." }
    }
}

private const val PSYCHIC_SURGE = "psychicsurge"

/** Items that make Protect a poor fit: Choice items lock a move, the Assault Vest bars status moves. */
private val NO_PROTECT_ITEMS = CHOICE_ITEMS + "assaultvest"

/** What beats Trick Room outright, and what only blunts it. */
private val TR_ANSWERS = setOf("taunt", "imprison", "trickroom")
private val TR_BLUNTS = setOf("roar", "whirlwind", "encore")

/** Abilities that double Speed in a field. */
private val FASTER_IN = mapOf("chlorophyll" to FieldKind.SUN, "swiftswim" to FieldKind.RAIN, "sandrush" to FieldKind.SAND, "slushrush" to FieldKind.SNOW, "surgesurfer" to FieldKind.ELECTRIC)

/** Final Speed that keeps up without help (the grade's own line). */
private const val FAST = 150

/** When a Pokémon learns several moves for a job, the one named first. */
private val PREFERRED = listOf(
    "tailwind", "trickroom", "icywind", "electroweb", "partingshot", "uturn", "voltswitch", "flipturn", "followme", "ragepowder", "protect",
    "heatwave", "earthquake", "rockslide", "dazzlinggleam", "suckerpunch", "extremespeed", "aquajet", "helpinghand", "recover",
)

/** Speed control that reaches a whole side: Tailwind, Trick Room and the spread drops. Anything else slows one foe at a time. */
private val WHOLE_SIDE_SPEED = setOf("tailwind", "trickroom", "icywind", "electroweb", "bulldoze")

/** What answers Trick Room, said when a team has none of it. */
internal const val TR_MISSING_NOTE = "Taunt, Imprison, your own Trick Room or two slow Pokémon answer it."
