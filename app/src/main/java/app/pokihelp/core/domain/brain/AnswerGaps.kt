package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.damage.FIRST_TURN_MOVES
import kotlin.math.roundToInt

/*
 * "Answer for everything" (guided spec G3, owner 2026-12-27: "one pokemon must have at least one super effective move against something
 * we are fighting"). For each Top N foe, read against its live set: does at least one member have a super-effective attack on it, or an
 * attack that 2HKOs it? The calc decides (abilities count: Levitate stops Ground, Flash Fire stops Fire), not the type chart alone. The
 * foes with none are listed with the types that would hit them super effectively.
 */

/** An attack this many expected uses to KO (or fewer) answers a foe even when it is not super effective. */
const val ANSWER_HITS = 2

/** Types named in a "would" list at most. */
const val ANSWER_WOULD = 3

/** Check gaps shows the [ANSWER_GAPS] most used foes with no answer; each gap's severity is this plus the foe's usage weight. */
const val ANSWER_GAPS = 2
const val ANSWER_SEVERITY = 1.0

/**
 * [member]'s best answer to a foe: [move] is super effective on it ([effectiveness] above 1, ability counted) or KOs it in [ANSWER_HITS]
 * expected uses or fewer. [percent]: mean damage in % of the foe's HP; [hits]: expected uses to KO (null above the calc's limit).
 */
data class AnswerHit(val member: Member, val move: Move, val percent: Double, val hits: Int?, val effectiveness: Double)

/** A top foe no member answers ([AnswerHit]); [would]: the types that hit it super effectively, ability counted, most first. */
data class AnswerGap(val foe: Member, val weight: Double, val rank: Int, val would: List<String>)

/** [m]'s best answer to [foe] (fewest hits, then most damage), or null when none of its attacks is super effective or a 2HKO. */
internal fun answerHit(model: SwitchInModel, m: Member, foe: Member): AnswerHit? =
    m.damaging.asSequence().filter { it.id !in FIRST_TURN_MOVES }.mapNotNull { mv ->
        val h = model.hit(m, foe, mv)
        if (h.immunity != null || h.mean <= 0.0) return@mapNotNull null
        if (h.effectiveness > 1.0 || (h.uses ?: Int.MAX_VALUE) <= ANSWER_HITS) AnswerHit(m, mv, h.mean, h.uses, h.effectiveness) else null
    }.minWithOrNull(compareBy({ it.hits ?: Int.MAX_VALUE }, { -it.percent }))

/** [move] (not yet on [m]'s set) as an answer to [foe], or null when it is neither super effective nor a 2HKO. */
internal fun moveAnswer(model: SwitchInModel, m: Member, foe: Member, move: Move): AnswerHit? {
    if (move.category == "Status" || move.id in FIRST_TURN_MOVES) return null
    val h = model.hit(m, foe, move)
    if (h.immunity != null || h.mean <= 0.0) return null
    return if (h.effectiveness > 1.0 || (h.uses ?: Int.MAX_VALUE) <= ANSWER_HITS) AnswerHit(m, move, h.mean, h.uses, h.effectiveness) else null
}

/** The team's best answer to [foe], or null. */
internal fun teamAnswer(model: SwitchInModel, team: List<Member>, foe: Member): AnswerHit? =
    team.mapNotNull { answerHit(model, it, foe) }.minWithOrNull(compareBy({ it.hits ?: Int.MAX_VALUE }, { -it.percent }))

/**
 * True when some member of [team] answers [foe] (as [teamAnswer] != null), cheaply: its attacks of a type [foe] is weak to are
 * calculated first and one that lands is enough (usually one calc per foe); only a foe with no such attack gets every attack
 * calculated for a 2HKO. Check gaps runs this inside Improve's short seed budget.
 */
internal fun answers(model: SwitchInModel, team: List<Member>, foe: Member): Boolean {
    for (m in team) for (mv in m.damaging) {
        if (mv.id in FIRST_TURN_MOVES || foe.takesFrom(attackType(m, foe, mv)) <= 1.0) continue
        if (moveAnswer(model, m, foe, mv) != null) return true
    }
    return teamAnswer(model, team, foe) != null
}

/** The types that hit [foe] super effectively, its ability counted, 4× first, at most [ANSWER_WOULD]. */
internal fun wouldTypes(foe: Member): List<String> =
    ALL_TYPES.indices.filter { foe.takes[it] > 1.0 }.sortedByDescending { foe.takes[it] }.map { ALL_TYPES[it] }.take(ANSWER_WOULD)

/** The Top N foes no member of [team] answers, most used first. */
fun answerGaps(b: DefaultTeamBrain, team: List<Member>): List<AnswerGap> {
    if (team.isEmpty()) return emptyList()
    val model = switchInModel(b)
    return b.threats.mapIndexedNotNull { k, foe ->
        if (answers(model, team, foe)) null else AnswerGap(foe, b.weights[k], k + 1, wouldTypes(foe))
    }
}

/** "No super-effective hit on Kingambit (Fighting or Ground would)". */
fun answerGapLine(g: AnswerGap): String =
    "No super-effective hit on ${g.foe.name}" + if (g.would.isEmpty()) "" else " (${wordList(g.would, "or")} would)"

/** "2HKO", "OHKO", "super effective, 38%": what an answer does, in battle terms. */
fun answerWords(h: AnswerHit): String = when (val n = h.hits) {
    1 -> "OHKO"
    in 2..ANSWER_HITS -> "${n}HKO"
    // Beyond a 2HKO the hit is still super effective (the owner's rule: every foe faces one); its HKO says how far it is.
    else -> "super effective, ${h.percent.toInt()}%" + (n?.let { " (${it}HKO)" } ?: "")
}

/** "adds a hit on Kingambit: 2HKO with Fire Punch"; a move that can miss says its chance ("Fire Fang (95% to hit)"). */
fun answerAddsLine(foe: Member, h: AnswerHit): String = "adds a hit on ${foe.name}: ${answerWith(h)}"

/** "2HKO with Fire Punch", "OHKO with Fire Fang (95% to hit)". */
fun answerWith(h: AnswerHit): String {
    val chance = hitChance(h.move, h.member.ability).takeIf { it < 1.0 }?.let { " (${(it * 100).roundToInt()}% to hit)" } ?: ""
    return "${answerWords(h)} with ${h.move.name}$chance"
}

/** Moves that are a member's job, never swapped out for a hit: Protect, Fake Out, speed setting, redirection, screens, pivots, Wide Guard. */
private val KEY_MOVES = PROTECT_MOVES.toSet() + REDIRECT_MOVES + SCREEN_MOVES + setOf(
    FAKE_OUT, "trickroom", "tailwind", "partingshot", "wideguard", "icywind", "electroweb", "thunderwave", "snarl", "uturn", "voltswitch",
    "spore", "helpinghand", "followme", "ragepowder", "taunt", "encore", "willowisp", "haze", "lifedew", "pollenpuff", FINAL_GAMBIT,
)

/**
 * True when move place [place] of [slot] must stay (guided spec G4: keep its key moves, Protect and its job): a job move, or its last
 * same-type attack of one of its types.
 */
internal fun keyMove(data: app.pokihelp.core.data.GameData, m: Member, slot: app.pokihelp.core.data.TeamSlot, place: Int): Boolean {
    val id = slot.moves.getOrNull(place) ?: return false
    if (id in KEY_MOVES) return true
    val mv = data.movesById[id] ?: return false
    if (mv.category == "Status") return true
    val type = AbilityEffects.typeAfterAbility(m.ability, mv)
    if (type !in m.types) return false
    val same = slot.moves.filterIndexed { i, o -> i != place && o != null }.mapNotNull { data.movesById[it] }
        .count { it.category != "Status" && it.power > 0 && AbilityEffects.typeAfterAbility(m.ability, it) == type }
    return same == 0
}

/**
 * Why an answer gap has no fix, in one sentence: "None of your six learns a Fighting, Ground or Fire attack that fits its set." or, when
 * some member could ([fitting]), that it costs the team more than a point.
 */
internal fun answerWhy(data: app.pokihelp.core.data.GameData, team: List<app.pokihelp.core.data.TeamSlot>, g: AnswerGap, fitting: Set<Int>): String {
    val types = wordList(g.would, "or")
    val n = team.count { it.speciesId != null }
    if (fitting.isNotEmpty()) {
        val who = wordList(fitting.sorted().mapNotNull { team.getOrNull(it)?.takeIf { s -> s.speciesId != null }?.let { s -> battleName(data, s) } })
        return "$who could run a $types attack, but it costs the team too much."
    }
    val count = listOf("zero", "one", "two", "three", "four", "five", "six").getOrElse(n) { "$n" }
    return "None of your $count learns a $types attack that fits its set; a $types type would answer ${g.foe.name}."
}

/**
 * The move place a one-move answer goes in (Improve and Check gaps alike): [s]'s least valued move for the rest of [team] that is
 * neither kept nor a key move ([keyMove]). Null when every place must stay.
 */
internal fun answerPlace(b: DefaultTeamBrain, team: List<Member>, s: app.pokihelp.core.data.TeamSlot, m: Member): Int? {
    val data = b.data
    val needs = b.builds.needs(team.filter { it !== m })
    return s.moves.indices.filter { p -> p !in s.keep && !keyMove(data, m, s, p) && !stapleMove(b, team, s, m, p) }
        .minByOrNull { p -> s.moves[p]?.let(data.movesById::get)?.let { b.builds.valueOnSlot(s, it, needs) } ?: Double.NEGATIVE_INFINITY }
}

/**
 * True when [mv] in move place [place] of [s] would be a second attack of a type another of its attacks already has, the type as
 * [m]'s ability makes it (Pixilate Hyper Voice is Fairy). Fit's rule: Golisopod keeps Close Combat rather than add a second Bug hit.
 */
internal fun repeatsType(data: app.pokihelp.core.data.GameData, m: Member, s: app.pokihelp.core.data.TeamSlot, place: Int, mv: Move): Boolean {
    val type = AbilityEffects.typeAfterAbility(m.ability, mv)
    return s.moves.withIndex().any { (p, id) ->
        p != place && id != null && data.movesById[id]?.let { it.category != "Status" && AbilityEffects.typeAfterAbility(m.ability, it) == type } == true
    }
}

/** Answers best first: fewest expected uses to KO (accuracy counted), then the most damage a use lands on average (damage × accuracy). */
internal val ANSWER_ORDER: Comparator<AnswerHit> =
    compareBy<AnswerHit>({ it.hits ?: Int.MAX_VALUE }, { -it.percent * hitChance(it.move, it.member.ability) })

/** Move options Improve adds per run at most (guided spec G4). */
const val ANSWER_MOVE_OPTIONS = 2
/** Moves tried per member for one foe: the ones that hit it hardest. */
private const val ANSWER_MOVES_PER_MEMBER = 2

/**
 * Fix by a move (guided spec G4): for each of the [ANSWER_GAPS] most used foes no member of [end] answers, the best single move change
 * that answers it: a legal move the member learns, on its side, that hits the foe super effectively or 2HKOs it, in the place of its
 * least valued move that is not a key move ([keyMove]); never on a [frozen] slot or a kept move place; no new set problem, no team rule
 * broken. It may cost the team score up to [OPTION_SLACK] for a top-[TOP_FIX] foe and has to add [OPTION_MIN] for a
 * less used one (Improve's floors for its options). One row per foe,
 * fewest hits first, then the smallest cost; its reason names the foe, the hit and the cost.
 */
internal fun answerMoveOptions(
    b: DefaultTeamBrain, end: List<app.pokihelp.core.data.TeamSlot>, final: TeamScore, frozen: Set<Int>, checkCancel: () -> Unit = {},
): List<Change> {
    val data = b.data
    val ms = b.membersOf(end)
    if (ms.size < 3) return emptyList()
    val model = switchInModel(b)
    val out = ArrayList<Change>()
    for (g in answerGaps(b, ms).take(ANSWER_GAPS)) {
        var best: Triple<Change, AnswerHit, Double>? = null
        for (i in end.indices) {
            if (i in frozen) continue
            val s = end[i]
            val m = b.member(s) ?: continue
            val species = s.speciesId?.let(data.speciesById::get) ?: continue
            val rules = b.fitRules(end, i) ?: continue
            val kinds = s.moves.mapNotNull { id -> id?.let(data.movesById::get)?.category?.takeIf { it != "Status" } }.toSet()
            val place = answerPlace(b, ms, s, m) ?: continue
            val tries = b.builds.learnable(species).asSequence()
                .filter { mv -> mv.id !in s.moves && worthTrying(b, ms, s, mv.id) && !repeatsType(data, m, s, place, mv) && rules.moveAllowed(mv) && (kinds.size != 1 || mv.category in kinds) }
                .mapNotNull { mv -> moveAnswer(model, m, g.foe, mv)?.let { mv to it } }
                .sortedWith(compareBy(ANSWER_ORDER) { it.second }).take(ANSWER_MOVES_PER_MEMBER).toList()
            for ((mv, hit) in tries) {
                checkCancel()
                val next = s.copy(moves = s.moves.toMutableList().also { it[place] = mv.id })
                if (!rules.problems(s).containsAll(rules.problems(next))) continue
                val team = end.toMutableList().also { it[i] = next }
                if (improveClash(data, team, end) != null || oddChange(b, end, team, i) != null) continue
                val after = b.score(team)
                val gain = after.total - final.total
                if (gain < (if (g.rank <= TOP_FIX) -OPTION_SLACK else OPTION_MIN)) continue
                val fromId = s.moves[place]
                // The answer first, then the duels it wins and what it gives up ("Loses: …" lines last), as every Improve option.
                val reason = matchupFacts(b, end, team, i).reason(listOf(answerAddsLine(g.foe, hit).replaceFirstChar { it.uppercase() }))
                val who = app.pokihelp.core.domain.displayName(data, s.speciesId!!)
                val change = Change(i, ChangeKind.SET, who, fromId?.let { data.movesById[it]?.name ?: it } ?: "Empty", mv.name, reason, gain) {
                    it.copy(moves = it.moves.toMutableList().also { l -> l[place] = mv.id })
                }
                val cand = Triple(change, hit, gain)
                val prev = best
                if (prev == null || compareValuesBy(cand, prev, { t -> t.second.hits ?: Int.MAX_VALUE }, { t -> -t.third }) < 0) best = cand
            }
        }
        best?.let { out += it.first }
    }
    return out.take(ANSWER_MOVE_OPTIONS)
}
