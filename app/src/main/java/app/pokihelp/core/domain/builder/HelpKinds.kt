package app.pokihelp.core.domain.builder

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.brain.AbilityEffects
import app.pokihelp.core.domain.brain.DefaultTeamBrain
import app.pokihelp.core.domain.brain.DuelHit
import app.pokihelp.core.domain.brain.DuelResult
import app.pokihelp.core.domain.brain.FIELD_SETTER_ABILITIES
import app.pokihelp.core.domain.brain.FieldKind
import app.pokihelp.core.domain.brain.GuidedBuild
import app.pokihelp.core.domain.brain.HitFacts
import app.pokihelp.core.domain.brain.INTIMIDATE
import app.pokihelp.core.domain.brain.INTIMIDATE_PROOF
import app.pokihelp.core.domain.brain.INTIMIDATE_PUNISHERS
import app.pokihelp.core.domain.brain.Job
import app.pokihelp.core.domain.brain.Member
import app.pokihelp.core.domain.brain.NEVER_SUGGESTED
import app.pokihelp.core.domain.brain.NO_WEATHER
import app.pokihelp.core.domain.brain.REDIRECT_MOVES
import app.pokihelp.core.domain.brain.Reason
import app.pokihelp.core.domain.brain.Role
import app.pokihelp.core.domain.brain.SAFE_SWITCH_TAKEN
import app.pokihelp.core.domain.brain.SCREEN_MOVES
import app.pokihelp.core.domain.brain.SLOW_BASE_SPEED
import app.pokihelp.core.domain.brain.SpeedPlan
import app.pokihelp.core.domain.brain.SwitchSafety
import app.pokihelp.core.domain.brain.SwitchThreat
import app.pokihelp.core.domain.brain.TRICK_ROOM_TOO_FAST
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.brain.WEATHER_CHARGE_MOVES
import app.pokihelp.core.domain.brain.WeakHit
import app.pokihelp.core.domain.brain.activeDrawback
import app.pokihelp.core.domain.brain.answerOf
import app.pokihelp.core.domain.brain.beatsLine
import app.pokihelp.core.domain.brain.crowdedJobLine
import app.pokihelp.core.domain.brain.duel
import app.pokihelp.core.domain.brain.duelWeather
import app.pokihelp.core.domain.brain.idleWeather
import app.pokihelp.core.domain.brain.immunityName
import app.pokihelp.core.domain.brain.jobsOf
import app.pokihelp.core.domain.brain.liveMove
import app.pokihelp.core.domain.brain.ownWeatherOn
import app.pokihelp.core.domain.brain.pickFit
import app.pokihelp.core.domain.brain.switchInModel
import app.pokihelp.core.domain.brain.switchTerrain
import app.pokihelp.core.domain.brain.teamSetsOwnWeather
import app.pokihelp.core.domain.brain.weatherClash
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.PSYCHIC_TERRAIN_BLOCK
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.WIDE_GUARD
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.effectivePriority
import app.pokihelp.core.domain.damage.wideGuardBlocks
import kotlin.math.pow
import kotlin.math.roundToInt

/*
 * How a partner helps (spec "Choices, never one answer"): a partner does not have to resist the attack. Each way is read from the damage
 * calculation against the sets players really run, and each is told as a move, a target, a damage and a Speed, never as a count of types.
 */

/** One attack a partner should help against: [threat]'s [attack] of [type] into [victim] (null: nobody on the team yet), with what it does. */
internal class Danger(val threat: SwitchThreat, val attack: Move, val type: String, val victim: Member?, val hit: HitFacts?) {
    val foe: Member get() = threat.member
    val spread: Boolean get() = attack.target in SPREAD_TARGETS
    val weight: Double get() = threat.weight * if (hit?.uses == 1) 1.0 else 0.7
}

/**
 * What a place is filled for. [about]: the words after "against" ("Rock", "Trick Room"). [dangers]: the attacks to help against. [also]: the
 * main Pokémon's other dangers, a bonus. [foes]: foes to beat besides, when the problem is about Pokémon (a foe, a style, a lost match).
 */
internal class Focus(
    val title: String, val about: String?, val dangers: List<Danger>, val also: List<Danger> = emptyList(), val foes: List<SwitchThreat> = emptyList(),
    /** "I keep losing to Trick Room": what turns the style itself off counts as well. */
    val style: BuilderStyle? = null, val alreadyFine: String? = null,
)

/** One way [kind] a Pokémon helps against [danger]; [strength] 0..1; [line] says it with numbers. */
internal class Way(val kind: HelpKind, val danger: Danger?, val strength: Double, val line: String, val key: String, val foe: Member? = danger?.foe)

/** How bad a catch is: [MINOR] is worth knowing, [REAL] makes a pick "works, with a catch", [HEAVY] makes it risky. */
internal enum class Weight { MINOR, REAL, HEAVY }

internal class Catch(val weight: Weight, val key: String, val text: String, val cost: Double) {
    val reason: Reason get() = Reason(key, text, 0.0, if (weight == Weight.HEAVY) Tone.BAD else Tone.WARN)
}

/** A duel won, told in plain words: [text] "Ice Punch knocks it out in one hit, its Earthquake needs 3". */
internal class Win(val foe: Member, val hit: DuelHit, val move: Move, val text: String) {
    val uses: Int get() = hit.uses ?: 3
}

/** Everything one Pokémon does for the team, in both directions. */
internal class HelpRead(
    val m: Member, val ways: List<Way>, /** 0..1: how much of the problem it solves. */ val help: Double, val kind: HelpKind, val also: Double, val fill: Double,
    val fills: List<Win>, val beaten: Set<Int>, val good: List<Reason>, val catches: List<Catch>, val modeHelp: Double, val coverBack: Double,
)

/** Good lines shown on one pick. */
internal const val GOOD_LINES = 5
/** Catches shown on one pick. */
internal const val CATCH_LINES = 3
/** A foe's attack that takes at least this much from a Pokémon in one hit "hurts" it even when it is no knock-out in two. */
private const val SEEN = 0.15
/** Intimidate or screens count when they take at least this share off the attack. */
private const val SOFTER = 0.2
/** A knock-out whose hits all land less often than this is no win to count on (Hurricane three times in a row: one time in three). */
private const val SURE_ENOUGH = 0.5
/** Past this much damage in one hit "takes it and hits back" is a gamble: it counts less. */
private const val HARD_HIT = 66.0
/** Attacks that can't be used again and again: half the user's own HP, its own type, or the user itself is the price. */
private val ONE_GO = setOf("steelbeam", "mindblown", "chloroblast", "doubleshock", "burnup", "explosion", "selfdestruct", "mistyexplosion", "finalgambit")

/** Reads what a Pokémon does beside [others] (the team without the place that is filled) for [main] and [focus]. */
internal class HelpReader(val b: DefaultTeamBrain, val others: List<Member>, val main: Member?, val focus: Focus, val plan: SpeedPlan) {
    val data = b.data
    private val model = switchInModel(b)
    private val g = GuidedBuild(b)
    // Candidates are read on several threads ([readTogether]).
    private val duels = java.util.concurrent.ConcurrentHashMap<Pair<TeamSlot, TeamSlot>, DuelResult>()
    private val wins = java.util.concurrent.ConcurrentHashMap<Pair<TeamSlot, TeamSlot>, List<Win>>()
    /** The main Pokémon's other dangers without the ones the problem already names. */
    private val also = focus.also.filter { a -> focus.dangers.none { it.foe.slot == a.foe.slot && it.attack.id == a.attack.id } }
    private val answered: DoubleArray by lazy { if (others.isEmpty()) DoubleArray(b.threats.size) else b.scorer.answers(others) }

    private fun trickRoom(m: Member) = m.slow && (others + m).any { Role.TRICK_ROOM in it.roles }
    private fun terrain(m: Member) = switchTerrain(others + m)
    private fun moveName(m: Member, mv: Move): String = AbilityEffects.typeAfterAbility(m.ability, mv).let { if (it == mv.type) mv.name else "${mv.name} ($it)" }
    private fun foeAttack(d: Danger) = "${d.foe.name}'s ${moveName(d.foe, d.attack)}"

    /** [m]'s priority move does nothing to [foe]: the team's own Psychic Terrain protects a foe on the ground. */
    private fun stoppedByTerrain(m: Member, foe: Member, mv: Move): Boolean =
        terrain(m) == Terrain.PSYCHIC && foe.grounded && effectivePriority(mv, m.ability, 100.0, Terrain.PSYCHIC) > 0

    /** No reason to pick a Pokémon: a turn lost after the hit, a second Steel Beam, or three 70% hits in a row. */
    private fun shaky(h: DuelHit): Boolean {
        val uses = h.uses ?: return false
        return h.moveId in NEVER_SUGGESTED || uses > 1 && h.moveId in ONE_GO || h.accuracy.pow(uses) < SURE_ENOUGH
    }

    /** [m] as it really fights [foe]: without the moves whose knock-out is [shaky], so the next best one is read instead. */
    private fun fighter(m: Member, foe: Member): Member {
        var who = m
        repeat(m.moves.size) {
            val h = duelOf(who, foe).mine?.takeIf(::shaky) ?: return who
            who = b.member(who.slot.copy(moves = who.slot.moves.map { id -> id.takeIf { it != h.moveId } })) ?: return who
        }
        return who
    }

    /** The duel in the calc, with Slow Start or Truant holding [m] back unless the team lifts it. */
    private fun duelOf(m: Member, foe: Member) = duels.getOrPut(m.slot to foe.slot) {
        duel(data, m, foe, b.doubles, hamperA = activeDrawback(m, others + m, b.doubles)?.inDuels == true, teamWeather = ownWeatherOn(m, others + m), charging = true)
    }

    /** [m] wins one on one against [foe] in the calc under the team's Speed mode, or null; never on a move the field stops. */
    fun win(m: Member, foe: Member): Win? = wins.getOrPut(m.slot to foe.slot) { listOfNotNull(winOf(fighter(m, foe), foe)) }.firstOrNull()

    private fun winOf(m: Member, foe: Member): Win? {
        val tr = trickRoom(m)
        beatsLine(b, m, foe, tr, ownWeatherOn(m, others + m)) ?: return null // its rules: 3 hits at most, a sure order, a move that lands
        val d = duelOf(m, foe)
        val mine = d.mine?.takeIf { !shaky(it) } ?: return null
        val uses = mine.uses ?: return null
        val move = data.movesById[mine.moveId] ?: return null
        if (stoppedByTerrain(m, foe, move)) return null
        if ((if (tr) d.trMatchup else d.matchup) != app.pokihelp.feature.teams.Matchup.WINS) return null
        val chance = if (mine.accuracy < 1.0) " (${(mine.accuracy * 100).roundToInt()}% to hit)" else ""
        val theirs = d.theirs
        val named = theirs?.moveId?.takeIf { liveMove(b, foe, it) }?.let { data.movesById[it]?.name }
        val back = when {
            theirs?.uses == null -> "and it can't knock ${m.name} out back"
            theirs.uses <= uses && mine.priority > theirs.priority -> "and it strikes first"
            theirs.uses <= uses -> "and ${m.name} moves first (Speed ${speedOf(d.mySpeed, m)} against ${speedOf(d.theirSpeed, foe)}${if (tr) " under Trick Room" else ""})"
            else -> "while ${if (named != null) "its $named" else "it"} needs ${theirs.uses}"
        }
        return Win(foe, mine, move, "${moveName(m, move)} knocks it out in ${hits(uses)}$chance, $back")
    }

    private fun speedOf(read: Int, m: Member) = read.takeIf { it > 0 } ?: m.speed

    /** "20 to 24%", "nothing (Ground type)", "nothing (Levitate)": what [h] does to its target. */
    private fun damage(h: HitFacts): String = when {
        h.immunity == PSYCHIC_TERRAIN_BLOCK -> "nothing (Psychic Terrain)"
        h.immunity != null -> "nothing (${immunityName(data, h.immunity)}${if (h.immunity in data.typeChart) " type" else ""})"
        else -> range(h.low, h.top)
    }

    private fun hit(d: Danger, m: Member) = model.hit(d.foe, m, d.attack, terrain = terrain(m))

    /** Every way [m] helps against [d], strongest first. */
    private fun waysAgainst(d: Danger, m: Member): List<Way> = buildList {
        val h = hit(d, m)
        val safety = model.safety(d.threat, d.attack, m, terrain(m))
        val win = win(m, d.foe)
        val atk = foeAttack(d)
        when {
            safety != SwitchSafety.UNSAFE -> {
                val after = if (safety != SwitchSafety.ONCE) "" else if (h.top <= 0.0) ", but its other attacks hit hard" else ", but only once: the next hit is a heavy one"
                add(Way(HelpKind.SAFE, d, (if (safety == SwitchSafety.SAFE) 1.0 else 0.7), "Takes $atk: ${damage(h)}$after", "safe:${d.foe.id}:${d.attack.id}"))
            }
            win != null && h.effectiveness <= 1.0 && h.top < 100.0 ->
                add(Way(HelpKind.HITS_BACK, d, 0.9 - 0.15 * (win.uses - 1) - (if (h.top > HARD_HIT) 0.15 else 0.0), "Takes $atk (${damage(h)}) and hits back: ${win.text}", "back:${d.foe.id}:${d.attack.id}"))
            win != null -> add(Way(HelpKind.THREATENS, d, 0.8 - 0.15 * (win.uses - 1), "Beats ${d.foe.name}: ${win.text}", "threat:${d.foe.id}"))
        }
        if (b.doubles) {
            if (d.spread && wideGuardBlocks(d.attack) && WIDE_GUARD in m.moveIds)
                add(Way(HelpKind.BLOCKS, d, 0.8, "Wide Guard blocks $atk for both of you", "block:wideguard"))
            if (!d.spread && model.redirects(d.foe, d.attack, m, terrain(m))) {
                val how = m.moves.firstOrNull { it.id in REDIRECT_MOVES }?.name ?: m.ability?.let { data.abilitiesById[it]?.name } ?: "It"
                add(Way(HelpKind.BLOCKS, d, if (h.top <= 50.0) 0.8 else 0.45, "$how pulls $atk away from ${d.victim?.name ?: "its partner"} (it takes ${damage(h)})", "block:pull:${d.foe.id}"))
            }
        }
        softer(d, m)?.let(::add)
    }

    /** Intimidate, screens or a changed weather: the same attack into the victim with and without it. */
    private fun softer(d: Danger, m: Member): Way? {
        val v = d.victim ?: return null
        if (v.slot == m.slot || d.hit == null || d.hit.top <= 0.0) return null
        fun top(intimidated: Boolean = false, weather: Weather? = null, reflect: Boolean = false, light: Boolean = false): Double =
            calcMoveDamage(
                if (intimidated || v.ability == INTIMIDATE) d.foe.attackerIntimidated else d.foe.attacker, v.defender, d.attack,
                Field(doubles = b.doubles, weather = weather ?: duelWeather(d.foe, v), terrain = terrain(m), reflect = reflect, lightScreen = light), data.typeChart,
            ).maxPercent
        val before = top()
        fun way(now: Double, how: String, strength: Double, key: String): Way? =
            if (before <= 0.0 || (before - now) / before < SOFTER) null
            else Way(HelpKind.BLOCKS, d, strength, "$how: ${foeAttack(d)} into ${v.name} drops from ${before.roundToInt()} to ${now.roundToInt()}%", "block:$key")
        val physical = d.attack.category == "Physical"
        if (m.ability == INTIMIDATE && physical && d.foe.ability !in INTIMIDATE_PROOF && d.foe.ability !in INTIMIDATE_PUNISHERS)
            way(top(intimidated = true), "Intimidate", 0.4, "intimidate")?.let { return it }
        val weather = when (FIELD_SETTER_ABILITIES[m.ability]) { FieldKind.RAIN -> Weather.RAIN; FieldKind.SUN -> Weather.SUN; else -> null }
        if (weather != null && FIELD_SETTER_ABILITIES[d.foe.ability] == null)
            way(top(weather = weather), if (weather == Weather.RAIN) "Its rain" else "Its sun", 0.5, "weather")?.let { return it }
        val screen = m.moves.firstOrNull { it.id in SCREEN_MOVES && (it.id == "reflect" && physical || it.id == "lightscreen" && !physical) }
        if (screen != null) way(top(reflect = physical, light = !physical), screen.name, 0.4, "screen:${screen.id}")?.let { return it }
        return null
    }

    /** What turns the style of the problem off: Taunt or its own Trick Room against Trick Room setters. */
    private fun styleWays(m: Member): List<Way> = buildList {
        if (focus.style != BuilderStyle.TRICK_ROOM && focus.style != BuilderStyle.BOTH) return@buildList
        val setters = focus.foes.filter { Role.TRICK_ROOM in it.member.roles }
        if (setters.isEmpty()) return@buildList
        if ("trickroom" in m.moveIds)
            add(Way(HelpKind.BLOCKS, null, 0.5, "Its own Trick Room, used after ${setters.first().member.name}'s, turns it off again", "block:trickroom"))
        val taunt = m.moves.firstOrNull { it.id == "taunt" } ?: return@buildList
        val open = setters.map { it.member }.filter { s -> s.slot.item != "mentalherb" && !(m.ability == "prankster" && ("Dark" in s.types || s.ability in STOP_PRIORITY || s.ability == "psychicsurge")) && s.ability !in TAUNT_PROOF }
        // Trick Room always goes last in its turn, so Taunt comes before it whatever the Speeds.
        if (open.isNotEmpty()) add(Way(HelpKind.BLOCKS, null, 0.7, "${taunt.name} goes first and stops ${names(open.map { it.name })} from setting Trick Room", "block:taunt"))
    }

    fun jobs(m: Member) = jobsOf(m) - others.flatMapTo(HashSet()) { jobsOf(it) }

    /** What [m] adds to the main Pokémon's Speed: how many top foes it moves before with and without the mode [m] sets. */
    private fun mode(m: Member): Pair<Double, Reason>? {
        val who = main ?: return null
        if (b.threats.isEmpty()) return null
        val n = b.threats.size
        val now = b.threats.count { it.speed < who.speed }
        val new = jobs(m)
        // The weather the main Pokémon is made for comes first: rain for Swift Swim or Electro Shot.
        val made = who.ownWeather
        if (made != null && made in m.sets && !teamSetsOwnWeather(who, others)) {
            val move = who.moves.firstOrNull { WEATHER_CHARGE_MOVES[it.id] == made }?.name
            val what = if (who.speedWeather != null) "${who.name} is twice as fast" else "${who.name}'s $move needs no charge turn"
            return (if (FIELD_SETTER_ABILITIES[m.ability] == made) 3.0 else 1.0) to Reason("mode:weather", "Sets ${made.label}: $what", 0.0, Tone.GOOD)
        }
        if (Job.TAILWIND in new && others.none { Role.TRICK_ROOM in it.roles }) {
            val then = b.threats.count { it.speed < who.speed * 2 }
            if (then > now) return (then - now).toDouble() / n to Reason("mode:tailwind", "Sets Tailwind: ${who.name} moves before $then of the top $n instead of $now", 0.0, Tone.GOOD)
        }
        if (Job.TRICK_ROOM in new && who.planSpeed < TRICK_ROOM_TOO_FAST && others.none { Role.TAILWIND in it.roles }) {
            val then = b.threats.count { it.speed > who.speed }
            if (then > now) return (then - now).toDouble() / n to Reason("mode:trickroom", "Sets Trick Room: ${who.name} moves before $then of the top $n instead of $now", 0.0, Tone.GOOD)
        }
        return null
    }

    /** Its Speed against the top foes, in the mode the team has. The pair's second is false when it is no advantage. */
    private fun speedLine(m: Member): Pair<Reason, Boolean>? {
        if (b.threats.isEmpty()) return null
        val n = b.threats.size
        val first = b.threats.count { it.speed < m.speed }
        val under = b.threats.count { it.speed > m.speed }
        val windy = b.threats.count { it.speed < m.speed * 2 }
        fun r(text: String, good: Boolean) = Reason("speed", text, 0.0, if (good) Tone.GOOD else Tone.INFO) to good
        return when {
            plan == SpeedPlan.TRICK_ROOM && m.slow -> r("Speed ${m.speed}: under Trick Room it moves before $under of the top $n", true)
            plan == SpeedPlan.TAILWIND -> r("Speed ${m.speed}: under Tailwind it moves before $windy of the top $n", windy * 2 >= n)
            first * 10 >= n * 7 -> r("Speed ${m.speed}: it moves before $first of the top $n", true)
            m.planSpeed <= SLOW_BASE_SPEED + 10 -> r("Slow (Speed ${m.speed}): it moves before $first of the top $n, $windy under Tailwind and $under under Trick Room", false)
            else -> null
        }
    }

    /** The attacks of the top foes that hit [m] super effectively and knock it out in two hits or fewer. */
    fun ownDangers(m: Member): List<WeakHit> = b.switches.threats.flatMap { g.attacksInto(it, m) }.filter { it.threatens && it.effectiveness > 1.0 }

    private fun attackOf(h: WeakHit) = "${h.threat.member.name}'s ${moveName(h.threat.member, h.attack)}"

    /** Whether someone of [who] takes [h] safely, or its Wide Guard blocks it. */
    private fun coveredBy(h: WeakHit, who: List<Member>, t: Terrain): Member? =
        who.firstOrNull { model.safety(h.threat, h.attack, it, t) != SwitchSafety.UNSAFE }

    private fun guarded(h: WeakHit, who: List<Member>) = b.doubles && h.spread && who.any { WIDE_GUARD in it.moveIds }

    /** Everything that speaks against [m] here. */
    private fun catches(m: Member, own: List<WeakHit>, read: Set<Int>): List<Catch> = buildList {
        val t = terrain(m)
        // One attack that both it and the main Pokémon fear: the heaviest case, a spread move into a double weakness.
        main?.let { who ->
            val rest = others.filter { it.slot != who.slot }
            own.mapNotNull { h ->
                val into = g.attacksInto(h.threat, who).firstOrNull { it.attack.id == h.attack.id } ?: return@mapNotNull null
                if (into.effectiveness <= 1.0 || !into.threatens) null else h to into
            }.groupBy { it.first.type }.forEach { (type, pairs) ->
                val (h, into) = pairs.maxBy { (a, c) -> (if (a.spread) 1000 else 0) + minOf(a.percent, 100.0) + minOf(c.percent, 100.0) + a.threat.weight }
                val covered = guarded(h, rest + m) || coveredBy(h, rest, t) != null
                val four = h.effectiveness >= 4.0 || into.effectiveness >= 4.0
                val base = if (four) Weight.HEAVY else Weight.REAL
                val weight = if (!covered) base else if (four) Weight.REAL else Weight.MINOR
                val both = b.doubles && h.spread
                val text = if (both) "One ${h.attack.name} from ${h.threat.member.name} hits both: ${who.name} takes ${range(into.low, into.top)}, ${m.name} ${range(h.low, h.top)}"
                else "Both fear $type: ${attackOf(h)} does ${range(into.low, into.top)} to ${who.name} and ${range(h.low, h.top)} to ${m.name}"
                add(Catch(weight, "catch:shared:$type", text, (if (four) 5.0 else 2.5) * if (covered) 0.4 else 1.0))
            }
        }
        val sharedTypes = map { it.key.substringAfterLast(':') }.toSet()
        // Its own worst danger that nobody takes for it.
        val open = own.filter { it.type !in sharedTypes && coveredBy(it, others, t) == null && !guarded(it, others + m) }
        open.maxWithOrNull(compareBy({ if (it.hits == 1) 1 else 0 }, { it.threat.weight }))?.let { h ->
            val alone = others.isEmpty()
            add(Catch(if (h.hits == 1 && !alone) Weight.REAL else Weight.MINOR, "catch:open:${h.type}",
                "${attackOf(h)} knocks it out in ${hits(h.hits ?: 2)}" + if (alone) "" else ", and nobody on your team takes that well yet", minOf(3.0, open.distinctBy { it.threat }.sumOf { it.threat.weight })))
        }
        pickFit(data, others, m, plan).let { f -> if (f.clashes) f.notes.firstOrNull { it.tone != Tone.GOOD }?.let { add(Catch(if (it.key == NO_WEATHER) Weight.HEAVY else Weight.REAL, "catch:${it.key}", fitText(m, it), 6.0)) } }
        idleWeather(m, others)?.let { add(Catch(Weight.REAL, "catch:idle", "Its ${it.label} helps none of your other Pokémon yet", 4.0)) }
        if (!m.isMega && b.megaOnly(m.id)) add(Catch(if (m.species.baseStats.total < PLAIN_STATS) Weight.REAL else Weight.MINOR, "catch:megaonly", "Players bring it as its Mega, and this team already has one".takeIf { others.any { it.isMega } } ?: "Players bring it as its Mega", 2.0))
        main?.takeIf { weatherClash(b, listOf(it.slot, m.slot), it) }?.let { who -> add(Catch(Weight.REAL, "catch:weather", weatherText(m, who), 6.0)) }
        crowdedJobLine(others, m)?.let { add(Catch(Weight.REAL, "catch:crowded", "$it on your team: one is enough", 4.0)) }
        if (m.isMega && others.any { it.isMega }) add(Catch(Weight.HEAVY, "catch:mega", "A second Mega: only one can Mega Evolve in a battle", 8.0))
        // Psychic Terrain and priority, both ways.
        if (m.ability == PSYCHIC) others.firstNotNullOfOrNull { o -> priorityMove(o)?.let { o to it } }?.let { (o, mv) ->
            add(Catch(Weight.REAL, "catch:terrain", "Its Psychic Terrain stops ${o.name}'s ${mv.name} against foes on the ground", 3.0))
        } else if (t == Terrain.PSYCHIC) priorityMove(m)?.let { mv -> add(Catch(Weight.REAL, "catch:terrain", "Your Psychic Terrain stops its ${mv.name} against foes on the ground", 3.0)) }
        m.drawback?.limit?.let { add(Catch(Weight.REAL, "catch:ability", it, 4.0)) }
        if (read.isEmpty() && jobs(m).none { it != Job.ATTACKER } && b.threats.isNotEmpty())
            add(Catch(Weight.HEAVY, "catch:weak", "It beats none of the top ${b.threats.size} one on one and brings no support move your team lacks", 6.0))
        if (plan == SpeedPlan.NONE || plan == SpeedPlan.DUAL) speedLine(m)?.takeIf { !it.second }?.let { add(Catch(Weight.MINOR, "catch:speed", it.first.text, 0.0)) }
    }.distinctBy { it.text }.sortedByDescending { it.weight }

    private fun fitText(m: Member, r: Reason): String = when (r.key) {
        "fit:toofast" -> "Too fast for your Trick Room: at Speed ${m.speed} it moves last while it is up"
        "fit:slowteam" -> "Slow for your team: Speed ${m.speed}${if (plan == SpeedPlan.TAILWIND) ", ${m.speed * 2} under Tailwind" else ""}, it moves after ${b.threats.count { it.speed > m.speed * (if (plan == SpeedPlan.TAILWIND) 2 else 1) }} of the top ${b.threats.size}"
        else -> r.text
    }

    private fun weatherText(m: Member, who: Member): String {
        val rain = FIELD_SETTER_ABILITIES[m.ability] == FieldKind.RAIN
        val own = who.damaging.firstOrNull { it.type == (if (rain) "Fire" else "Water") }
        val powered = if (rain) "Water" else "Fire"
        val parts = listOfNotNull(own?.let { "makes ${who.name}'s ${it.name} weaker" }, "makes $powered attacks into ${who.name} stronger".takeIf { who.takesFrom(powered) >= 2.0 })
        return "Its ${if (rain) "rain" else "sun"} ${parts.joinToString(" and ")}"
    }

    private fun priorityMove(m: Member): Move? = m.damaging.firstOrNull { effectivePriority(it, m.ability, 100.0, Terrain.NONE) > 0 }

    /** Reads [m] in full. */
    fun read(m: Member): HelpRead {
        val per = focus.dangers.map { it to waysAgainst(it, m) }
        val total = focus.dangers.sumOf { it.weight }
        val style = styleWays(m)
        var help = if (total <= 0.0) 0.0 else per.sumOf { (d, ws) -> d.weight * (ws.maxOfOrNull { it.strength } ?: 0.0) } / total
        // Foes to beat for their own sake: a foe, a style or a lost match is solved by whoever beats them.
        val beatsFoes = focus.foes.mapNotNull { th -> win(m, th.member)?.let { th to it } }
        val foeTotal = focus.foes.sumOf { it.weight }
        if (foeTotal > 0) {
            val share = beatsFoes.sumOf { it.first.weight } / foeTotal
            help = if (total <= 0.0) share else 0.45 * help + 0.55 * share
        }
        help = maxOf(help, (style.maxOfOrNull { it.strength } ?: 0.0) * 0.7 + help * 0.3)
        val ways = (per.flatMap { it.second } + style + beatsFoes.filter { (th, _) -> per.none { (d, ws) -> d.foe.slot == th.member.slot && ws.any { it.kind == HelpKind.THREATENS || it.kind == HelpKind.HITS_BACK } } }
            .map { (th, w) -> Way(HelpKind.THREATENS, null, (0.7 - 0.1 * w.uses) * minOf(1.0, th.weight), "Beats ${th.member.name}: ${w.text}", "threat:${th.member.id}", th.member) })

        // The same reading as every line here, so no line says it beats a foe another line says it does not.
        val beaten = b.threats.indices.filterTo(LinkedHashSet()) { k -> win(m, b.threats[k]) != null }
        val open = b.threats.indices.filter { answerOf(minOf(1.0, answered[it])) < 1.0 }
        val filled = open.filter { it in beaten }
        val fill = open.sumOf { b.weights[it] }.takeIf { it > 0 }?.let { s -> filled.sumOf { b.weights[it] } / s } ?: 0.0
        val fills = filled.mapNotNull { win(m, b.threats[it]) }.sortedBy { it.uses }

        val alsoTaken = also.sumOf { it.weight }.takeIf { it > 0 }?.let { s ->
            also.sumOf { d -> if (model.safety(d.threat, d.attack, m, terrain(m)) == SwitchSafety.SAFE) d.weight else 0.0 } / s
        } ?: 0.0
        val own = ownDangers(m)
        val back = own.groupBy { it.threat }.let { g -> g.keys.sumOf { it.weight }.takeIf { it > 0 }?.let { s -> g.filterValues { hs -> hs.all { coveredBy(it, others, terrain(m)) != null } }.keys.sumOf { it.weight } / s } ?: if (others.isEmpty()) 0.0 else 1.0 }
        val byKind = ways.groupBy { it.kind }.mapValues { (_, ws) -> ws.distinctBy { it.danger to it.key }.sumOf { it.strength * (it.danger?.weight ?: 1.0) } }
        val kind = byKind.entries.filter { it.value > 0 }.maxWithOrNull(compareBy({ it.value }, { -it.key.ordinal }))?.key?.takeIf { help >= SEEN } ?: HelpKind.FILLS
        val mode = mode(m)
        return HelpRead(m, ways, help, kind, alsoTaken, fill, fills, beaten, good(m, ways, kind, fills, own, mode?.second), catches(m, own, beaten), mode?.first ?: 0.0, back)
    }

    /** The good side, the kind's own line first, one line per fact, plain words and numbers. */
    private fun good(m: Member, ways: List<Way>, kind: HelpKind, fills: List<Win>, own: List<WeakHit>, mode: Reason?): List<Reason> {
        val out = LinkedHashMap<String, Reason>()
        /** Foes a line already says it beats, and attacks a line already says it takes: each is told once. */
        val beatenToo = HashSet<String>()
        val taken = HashSet<Pair<TeamSlot, String>>()
        fun add(key: String, text: String) { out.putIfAbsent(key, Reason("help:$key", text, 0.0, Tone.GOOD)) }
        fun way(w: Way) {
            val wins = w.kind == HelpKind.THREATENS || w.kind == HelpKind.HITS_BACK
            if (wins && w.foe != null && !beatenToo.add(w.foe.id)) return
            if (w.danger != null && !wins && !w.key.startsWith("block:wideguard") && !w.key.startsWith("block:weather") && !taken.add(w.danger.foe.slot to w.danger.attack.id)) return
            add(w.key, w.line)
        }
        // The weather the main Pokémon needs is why this one comes.
        mode?.takeIf { it.key == "mode:weather" }?.let { out["mode"] = it }
        val order = ways.sortedByDescending { it.strength * (it.danger?.weight ?: 1.0) }
        val mainWays = order.filter { it.kind == kind }.distinctBy { it.key }
        mainWays.firstOrNull()?.let(::way)
        // The same kind against another type or foe, then the other kinds, one line each.
        mainWays.drop(1).firstOrNull { it.danger?.type != mainWays.first().danger?.type }?.let(::way)
        for (k in HelpKind.entries) if (k != kind) order.firstOrNull { it.kind == k && !(it.kind == HelpKind.THREATENS && it.foe?.id in beatenToo) }?.let(::way)
        // A safe switch-in that also beats the one who brings the attack.
        if (kind == HelpKind.SAFE) focus.dangers.sortedByDescending { it.weight }.firstNotNullOfOrNull { d -> win(m, d.foe)?.takeIf { it.foe.id !in beatenToo } }?.let { w -> beatenToo += w.foe.id; add("threat:${w.foe.id}", "Beats ${w.foe.name}: ${w.text}") }
        also.sortedByDescending { it.weight }.firstOrNull { d -> hit(d, m).top <= SAFE_SWITCH_TAKEN && model.safety(d.threat, d.attack, m, terrain(m)) == SwitchSafety.SAFE }
            ?.let { d -> add("also:${d.type}", "${if (out.isEmpty()) "Takes" else "Also takes"} ${foeAttack(d)}: ${damage(hit(d, m))}") }
        back(m, ways, own)?.let { add("loop", it) }
        mode?.let { out.putIfAbsent("mode", it) }
        val nobody = if (others.size == 1) "which ${others[0].name} loses to" else "which nobody on your team beats alone"
        for (w in fills) {
            if (out.size >= GOOD_LINES) break
            if (!beatenToo.add(w.foe.id)) continue
            add("fill:${w.foe.id}", "Beats ${w.foe.name}${if (others.isEmpty()) "" else ", $nobody"}: ${w.text}")
        }
        jobLine(m, out.keys)?.let { if (out.size < GOOD_LINES) add("job", it) }
        speedLine(m)?.takeIf { it.second && out.size < GOOD_LINES }?.let { add("speed", it.first.text) }
        return out.values.take(GOOD_LINES)
    }

    /** "Switch back and forth: it takes X for Mega Pinsir, Mega Pinsir takes Rillaboom's Wood Hammer for it (12 to 15%)". */
    private fun back(m: Member, ways: List<Way>, own: List<WeakHit>): String? {
        val who = main ?: return null
        val into = ways.filter { it.kind == HelpKind.SAFE && it.danger?.victim?.slot == who.slot }.maxByOrNull { it.danger!!.weight } ?: return null
        val t = terrain(m)
        val home = own.filter { model.safety(it.threat, it.attack, who, t) == SwitchSafety.SAFE }.maxByOrNull { it.threat.weight } ?: return null
        val h = model.hit(home.threat.member, who, home.attack, terrain = t)
        return "Switch back and forth: it takes ${foeAttack(into.danger!!)}, and ${who.name} takes ${attackOf(home)} for it" + if (h.immunity != null) ", which does ${damage(h)}" else " (${damage(h)})"
    }

    /** A support job the team has none of, in plain words; never one the team's own field stops. */
    private fun jobLine(m: Member, told: Set<String>): String? {
        val new = jobs(m)
        return when {
            Job.FAKE_OUT in new && b.doubles && terrain(m) != Terrain.PSYCHIC -> "Fake Out stops one foe for a turn while ${main?.name ?: "its partner"} attacks"
            Job.REDIRECTION in new && b.doubles && told.none { it.startsWith("block:pull") } -> m.moves.firstOrNull { it.id in REDIRECT_MOVES }?.let { "${it.name} keeps single attacks off ${main?.name ?: "its partner"}" }
            Job.INTIMIDATE in new && "block:intimidate" !in told -> "Intimidate lowers the foes' Attack when it comes in"
            Job.SCREENS in new && told.none { it.startsWith("block:screen") } -> m.moves.filter { it.id in SCREEN_MOVES }.joinToString(" and ") { it.name }.ifEmpty { null }?.let { "$it cuts the damage on your whole side" }
            Job.TAILWIND in new && "mode" !in told -> "Sets Tailwind: your side's Speed doubles for four turns"
            Job.TRICK_ROOM in new && "mode" !in told && "block:trickroom" !in told -> "Sets Trick Room: the slower side moves first for five turns"
            Job.SPEED_CONTROL in new -> m.moves.firstOrNull { it.id in SLOWING }?.let { "${it.name} slows foes down" }
            else -> null
        }
    }

    private companion object {
        const val PSYCHIC = "psychicsurge"
        val STOP_PRIORITY = setOf("armortail", "queenlymajesty", "dazzling")
        val TAUNT_PROOF = setOf("oblivious", "aromaveil", "goodasgold", "magicbounce")
        val SLOWING = setOf("icywind", "electroweb", "thunderwave", "bulldoze", "rocktomb", "scaryface", "glare", "nuzzle")
    }
}

internal fun hits(n: Int): String = if (n == 1) "one hit" else "$n hits"

/** "20 to 24%". */
internal fun range(low: Double, top: Double): String = if (low.roundToInt() == top.roundToInt()) "${top.roundToInt()}%" else "${low.roundToInt()} to ${top.roundToInt()}%"

/** "Rillaboom, Milotic and 2 more". */
internal fun names(list: List<String>, max: Int = 3): String {
    val l = list.distinct()
    return when {
        l.size == 1 -> l[0]
        l.size <= max -> l.dropLast(1).joinToString() + " and " + l.last()
        else -> l.take(max - 1).joinToString() + " and ${l.size - max + 1} more"
    }
}
