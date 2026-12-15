package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.damage.ATE
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.SPREAD_TARGETS
import app.pokihelp.core.domain.damage.NO_TYPE_CHANGE
import app.pokihelp.core.domain.damage.TERRAIN_SETTERS
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.damage.calcMoveDamage
import app.pokihelp.core.domain.damage.doublesSpeedIn
import app.pokihelp.core.domain.damage.moveAccuracy
import app.pokihelp.core.domain.damage.resolveMove
import app.pokihelp.core.domain.multiplier
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.feature.calc.withSp
import app.pokihelp.feature.teams.abilityIds
import app.pokihelp.feature.teams.battleSpecies
import kotlin.math.roundToInt

/** What the rest of the team has and lacks, from the other filled slots (spec 5.6). */
class TeamNeeds(
    others: List<Member>, threats: List<Member>, /** What Best 6 builds for; null: advice on a team the user edits. */ val plan: TeamPlan? = null, chartTypes: (String, List<String>) -> Double,
) {
    private val speedPlan = plan == TeamPlan.TRICK_ROOM || plan == TeamPlan.TAILWIND // the plan's setter is on the team or on its way
    val speedControl = speedPlan || others.any { m -> m.speedSources.any { !it.item } }
    val trSetter = plan == TeamPlan.TRICK_ROOM || others.any { Role.TRICK_ROOM in it.roles }
    val tailwindOrTrSetter = speedPlan || others.any { Role.TRICK_ROOM in it.roles || Role.TAILWIND in it.roles }
    val slowOthers = others.count { it.slow }
    val fakeOut = others.any { Role.FAKE_OUT in it.roles }
    val redirection = others.any { Role.REDIRECTION in it.roles }
    val intimidate = others.any { Role.INTIMIDATE in it.roles }
    val setters: Set<FieldKind> = others.flatMapTo(HashSet()) { it.sets.keys } + setOfNotNull(plan?.weather)
    val abilitySetters: Set<FieldKind> = others.mapNotNullTo(HashSet()) { FIELD_SETTER_ABILITIES[it.ability] } + setOfNotNull(plan?.weather)
    val fieldUsers: Map<FieldKind, List<Member>> = FieldKind.entries.associateWith { f -> others.filter { (it.uses[f] ?: 0.0) > 0 } }
    /** Types nothing on the rest of the team hits super-effectively (all types when nobody attacks yet). */
    val gapTypes: List<String> = ALL_TYPES.filter { t -> others.none { m -> m.coverage.any { chartTypes(it.type, listOf(t)) > 1.0 } } }
    val gapMask: Int = gapTypes.fold(0) { m, t -> m or (1 shl ALL_TYPES.indexOf(t)) }
    val frailAttackers = others.count { it.frail && !it.support }
    val physicalThreats = threats.count { it.physical }
    val spreadThreats = threats.count { it.spreadMoves.isNotEmpty() }

    /** Whether a build with this ability and these moves sets the plan up. */
    fun setsPlan(ability: String?, form: Species, moves: List<String>): Boolean = when (plan) {
        TeamPlan.TRICK_ROOM -> "trickroom" in moves
        TeamPlan.TAILWIND -> "tailwind" in moves
        else -> plan?.weather != null && (plan.weather == FIELD_SETTER_ABILITIES[if (form.isMega) form.abilities.slot0 else ability] || moves.any { FIELD_SETTER_MOVES[it] == plan.weather })
    }

    /** A plan member too slow to race: Speed SP would buy it nothing (Tailwind does reward them). */
    fun slowBuild(spe: Int): Boolean = (plan?.weather != null || plan == TeamPlan.ATTACK) && spe <= PLAN_SLOW_SPEED

    /** Whether a member with base Speed [spe] is built for a slow team: Best 6 wants a Trick Room setter for that, an edited team hints at it with two slow members. */
    fun trTeam(spe: Int): Boolean = if (plan == null || plan == TeamPlan.AROUND) trSetter || slowOthers + (if (spe <= SLOW_BASE_SPEED) 1 else 0) >= 2 else trSetter
}

/** Extra move value of [SOFTEN_MOVES] in the bulky plan. */
private const val BULKY_SOFTEN = 25.0

/** A plain target for comparing a move with and without weather: no type, no ability, equal defenses. */
private val DUMMY_STATS = Stats(300, 100, 100, 100, 100, 100)

/** One chosen move with its utility (0-100) and why. */
data class Pick(val move: Move, val value: Double, val reasons: List<Reason>)

/** A full proposed build: the slot (item untouched) and the reasons behind each piece. */
data class Proposal(
    val slot: TeamSlot,
    val picks: List<Pick>,
    val abilityReasons: List<Reason>,
    val natureReasons: List<Reason>,
    val spReasons: List<Reason>,
    val speedTarget: SpeedTarget?,
)

/** Proposed builds (spec 5.6): greedy moves by utility, then ability, nature and Stat Points for the team's needs. */
class BuildAdvisor(private val data: GameData, private val doubles: Boolean, private val threats: List<Member>) {
    private val chart = data.typeChart
    private fun mult(type: String, defending: List<String>) = multiplier(chart, type, defending)
    private val typeIdx = ALL_TYPES.withIndex().associate { it.value to it.index }
    /** Single-type chart and each threat's multipliers by attacking type index: move choice checks these thousands of times. */
    private val single = Array(ALL_TYPES.size) { a -> DoubleArray(ALL_TYPES.size) { d -> mult(ALL_TYPES[a], listOf(ALL_TYPES[d])) } }
    private val threatTakes = threats.map { t -> DoubleArray(ALL_TYPES.size) { a -> mult(ALL_TYPES[a], t.types) } }
    /** Bit masks by attacking type: defending single types (bit d) and scored threats (bit k) it hits super-effectively. */
    private val typeSe = IntArray(ALL_TYPES.size) { a -> (0 until ALL_TYPES.size).fold(0) { m, d -> if (single[a][d] > 1.0) m or (1 shl d) else m } }
    private val threatSe = IntArray(ALL_TYPES.size) { a -> threats.indices.fold(0) { m, k -> if (threatTakes[k][a] > 1.0) m or (1 shl k) else m } }
    private fun typeSeOf(type: String) = typeIdx[type]?.let { typeSe[it] } ?: 0
    private fun threatSeOf(type: String) = typeIdx[type]?.let { threatSe[it] } ?: 0
    /** Damaging moves that the status table also values (5.6): the higher of the two counts. */
    private val tableDamaging = setOf(FAKE_OUT, "icywind", "electroweb", "nuzzle", "snarl", "clearsmog", "pollenpuff")
    fun needs(others: List<Member>, plan: TeamPlan? = null) = TeamNeeds(others, threats, plan, ::mult)

    private fun Move.isAttack() = category != "Status" && id != FAKE_OUT && (power > 0 || id in VARIABLE_POWER)

    /** Moves worth considering: learnable, in the data, never recharge moves or fixed-damage moves. */
    fun learnable(species: Species): List<Move> = species.learnset.mapNotNull(data.movesById::get).filter {
        it.id !in RECHARGE_MOVES && (it.category == "Status" || it.power > 0 || it.id in VARIABLE_POWER)
    }.sortedBy { it.id }

    /**
     * Proposes moves, ability, nature and SP for [slot]'s species among [others]; the item stays as it is. [forced]: moves it must
     * run (a plan's setter move).
     */
    fun propose(slot: TeamSlot, others: List<Member>, needs: TeamNeeds = needs(others), forced: List<String> = emptyList()): Proposal {
        val species = data.speciesById.getValue(slot.speciesId!!)
        val form = battleSpecies(data, slot)!!
        val known = learnable(species)
        val firstAbility = chooseAbility(species, form, known.mapTo(HashSet()) { it.id }, needs, slot).first
        val moves = if (needs.plan == null) known else known.map { asUsed(it, form, firstAbility, needs.plan.weather) }
        val trTeam = needs.trTeam(form.baseStats.spe)
        val first = pickMoves(form, firstAbility, moves, needs, trTeam, forced)
        val kept = needs.plan == TeamPlan.AROUND || needs.setsPlan(firstAbility, form, first.map { it.move.id }) // the team is built on it staying
        val picks = if (kept && first.any { it.move.id in SELF_KO_MOVES }) {
            pickMoves(form, firstAbility, moves.filter { it.id !in SELF_KO_MOVES }, needs, trTeam, forced)
        } else first
        val (ability, abilityReasons) = chooseAbility(species, form, picks.mapTo(HashSet()) { it.move.id }, needs, slot)
        val attacks = picks.map { it.move }.filter { it.isAttack() }
        val support = attacks.size < 2
        // Trick Room itself always goes last, so its setter never needs Speed.
        val trMember = trTeam && (if (needs.plan == TeamPlan.TRICK_ROOM) forced.isNotEmpty() || form.baseStats.spe <= PLAN_TR_SPEED else form.baseStats.spe <= SLOW_BASE_SPEED)
        val tank = support || needs.plan == TeamPlan.BULKY
        val w = needs.plan?.weather?.asWeather()
        val slow = needs.slowBuild(form.baseStats.spe) && !(w != null && doublesSpeedIn(battleAbility(slot.copy(ability = ability), form), w))
        // A plan build raises the stat behind its best attack (not Body Press or Explosion), so Eruption never comes with Adamant.
        val aimed = if (needs.plan == null) attacks else {
            val own = attacks.filter { it.id !in DEF_AS_ATTACK && it.id !in AWKWARD_MOVES }.ifEmpty { attacks }
            own.filter { it.category == own.first().category }
        }
        val (nature, natureReasons) = chooseNature(form, picks.map { it.move }, aimed, tank, trMember, needs, slow)
        val (sp, spReasons, target) = chooseSp(form, nature, aimed, tank, trMember, needs, slow)
        val built = slot.copy(ability = ability, nature = nature, sp = sp, moves = List(4) { picks.getOrNull(it)?.move?.id })
        return Proposal(built, picks, abilityReasons, natureReasons, spReasons, target)
    }

    /** Greedy: four picks, each re-scored against the picks so far; at least 2 attacks (1 for a support). */
    fun pickMoves(form: Species, ability: String?, moves: List<Move>, needs: TeamNeeds, trTeam: Boolean, forced: List<String> = emptyList()): List<Pick> {
        val picks = ArrayList<Pick>(4)
        val speed32 = statsAt50(form.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.HARDY, data.rules.maxSpPerStat).spe
        val slower = threats.count { it.speed > speed32 } * 2 > threats.size
        forced.forEach { id -> moves.firstOrNull { it.id == id }?.let { picks += utility(it, picks, form, ability, needs, trTeam, slower) } }
        repeat(4 - picks.size) {
            val support = (form.baseStats.atk < 90 && form.baseStats.spa < 90) || picks.any { it.move.id in REDIRECT_MOVES || it.move.id == "trickroom" }
            val mustAttack = (if (support) 1 else 2) - picks.count { it.move.isAttack() } >= 4 - picks.size
            val best = moves.asSequence().filter { m -> picks.none { it.move.id == m.id } && (!mustAttack || m.isAttack()) }
                .map { utility(it, picks, form, ability, needs, trTeam, slower, explain = false) }.filter { it.value > 0 }
                .minWithOrNull(compareBy<Pick>({ -it.value }, { it.move.id })) ?: return picks
            picks += utility(best.move, picks, form, ability, needs, trTeam, slower)
        }
        return picks
    }

    /** A move's utility against [picks] (spec 5.6); status moves from the table, damaging ones from power and team fit. */
    fun utility(move: Move, picks: List<Pick>, form: Species, ability: String?, needs: TeamNeeds, trTeam: Boolean, slower: Boolean, explain: Boolean = true): Pick {
        val table = (if (move.category == "Status" || move.id in tableDamaging) statusValue(move, picks, form, ability, needs, trTeam) else null)
            ?.let { if (needs.plan == TeamPlan.BULKY && move.id in SOFTEN_MOVES) it.copy(value = it.value + BULKY_SOFTEN) else it }
        if (move.category == "Status" || move.id == FAKE_OUT) return table ?: Pick(move, 5.0, listOf(reason(move, "Support move")))
        // Eruption is only worth its 150 power to a Pokémon that moves before it is hit.
        val real = if (move.id in FALLING_MOVES) move.copy(power = (move.power * hpWhenActing(form, ability, needs, picks.any { it.move.id == "trickroom" })).roundToInt().coerceAtLeast(1)) else move
        val dmg = damageUtility(real, picks, form, ability, needs, slower, explain).copy(move = move)
        return if (table != null && table.value > dmg.value) table else dmg
    }

    private val actingHp = HashMap<String, Double>() // guarded by itself

    /**
     * The share of its HP [form] has left when it attacks, over the scored threats: all of it when it moves first (Trick Room on the
     * team turns that around), else what their best hit leaves, with the same Doubles allowance as the duels.
     */
    private fun hpWhenActing(form: Species, ability: String?, needs: TeamNeeds, setsTrickRoom: Boolean): Double {
        if (threats.isEmpty()) return 1.0
        val per = data.rules.maxSpPerStat
        val reversed = needs.trSetter || setsTrickRoom
        val w = needs.plan?.weather?.asWeather()
        val doubled = needs.plan == TeamPlan.TAILWIND || w != null && doublesSpeedIn(if (form.isMega) form.abilities.slot0 else ability, w)
        return synchronized(actingHp) { actingHp["${form.id}/$reversed/$doubled"] } ?: run {
            val slow = form.baseStats.spe <= PLAN_SLOW_SPEED || reversed
            val stats = statsAt50(form.baseStats, Stats(per, 0, 0, 0, 0, if (slow) 0 else per), Nature.HARDY, per)
            val me = Battler(form.types, stats, speciesId = form.id, weightKg = form.weightkg)
            val mine = stats.spe * if (doubled) 2 else 1
            val field = Field(doubles = doubles)
            threats.map { t ->
                if (if (reversed) mine < t.speed else mine > t.speed) return@map 1.0
                val hit = t.damaging.maxOfOrNull { mv -> calcMoveDamage(t.attacker, me, mv, field, chart).hits.sumOf { it.rolls.average() } } ?: 0.0
                (1 - hit / stats.hp * (1 + if (doubles) PARTNER_HIT else 0.0)).coerceAtLeast(0.0)
            }.average().also { synchronized(actingHp) { actingHp["${form.id}/$reversed/$doubled"] = it } }
        }
    }

    private fun reason(move: Move, text: String) = Reason("move:${move.id}", text, 0.0, Tone.GOOD)

    fun damageUtility(move: Move, picks: List<Pick>, form: Species, ability: String?, needs: TeamNeeds, slower: Boolean, explain: Boolean = true): Pick {
        val b = form.baseStats
        val power = if (move.power <= 0) VARIABLE_POWER_VALUE else if (move.id in MULTI_HIT) defaultHitsPower(move) else move.power
        val stab = move.type in form.types
        val stabMod = if (!stab) 1.0 else if (ability == "adaptability") 2.0 else 1.5
        val atk = b.atk * if (ability in DOUBLE_ATTACK) 2 else 1 // Huge Power and Pure Power make it a physical attacker
        val stat = when { move.id in DEF_AS_ATTACK -> b.def; move.category == "Physical" -> atk; else -> b.spa }
        val fit = stat.toDouble() / maxOf(atk, b.spa, 1)
        val spread = doubles && move.target in SPREAD_TARGETS
        val plan = needs.plan != null
        // In Doubles a spread move does 1.5 times one hit's damage in all, but never focuses one foe; one that hits the partner too is worth less than a single hit.
        val both = if (!spread) 1.0 else if (!plan) 1.15 else if (move.target == "allAdjacentFoes") 1.25 else 0.9
        val eff = power * stabMod * (move.accuracy ?: 100) / 100.0 * fit * both
        var u = minOf(if (plan) 110.0 else 90.0, 0.45 * eff)
        val texts = if (explain) mutableListOf((if (stab) "STAB ${move.type}" else "${move.type} coverage") + if (spread) ", hits both foes" else "") else null
        var earlierTypes = 0
        var earlierThreats = 0
        var sameType = false
        var sameShape = false // Heat Wave for both foes and Weather Ball for one, or Wood Hammer and Grassy Glide, are different tools
        var ownKind = false
        var otherKind = false
        for (p in picks) if (p.move.category != "Status") {
            earlierTypes = earlierTypes or typeSeOf(p.move.type)
            earlierThreats = earlierThreats or threatSeOf(p.move.type)
            if (p.move.type == move.type) { sameType = true; if ((p.move.target in SPREAD_TARGETS) == spread && (p.move.priority > 0) == (move.priority > 0) && (p.move.id in PIVOT_MOVES) == (move.id in PIVOT_MOVES)) sameShape = true }
            if (p.move.isAttack()) { if (p.move.category == move.category) ownKind = true else otherKind = true }
        }
        val gaps = typeSeOf(move.type) and needs.gapMask and earlierTypes.inv()
        if (gaps != 0) {
            u += if (plan) minOf(9.0, 3.0 * Integer.bitCount(gaps)) else minOf(18.0, 6.0 * Integer.bitCount(gaps))
            texts?.add("Covers ${ALL_TYPES.indices.filter { gaps and (1 shl it) != 0 }.take(3).joinToString(" and ") { ALL_TYPES[it] }}, your team's gaps")
        }
        val hit = threatSeOf(move.type) and earlierThreats.inv()
        if (hit != 0) {
            u += minOf(12.0, 4.0 * Integer.bitCount(hit))
            texts?.add("Hits ${threats.indices.filter { hit and (1 shl it) != 0 }.take(2).joinToString(" and ") { threats[it].name }} (Sample) super-effectively")
        }
        if (move.priority > 0 && (slower || plan)) { u += if (!plan) 8 else if (stab) 38 else 12; texts?.add("Priority: hits before faster foes") }
        if (move.id in PIVOT_MOVES) { u += if (!plan) 10 else if (ability == INTIMIDATE) 40 else 22; texts?.add("Switches out after the hit") }
        if (plan && move.priority > 0 && TERRAIN_SETTERS[if (form.isMega) form.abilities.slot0 else ability] == Terrain.PSYCHIC) u -= 60 // its own terrain stops it
        if (plan) SELF_DROPS[move.id]?.let { u -= it } // stat drops leave it easier to knock out or weaker next turn
        if (sameType) u -= if (!plan) 35 else if (doubles && !sameShape) 15 else 60
        if (plan && otherKind && !ownKind) u -= 20 // its nature raises one attack stat: a lone move of the other kind is weak
        if (plan && fit < 0.85) u -= 20 // off its weaker attack, which the nature lowers too
        val charged = WEATHER_CHARGE_MOVES[move.id]?.let { it in needs.setters || FIELD_SETTER_ABILITIES[ability] == it } == true
        if ((move.id in AWKWARD_MOVES && !charged) || move.priority < 0 || plan && move.id in UNRELIABLE_MOVES) u -= if (plan) 2 * AWKWARD_PENALTY else AWKWARD_PENALTY
        if (plan && (move.recoil || move.id == "foulplay")) u -= 10 // it hurts its user; Foul Play hangs on the target's Attack
        if (plan && move.id in DRAIN_MOVES) u += 10
        return Pick(move, u, texts?.map { reason(move, it) } ?: emptyList())
    }

    /** Spec 5.6 status table, Doubles / Singles; null for moves it does not list. */
    private fun statusValue(move: Move, picks: List<Pick>, form: Species, ability: String?, needs: TeamNeeds, trTeam: Boolean): Pick? {
        val ids = picks.map { it.move.id }
        val plan = needs.plan != null
        // It helps more than it hits: weak attack stats, or its job is setting the plan up.
        val helper = plan && (form.baseStats.atk < 90 && form.baseStats.spa < 90 || ids.any { it == "trickroom" || it == "tailwind" })
        // Prankster puts status moves first; Psychic Terrain from its own ability stops its priority moves against grounded foes.
        val quick = plan && ability == "prankster"
        val psychic = plan && TERRAIN_SETTERS[if (form.isMega) form.abilities.slot0 else ability] == Terrain.PSYCHIC
        // Redirection, or Fake Out on a bulky Pokémon, already buys the safe turn Protect would: their users want another tool.
        val bulky = form.baseStats.hp * (form.baseStats.def + form.baseStats.spd) >= 15_000
        val covered = ids.any { it in REDIRECT_MOVES || it == FAKE_OUT && bulky }
        // Its ability sets the plan's weather on entry, so its own first turn is free for Tailwind.
        val skySetter = plan && needs.plan?.weather != null && FIELD_SETTER_ABILITIES[if (form.isMega) form.abilities.slot0 else ability] == needs.plan.weather
        fun v(d: Double, s: Double, text: String) = Pick(move, if (doubles) d else s, listOf(reason(move, text)))
        fun v(both: Double, text: String) = v(both, both, text)
        return when (val id = move.id) {
            in PROTECT_MOVES -> if (ids.any { it in PROTECT_MOVES }) null else v(if (!plan) 62.0 else if (covered) 40.0 else 88.0, 20.0, if (doubles) "Blocks a turn of double attacks" else "Scouts a turn safely")
            FAKE_OUT -> if (psychic) v(0.0, "Its own Psychic Terrain stops it") else if (needs.plan?.needsSetter == true) v(92.0, 20.0, "Stops one foe on the turn the plan goes up") else if (needs.fakeOut) v(if (needs.plan != null) 72.0 else 40.0, 10.0, "A second Fake Out for turn 1") else v(if (needs.plan != null) 92.0 else 70.0, 10.0, "Your team has no Fake Out")
            "tailwind" -> when {
                !doubles -> v(30.0, "Doubles your side's Speed")
                // Only a Trick Room plan gives up Tailwind; other teams run both and pick one per battle.
                if (plan) needs.plan == TeamPlan.TRICK_ROOM else trTeam -> v(0.0, "Clashes with Trick Room")
                !needs.speedControl -> v(if (quick || skySetter) 95.0 else 66.0, "Your team has no speed control")
                else -> v(if (quick || skySetter) 80.0 else if (plan) 55.0 else 35.0, "Backs up your speed control")
            }
            "trickroom" -> when {
                !doubles -> v(25.0, "Slower Pokémon move first")
                trTeam && !needs.trSetter -> v(66.0, "Sets Trick Room for your slow team")
                needs.trSetter -> v(40.0, "A second Trick Room setter")
                else -> v(10.0, "Slower Pokémon move first")
            }
            "icywind", "electroweb" -> v(if (needs.speedControl) 30.0 else 45.0, if (needs.speedControl) "Slows both foes" else "Your team has no speed control")
            in PARALYSIS_MOVES -> v(30.0, "Paralysis halves a foe's Speed")
            in REDIRECT_MOVES -> when {
                !doubles -> v(0.0, "")
                plan && !needs.redirection -> v(if (needs.tailwindOrTrSetter) 96.0 else 85.0, "Keeps attacks off its partner")
                !needs.redirection && needs.tailwindOrTrSetter -> v(60.0, "Keeps attacks off your setter")
                !needs.redirection && needs.frailAttackers >= 2 -> v(60.0, "Keeps attacks off your frail attackers")
                else -> v(35.0, "Pulls attacks away from a partner")
            }
            "helpinghand" -> v(if (helper) 62.0 else 30.0, 0.0, "Boosts a partner's attack")
            "wideguard" -> v(if (needs.spreadThreats >= 3) (if (helper) 70.0 else 40.0) else 15.0, 0.0, "Blocks spread moves")
            "quickguard" -> v(15.0, "Blocks priority moves")
            "spore" -> v(if (plan) 85.0 else 55.0, "Puts a foe to sleep")
            "sleeppowder" -> v(if (plan) 70.0 else 40.0, "Puts a foe to sleep")
            "yawn" -> v(25.0, "Makes a foe fall asleep next turn")
            "willowisp" -> v(35.0 + if (needs.physicalThreats >= 3) 10.0 else 0.0, "Burns physical attackers")
            "snarl" -> v(35.0, "Lowers both foes' Sp. Atk")
            "partingshot" -> v(if (!plan) 35.0 else if (ability == INTIMIDATE) 92.0 else 64.0, if (ability == INTIMIDATE) "Weakens a foe and switches out, so Intimidate can come back" else "Weakens a foe and switches out")
            "taunt" -> v(if (helper || quick) 45.0 else 30.0, "Stops foe setup and Trick Room")
            "encore" -> v(if (quick) 80.0 else if (helper) 60.0 else 25.0, "Locks a foe into its last move")
            "haze", "clearsmog" -> v(20.0, "Removes foe stat boosts")
            in HEAL_MOVES -> if (needs.plan == TeamPlan.BULKY) v(64.0, "Heals itself") else if (id in OVERALL_HEALS) v(30.0, 45.0, "Heals itself") else null
            in SETUP_MOVES -> {
                val physical = picks.count { it.move.category == "Physical" && it.move.id != FAKE_OUT }
                val special = picks.count { it.move.category == "Special" }
                val ready = when (id) { in PHYSICAL_SETUP -> physical >= 2; in SPECIAL_SETUP -> special >= 2; else -> physical >= 2 || special >= 2 }
                if (ready && ids.none { it in SETUP_MOVES }) v(30.0, 45.0, "Boosts its attacks") else v(0.0, "")
            }
            in FIELD_SETTER_MOVES -> {
                val f = FIELD_SETTER_MOVES.getValue(id)
                val users = needs.fieldUsers.getValue(f)
                val fits = needs.plan == null || f == needs.plan.weather // a plan team doesn't spend a turn on another field
                if (users.isNotEmpty() && f !in needs.abilitySetters && fits) v(40.0, "Sets ${f.label} for ${users.joinToString(", ") { it.name }}") else v(5.0, "Sets ${f.label}")
            }
            "reflect", "lightscreen" -> v(if (quick) 72.0 else if (helper) 50.0 else 30.0, "Halves one kind of hit for five turns")
            "auroraveil" -> if (FieldKind.SNOW in needs.setters) v(if (needs.plan == TeamPlan.SNOW) 68.0 else 50.0, "Snow team: halves hits for five turns") else v(0.0, "")
            "pollenpuff", "allyswitch" -> v(20.0, "Flexible support")
            else -> null
        }
    }

    /** The best ability by the 5.6 value table; Megas keep the Mega's ability. Ties keep the current one, then slot order. */
    fun chooseAbility(species: Species, form: Species, moveIds: Set<String>, needs: TeamNeeds, slot: TeamSlot): Pair<String?, List<Reason>> {
        if (form.isMega) {
            val mega = data.abilitiesById[form.abilities.slot0]?.name ?: form.abilities.slot0
            return (slot.ability ?: species.abilities.slot0) to listOf(Reason("ability:mega", "Mega Evolves: its ability becomes $mega", 0.0, Tone.INFO))
        }
        val options = abilityIds(species).filter { it in data.abilitiesById || it == species.abilities.slot0 }
        val scored = options.map { it to abilityValue(it, moveIds, needs, form) }
        val best = scored.minWithOrNull(compareBy({ -it.second.first }, { if (it.first == slot.ability) 0 else 1 }, { options.indexOf(it.first) }))!!
        return best.first to listOf(Reason("ability:${best.first}", best.second.second, 0.0, Tone.GOOD))
    }

    private fun abilityValue(id: String, moveIds: Set<String>, needs: TeamNeeds, form: Species): Pair<Double, String> {
        val name = data.abilitiesById[id]?.name ?: id
        if (needs.plan?.weather != null && (FIELD_SETTER_ABILITIES[id]?.weather == true || FIELD_USER_ABILITIES[id]?.first?.weather == true)) {
            return planAbility(id, needs.plan.weather, name, form.baseStats.atk < 90 && form.baseStats.spa < 90)
        }
        FIELD_SETTER_ABILITIES[id]?.let { f ->
            if (!f.weather) return 8.0 to "$name: sets ${f.label} on entry"
            val users = needs.fieldUsers.getValue(f)
            return if (users.isNotEmpty()) 9.0 to "$name: sets ${f.label} for ${users.joinToString(", ") { it.name }}" else 5.0 to "$name: sets ${f.label} on entry"
        }
        FIELD_USER_ABILITIES[id]?.let { (f, _) ->
            return if (f in needs.setters) 6.0 to "$name: your team sets ${f.label}" else 1.0 to name
        }
        return when (id) {
            INTIMIDATE -> (if (doubles) 10.0 else 6.0) to if (needs.intimidate) "Intimidate: weakens physical attackers" else "Intimidate: your team has none"
            "liquidvoice", "dragonsmaw", "transistor" -> (if (needs.plan != null) 6.0 else if (id in POWER_BONUS) 5.0 else 1.0) to if (needs.plan != null || id in POWER_BONUS) "$name: stronger attacks" else name
            "levitate" -> 6.0 to "Levitate: immune to Ground"
            "prankster" -> if (moveIds.any { it in setOf("tailwind", "thunderwave", "trickroom", "glare", "scaryface", "encore", "reflect", "lightscreen") }) (if (needs.plan != null) 12.0 else 7.0) to "Prankster: speed control moves go first" else 1.0 to name
            "multiscale" -> 5.0 to "Multiscale: halves the first hit"
            "regenerator" -> 4.0 to "Regenerator: heals when it switches out"
            "defiant", "competitive" -> 4.0 to "$name: punishes Intimidate"
            "friendguard" -> (if (doubles) 3.0 else 1.0) to "Friend Guard: softens hits on its partner"
            "innerfocus" -> 3.0 to "Inner Focus: no flinch, no Intimidate"
            in POWER_BONUS -> 5.0 to "$name: stronger attacks"
            else -> 1.0 to name
        }
    }

    /** In a weather plan its own setter and users come first, and another weather's setter is the last choice. */
    /** [helper]: it helps more than it hits, so a Speed ability does little for it. */
    private fun planAbility(id: String, weather: FieldKind, name: String, helper: Boolean): Pair<Double, String> {
        if (FIELD_SETTER_ABILITIES[id] == weather) return 20.0 to "$name: sets ${weather.label} on entry"
        val use = FIELD_USER_ABILITIES[id] ?: return 0.0 to name
        return (if (use.first == weather) 1.0 + (if (helper) 4.0 else 11.0) * use.second else 1.0) to if (use.first == weather) "$name: your team sets ${weather.label}" else name
    }

    private val usedMoves = HashMap<String, Move>() // guarded by itself

    /**
     * [move] as [form] really uses it with [ability] and [weather] up: the damage engine's own type, power and accuracy, with the
     * move's id kept. So the choice of moves sees Weather Ball as a Fire move in sun, Pixilate Hyper Voice as a Fairy move and a
     * Water move as half as strong in sun.
     */
    private fun asUsed(move: Move, form: Species, ability: String?, weather: FieldKind?): Move {
        if (!move.isAttack() || move.power <= 0) return move
        val key = "${move.id}/${form.id}/$ability/$weather"
        synchronized(usedMoves) { usedMoves[key]?.let { return it } }
        return worked(move, form, ability, weather).also { synchronized(usedMoves) { usedMoves[key] = it } }
    }

    private fun worked(move: Move, form: Species, ability: String?, weather: FieldKind?): Move {
        val own = if (form.isMega) form.abilities.slot0 else ability
        val bare = Battler(form.types, form.baseStats, speciesId = form.id, weightKg = form.weightkg)
        val user = bare.copy(ability = own.takeIf { it != "adaptability" }) // its higher STAB is counted where moves are valued
        val target = Battler(emptyList(), DUMMY_STATS)
        val off = Field(doubles = doubles)
        val on = off.copy(weather = weather?.asWeather() ?: Weather.NONE, terrain = TERRAIN_SETTERS[own] ?: Terrain.NONE)
        fun mean(b: Battler, f: Field) = calcMoveDamage(b, target, move, f, chart).hits.sumOf { it.rolls.average() }
        fun stab(type: String) = if (type in form.types) 1.5 else 1.0
        val before = mean(bare, off)
        if (before <= 0.0) return move
        val type = if (move.type == "Normal" && move.id !in NO_TYPE_CHANGE && own in ATE) ATE.getValue(own!!) else if (own == "liquidvoice" && move.has("sound")) "Water" else resolveMove(move, user, target, on).type
        val power = move.power * mean(user, on) / before * stab(move.type) / stab(type)
        return move.copy(
            type = type, power = power.roundToInt().coerceAtLeast(1), accuracy = moveAccuracy(move, user, target, on),
            priority = if (move.id == "grassyglide" && on.terrain == Terrain.GRASSY) 1 else move.priority,
        )
    }

    private fun nature(plus: Stat?, minus: Stat?) = Nature.entries.first { it.plus == plus && it.minus == minus }

    /** Spec 5.6 nature rules; [attacks] excludes Fake Out, [moves] is every pick. */
    fun chooseNature(form: Species, moves: List<Move>, attacks: List<Move>, support: Boolean, trMember: Boolean, needs: TeamNeeds, slow: Boolean = false): Pair<Nature, List<Reason>> {
        val b = form.baseStats
        val phys = attacks.count { it.category == "Physical" }
        val spec = attacks.size - phys
        val mixed = phys >= 2 && spec >= 2
        val physical = if (phys != spec) phys > spec else b.atk >= b.spa
        fun r(text: String, tone: Tone = Tone.GOOD) = Reason("nature", text, 0.0, tone)
        if (trMember) {
            val n = when {
                support -> if (b.def <= b.spd) Nature.RELAXED else Nature.SASSY
                physical -> Nature.BRAVE
                else -> Nature.QUIET
            }
            return n to listOf(r("Trick Room: slower moves first"))
        }
        if (support) {
            val plus = if (needs.physicalThreats >= 3) Stat.DEF else Stat.SPD
            val noPhysical = moves.none { it.category == "Physical" }
            val n = nature(plus, if (noPhysical) Stat.ATK else Stat.SPA)
            val why = if (plus == Stat.DEF) "most sample threats hit physically" else "takes special hits better"
            return n to listOf(r("Support: more ${if (plus == Stat.DEF) "Defense" else "Sp. Def"}, $why"))
        }
        if (mixed) {
            val n = if (b.atk >= b.spa) Nature.LONELY else Nature.MILD
            return n to listOf(r("Mixed attacker: raises its better attack, lowers Defense"))
        }
        val plusN = if (physical) Nature.JOLLY else Nature.TIMID
        val neutralN = if (physical) Nature.ADAMANT else Nature.MODEST
        if (slow) return neutralN to listOf(r("Too slow to race: ${neutralN.displayName} takes the power"))
        val max = Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat)
        val fast = statsAt50(b, max, plusN, data.rules.maxSpPerStat).spe
        val plain = statsAt50(b, max, neutralN, data.rules.maxSpPerStat).spe
        val gained = threats.filter { it.speed in plain until fast }.sortedByDescending { it.speed }
        val tailwind = r("Speed targets are without Tailwind", Tone.INFO)
        return if (gained.isNotEmpty()) {
            plusN to listOf(r("${plusN.displayName} reaches $fast Speed: outspeeds ${gained.take(2).joinToString(" and ") { it.name }} (Sample), which ${neutralN.displayName} can't"), tailwind)
        } else {
            neutralN to listOf(r("Nothing extra to outspeed with ${plusN.displayName}, so take the power"), tailwind)
        }
    }

    /** Spec 5.6 SP: Speed to the fastest reachable threat (0 for Trick Room), 32 in the main attack, the rest to bulk. */
    fun chooseSp(form: Species, nature: Nature, attacks: List<Move>, support: Boolean, trMember: Boolean, needs: TeamNeeds, slow: Boolean = false): Triple<Stats, List<Reason>, SpeedTarget?> {
        val per = data.rules.maxSpPerStat
        val total = data.rules.maxSpTotal
        val b = form.baseStats
        fun speedAt(sp: Int) = statsAt50(b, Stats(0, 0, 0, 0, 0, sp), nature, per).spe
        val reasons = mutableListOf<Reason>()
        var target: SpeedTarget? = null
        var spe = 0
        if (trMember) {
            reasons += Reason("sp:speed", "Trick Room: no Speed SP", 0.0, Tone.GOOD)
        } else if (needs.plan == TeamPlan.BULKY) {
            reasons += Reason("sp:speed", "Bulky plan: SP go to HP and defenses", 0.0, Tone.GOOD)
        } else if (slow) {
            reasons += Reason("sp:speed", "Too slow to race: SP go to bulk", 0.0, Tone.GOOD)
        } else {
            val faster = threats.filter { it.speed > speedAt(0) }.sortedBy { it.speed }
            val reach = faster.filter { it.speed < speedAt(per) }
            val t = reach.maxByOrNull { it.speed }
            if (t != null) {
                spe = (0..per).first { speedAt(it) > t.speed }
                target = SpeedTarget(t.id, t.speed, speedAt(spe), spe)
                reasons += Reason("sp:speed", "Speed $spe SP: ${speedAt(spe)} Speed, outspeeds ${t.name} (${t.speed})", 0.0, Tone.GOOD)
            } else {
                val gain = threats.count { it.speed < speedAt(per) } > threats.count { it.speed < speedAt(0) }
                spe = if (gain) per else 0
                val wall = faster.firstOrNull()
                reasons += Reason("sp:speed", if (wall != null) "Can't outspeed ${wall.name} even at $per SP: SP go to bulk" else "Already outspeeds every sample threat: SP go to bulk", 0.0, Tone.INFO)
            }
        }
        var sp = withSp(Stats.ZERO, Stat.SPE, spe, per, total)
        if (!support) {
            val phys = attacks.count { it.category == "Physical" } * 2
            val main = if (phys > attacks.size || phys == attacks.size && b.atk >= b.spa) Stat.ATK else Stat.SPA
            sp = withSp(sp, main, per, per, total)
        }
        val defStat = if (needs.physicalThreats >= 3 || b.def <= b.spd) Stat.DEF else Stat.SPD
        val other = if (defStat == Stat.DEF) Stat.SPD else Stat.DEF
        for (st in listOf(Stat.HP, defStat, other)) sp = withSp(sp, st, per, per, total)
        val bulk = listOf(Stat.HP, defStat, other).filter { sp[it] > 0 }.joinToString(", ") { "${label(it)} ${sp[it]} SP" }
        if (bulk.isNotEmpty()) {
            val why = if (defStat == Stat.DEF) "takes physical hits better" else "takes special hits better"
            reasons += Reason("sp:bulk", "$bulk: $why", 0.0, Tone.GOOD)
        }
        return Triple(sp, reasons, target)
    }

    /** Context-free utility of [move] on [slot] among the team behind [needs]: ranks which current move to give up. */
    fun valueOnSlot(slot: TeamSlot, move: Move, needs: TeamNeeds): Double {
        val form = battleSpecies(data, slot) ?: return 0.0
        val trTeam = needs.trTeam(form.baseStats.spe)
        val speed32 = statsAt50(form.baseStats, Stats(0, 0, 0, 0, 0, data.rules.maxSpPerStat), Nature.HARDY, data.rules.maxSpPerStat).spe
        val slower = threats.count { it.speed > speed32 } * 2 > threats.size
        return utility(move, emptyList(), form, battleAbility(slot, form), needs, trTeam, slower).value
    }

    /**
     * Where each of [incoming] (move ids not on the slot) goes: a free move slot first, else the current move with the
     * lowest utility that is not being kept. Moves already on the slot are not in the map.
     */
    fun replaceIndices(slot: TeamSlot, incoming: List<String>, keep: Set<String>, needs: TeamNeeds): Map<String, Int> {
        val free = slot.moves.indices.filter { i -> slot.moves[i]?.let(data.movesById::get) == null }.toMutableList()
        val replaceable = slot.moves.indices.filter { i -> slot.moves[i]?.let(data.movesById::get)?.let { it.id !in keep } == true }
            .sortedWith(compareBy({ valueOnSlot(slot, data.movesById.getValue(slot.moves[it]!!), needs) }, { it })).toMutableList()
        val out = LinkedHashMap<String, Int>()
        for (id in incoming) {
            if (slot.moves.contains(id)) continue
            out[id] = free.removeFirstOrNull() ?: replaceable.removeFirstOrNull() ?: break
        }
        return out
    }

    private fun label(s: Stat) = when (s) { Stat.HP -> "HP"; Stat.ATK -> "Attack"; Stat.DEF -> "Defense"; Stat.SPA -> "Sp. Atk"; Stat.SPD -> "Sp. Def"; Stat.SPE -> "Speed" }
}

/** Spec 5.6 build advice for [index]: the proposed build in this team, its changes and the items for it. */
internal fun DefaultTeamBrain.adviseBuild(slots: List<TeamSlot>, index: Int): BuildAdvice {
    val s = slots.getOrNull(index)
    if (s?.speciesId == null || s.speciesId !in data.speciesById) {
        return BuildAdvice(emptyList(), emptyList(), null, emptyList(), Nature.HARDY, emptyList(), Stats.ZERO, emptyList(), null, ItemAdvice(emptyList(), null))
    }
    val others = membersOf(slots.filterIndexed { i, _ -> i != index })
    val needs = builds.needs(others)
    val p = builds.propose(s, others, needs)
    val ids = p.picks.map { it.move.id }
    val where = builds.replaceIndices(s, ids, ids.toSet(), needs)
    val moves = p.picks.map { MoveSuggestion(it.move.id, it.value, it.reasons, where[it.move.id]) }
    val proposedSlots = slots.toMutableList().also { it[index] = p.slot }
    return BuildAdvice(
        moves = moves, changes = moves.filter { it.moveId !in s.moves },
        ability = p.slot.ability, abilityReasons = p.abilityReasons,
        nature = p.slot.nature, natureReasons = p.natureReasons,
        sp = p.slot.sp, spReasons = p.spReasons,
        speedTarget = p.speedTarget, items = itemsFor(proposedSlots, index),
    )
}

/** Total base power of a multi-hit move at its default hit count; Triple Axel climbs 20, 40, 60 (Showdown: 20 * hit). */
private fun defaultHitsPower(move: Move): Int {
    val n = MULTI_HIT[move.id]?.default ?: 1
    return (1..n).sumOf { if (move.id == "tripleaxel") move.power * it else move.power }
}
