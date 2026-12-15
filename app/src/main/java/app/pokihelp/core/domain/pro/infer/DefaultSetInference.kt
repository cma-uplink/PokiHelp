package app.pokihelp.core.domain.pro.infer

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.meta.UsageFormat
import app.pokihelp.core.data.meta.previewGroup
import app.pokihelp.core.domain.Nature
import app.pokihelp.core.domain.damage.MODELLED_ABILITIES
import app.pokihelp.core.domain.damage.MULTI_HIT
import app.pokihelp.core.domain.damage.RESIST_BERRIES
import app.pokihelp.core.domain.damage.TARGET_ATTACK
import app.pokihelp.core.domain.damage.DEF_AS_ATTACK
import app.pokihelp.core.domain.damage.Field
import app.pokihelp.core.data.Move
import app.pokihelp.core.domain.statsAt50
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.calcSupports
import app.pokihelp.core.domain.pro.Belief
import app.pokihelp.core.domain.pro.CHOICE_ITEMS
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.MoveGuess
import app.pokihelp.core.domain.pro.Observation
import app.pokihelp.core.domain.pro.SetGuess
import app.pokihelp.core.domain.pro.SetInference
import app.pokihelp.core.domain.pro.SpeedRange
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.Weighted
import app.pokihelp.core.domain.pro.abilityAs
import app.pokihelp.core.domain.pro.fieldFor
import app.pokihelp.core.domain.pro.formOf
import app.pokihelp.core.domain.pro.myAbility
import app.pokihelp.core.domain.pro.myForm
import app.pokihelp.core.domain.pro.mySide
import app.pokihelp.core.domain.pro.mySpeed
import app.pokihelp.core.domain.pro.priorityOf
import app.pokihelp.core.domain.pro.theirSide
import app.pokihelp.core.domain.pro.theirSpeed
import app.pokihelp.feature.calc.CalcInputs
import app.pokihelp.feature.calc.Side
import app.pokihelp.feature.calc.damageOf
import app.pokihelp.feature.calc.megaStones
import app.pokihelp.feature.teams.abilityIds
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs
import kotlin.math.min

/** Their HP is read off a bar: a damage roll fits within this many percentage points (spec ruling). */
const val THEIR_HP_SLACK = 5.0
/** Our HP is exact: a roll fits within this many HP. */
const val MY_HP_SLACK = 1
const val DAMAGE_FLOOR = 0.05
const val ORDER_FLOOR = 0.02
/** Defender items that change damage rolls (Knock Off and Poltergeist only care that some item is held). */
private val ROLL_ITEMS: Set<String> = setOf("assaultvest", "airballoon", "ironball", "floatstone", "choicescarf") + RESIST_BERRIES.keys

/** Moves whose power depends on Speed or on moving first or last. */
private val SPEED_POWER = setOf("gyroball", "electroball", "payback", "boltbeak", "fishiousrend")
/** Attacker items that change none of its hits (Fling aside). */
private val ATTACK_NEUTRAL_ITEMS: Set<String> = setOf(
    "assaultvest", "leftovers", "sitrusberry", "focussash", "lumberry", "rockyhelmet", "safetygoggles", "covertcloak", "clearamulet",
    "mentalherb", "whiteherb", "redcard", "ejectbutton", "ejectpack", "lightclay", "choicescarf",
) + RESIST_BERRIES.keys
private const val ROLL_CACHE_MAX = 50_000

/** Below this raw fit, a log fits no usual set (spec 10: "These logs don't fit any usual set"). */
const val MISFIT = 1e-6
/** Speed range: sets at least this likely set its min and max. */
const val SPEED_RANGE_MIN_P = 0.01

/**
 * Spec 6.1: a factorised usage prior (form x item x ability x spread) updated by likelihoods with floors; moves as a separate
 * marginal. Pure and deterministic; safe to share between threads.
 */
class DefaultSetInference(private val data: GameData, private val usage: UsageFormat?) : SetInference {
    private val stones by lazy { megaStones(data) }
    private val groups = ConcurrentHashMap<String, Map<String, FormOptions>>()

    /** The battle forms a team species can be, by form id: its usage entries (base first), or wide options with no usage. */
    fun forms(speciesId: String): Map<String, FormOptions> = groups.getOrPut(speciesId) {
        val group = usage?.let { previewGroup(it, speciesId) }.orEmpty().filter { it.id in data.speciesById }
        val total = group.sumOf { it.usage }
        val forms = group.mapNotNull { m -> formOptions(data, m, if (total > 0) m.usage / total else 1.0 / group.size, stones) }
        val out = if (forms.isNotEmpty()) forms else listOfNotNull(data.speciesById[speciesId]?.let { wideOptions(data, it) })
        out.associateBy { it.formId }
    }

    private fun hasUsage(speciesId: String) = usage?.let { u -> previewGroup(u, speciesId).any { it.id in data.speciesById } } == true

    override fun prior(speciesId: String): Belief {
        val forms = forms(speciesId)
        val sets = priorSets(forms.values.toList()).ifEmpty {
            listOf(Weighted(SetGuess(speciesId, null, "", Nature.HARDY, Stats.ZERO, synthetic = true), 1.0))
        }
        return Belief(speciesId, sets, moveGuesses(speciesId, sets, emptyList()), emptyList(), noUsage = !hasUsage(speciesId))
    }

    override fun update(belief: Belief, obs: Observation): Belief {
        val seen = belief.observations + obs
        val sets = (obs as? Observation.MegaEvolved)?.let { megaShift(belief, it.formId) } ?: belief.sets
        val forms = forms(belief.speciesId)
        val floor = floorOf(obs)
        val mine = Mine(obs)
        val weights = sets.map { it.p * maxOf(floor, likelihood(it.value, obs, forms, mine)) }
        val total = weights.sum()
        // No set fits a hard fact (a wrong tap): keep the sets, so a belief is never emptied.
        val next = if (total <= 0.0 || total.isNaN()) sets else sets.indices.filter { weights[it] > 0.0 }.map { sets[it].copy(p = weights[it] / total) }
        return Belief(belief.speciesId, next, moveGuesses(belief.speciesId, next, seen), seen, belief.noUsage)
    }

    /** The raw fit of [obs] (no floors): below [MISFIT] the logs fit no usual set and the screen says so (spec 10). */
    fun evidence(belief: Belief, obs: Observation): Double {
        val sets = (obs as? Observation.MegaEvolved)?.let { megaShift(belief, it.formId) } ?: belief.sets
        val forms = forms(belief.speciesId)
        val mine = Mine(obs)
        return sets.sumOf { it.p * likelihood(it.value, obs, forms, mine) }
    }

    override fun speed(belief: Belief, state: TheirSpeedState, field: FieldState): SpeedRange {
        val speeds = belief.sets.map { theirSpeed(data, it.value, state, field) to it.p }
        val shown = speeds.filter { it.second >= SPEED_RANGE_MIN_P }.ifEmpty { speeds }
        val byValue = speeds.groupBy({ it.first }, { it.second }).mapValues { it.value.sum() }
        val likely = byValue.entries.maxWith(compareBy<Map.Entry<Int, Double>>({ it.value }, { -it.key }))
        // The likely speed can come from many light sets: the range always holds it.
        return SpeedRange(minOf(likely.key, shown.minOf { it.first }), maxOf(likely.key, shown.maxOf { it.first }), likely.key, likely.value.coerceAtMost(1.0))
    }

    /** A Mega the prior did not hold (no usage entry for it): every set becomes that Mega, holding its stone. */
    private fun megaShift(belief: Belief, formId: String): List<Weighted<SetGuess>>? {
        if (belief.sets.any { it.value.formId == formId }) return null
        val mega = data.speciesById[formId]?.takeIf { it.isMega && it.baseSpecies == belief.speciesId } ?: return null
        val merged = LinkedHashMap<SetGuess, Double>()
        belief.sets.forEach { w ->
            merged.merge(w.value.copy(formId = mega.id, item = mega.megaItem, ability = mega.abilities.slot0, synthetic = true), w.p, Double::plus)
        }
        return merged.map { Weighted(it.key, it.value) }
    }

    private fun floorOf(obs: Observation) = when (obs) {
        is Observation.TookHit, is Observation.DealtHit -> DAMAGE_FLOOR
        is Observation.Order -> ORDER_FLOOR
        else -> 0.0
    }

    /** What a null item stands for: "nothing" read from the file, the "Other item" share, or either (the same set came from both). */
    private enum class Held { REAL, NOTHING, OTHER, EITHER }

    private fun held(s: SetGuess, f: FormOptions?): Held = when {
        s.item != null -> Held.REAL
        !s.synthetic -> Held.NOTHING
        f != null && (s.nature to s.sp) in f.realSpreads -> Held.OTHER
        f != null && null in f.listedItems -> Held.EITHER
        else -> Held.OTHER
    }

    /** The likelihood of [obs] for [s], before floors (spec 6.1 table). */
    private fun likelihood(s: SetGuess, obs: Observation, forms: Map<String, FormOptions>, mine: Mine): Double {
        fun b(x: Boolean) = if (x) 1.0 else 0.0
        return when (obs) {
            is Observation.ItemSeen -> {
                val f = forms[s.formId]
                val unlisted = f == null || obs.itemId !in f.listedItems
                when (held(s, f)) {
                    Held.REAL -> b(s.item == obs.itemId)
                    Held.NOTHING -> b(obs.itemId == null)
                    Held.OTHER -> b(unlisted)
                    Held.EITHER -> b(obs.itemId == null || unlisted)
                }
            }
            // A Mega set shows its team species' ability until it evolves.
            is Observation.AbilitySeen -> b(s.ability == obs.abilityId || data.speciesById[s.formId]?.takeIf { it.isMega }
                ?.let { m -> data.speciesById[m.baseSpecies]?.let { obs.abilityId in abilityIds(it) } } == true)
            is Observation.MegaEvolved -> b(s.formId == obs.formId)
            Observation.MegaElsewhere -> b(data.speciesById[s.formId]?.isMega != true)
            is Observation.ItemTaken -> b(s.item != obs.itemId)
            Observation.NotChoiceLocked -> b(s.item !in CHOICE_ITEMS)
            is Observation.MoveSeen -> b(!(s.item == "assaultvest" && data.movesById[obs.moveId]?.category == "Status"))
            is Observation.TookHit -> tookHit(s, obs, mine)
            is Observation.DealtHit -> dealtHit(s, obs, mine)
            is Observation.Order -> order(s, obs, mine)
        }
    }

    private fun tookHit(s: SetGuess, o: Observation.TookHit, mine: Mine): Double {
        val move = mine.move ?: return 1.0
        val form = formOf(data, s, o.state.mega) ?: return 1.0
        val atk = mine.side ?: return 1.0
        val def = theirSide(data, s, form, o.before)
        val field = mine.field!!
        val r = rolls(atk, atk, move, def, defenceKey(def, form, move.id, speedMatters = move.id in SPEED_POWER || atk.ability == "analytic"), field) ?: return 1.0
        val lost = o.before - o.after
        return r.rolls.count { roll ->
            val pct = min(roll * 100.0 / r.maxHp, o.before)
            if (o.after <= 0.0) pct >= o.before - THEIR_HP_SLACK else abs(pct - lost) <= THEIR_HP_SLACK
        } / 16.0
    }

    private fun dealtHit(s: SetGuess, o: Observation.DealtHit, mine: Mine): Double {
        val move = mine.move ?: return 1.0
        val form = formOf(data, s, o.state.mega) ?: return 1.0
        val def = mine.side ?: return 1.0
        val atk = theirSide(data, s, form, o.state.hpPercent)
        val field = mine.field!!
        val r = rolls(atk, attackKey(atk, form, move.id), move, def, def, field) ?: return 1.0
        return r.rolls.count { roll -> abs(min(roll, o.defender.hp) - o.hpLost) <= MY_HP_SLACK } / 16.0
    }

    /** What an observation says about my side, worked out once per update rather than once per set. */
    private inner class Mine(o: Observation) {
        /** The move the likelihood is about: mine for TookHit, theirs for DealtHit and Order. */
        val move: Move? = when (o) {
            is Observation.TookHit -> data.movesById[o.moveId]?.takeIf { calcSupports(it) && it.id !in MULTI_HIT }
            is Observation.DealtHit -> data.movesById[o.moveId]?.takeIf { calcSupports(it) && it.id !in MULTI_HIT }
            is Observation.Order -> data.movesById[o.theirMoveId]
            else -> null
        }
        val side: Side? = when (o) {
            is Observation.TookHit -> mySide(data, o.attacker)
            is Observation.DealtHit -> mySide(data, o.defender)
            else -> null
        }
        val field: Field? = when (o) {
            is Observation.TookHit -> fieldFor(o.field, mineDefends = false, crit = o.crit, spreadMultiple = o.spread)
            is Observation.DealtHit -> fieldFor(o.field, mineDefends = true, crit = o.crit, spreadMultiple = o.spread)
            else -> null
        }
        /** Order: my move's priority (null when my move or Pokémon is unknown) and my Speed. */
        val priority: Int? = (o as? Observation.Order)?.let { ord ->
            val myMove = data.movesById[ord.myMoveId] ?: return@let null
            val me = myForm(data, ord.mine) ?: return@let null
            val myHp = if (ord.mine.maxHp > 0) ord.mine.hp * 100.0 / ord.mine.maxHp else 100.0
            priorityOf(myMove, myAbility(ord.mine, me), myHp, ord.field.terrain)
        }
        val speed: Int = (o as? Observation.Order)?.let { mySpeed(data, it.mine, it.field) } ?: 0
    }

    private class Rolls(val rolls: List<Int>, val maxHp: Int)
    private val multiHit = Rolls(emptyList(), 0)
    /** First-hit rolls by (attacker, move, defender, field) keys, kept across calls: an undo replays the same logs. */
    private val rollCache = ConcurrentHashMap<List<Any?>, Rolls>()

    /** The 16 rolls of one hit; null for a move whose hit count is unknown. Sides with equal keys give equal rolls. */
    private fun rolls(atk: Side, atkKey: Any, move: Move, def: Side, defKey: Any, field: Field): Rolls? {
        if (rollCache.size > ROLL_CACHE_MAX) rollCache.clear() // shortcut: drop everything when full; an LRU only if replays grow past it
        val key = listOf(atkKey, move.id, defKey, field)
        return rollCache.getOrPut(key) {
            val d = damageOf(data, CalcInputs(atk.copy(moveId = move.id), def, field))
            if (d.hits.size > 1) multiHit else Rolls(d.rolls, d.defenderHp)
        }.takeIf { it !== multiHit }
    }

    /**
     * Their side as far as incoming rolls go: final HP and defences instead of nature and SP (spreads often share them; Attack
     * counts for Foul Play, Speed for Gyro and Electro Ball), any item that changes no roll as one, any ability the calc
     * does not model as one.
     */
    private fun defenceKey(s: Side, form: Species, moveId: String, speedMatters: Boolean): Any {
        val st = statsAt50(form.baseStats, s.sp, s.nature, data.rules.maxSpPerStat)
        return listOf(
            s.copy(nature = Nature.HARDY, sp = Stats.ZERO, item = s.item?.let { if (it in ROLL_ITEMS || it in stones) it else "*" }, ability = abilityKey(s.ability)),
            st.hp, st.def, st.spd, if (moveId in TARGET_ATTACK) st.atk else 0, if (speedMatters) st.spe else 0,
        )
    }

    /** Their side as far as outgoing rolls go: final attacking stats, items that change no hit of theirs as one. */
    private fun attackKey(s: Side, form: Species, moveId: String): Any {
        val st = statsAt50(form.baseStats, s.sp, s.nature, data.rules.maxSpPerStat)
        val speedMatters = moveId in SPEED_POWER || s.ability == "analytic"
        val item = s.item?.let { if (it in ATTACK_NEUTRAL_ITEMS && moveId != "fling" && !(it == "choicescarf" && speedMatters)) "*" else it }
        return listOf(
            s.copy(nature = Nature.HARDY, sp = Stats.ZERO, item = item, ability = abilityKey(s.ability)),
            st.atk, st.spa, if (moveId in DEF_AS_ATTACK) st.def else 0, if (speedMatters) st.spe else 0,
        )
    }

    private fun abilityKey(a: String?) = a?.let { if (it in MODELLED_ABILITIES) it else "*" }

    /** 1 when the set's priority and Speed agree with who moved first, 0.5 on an exact Speed tie (Trick Room reverses Speed). */
    private fun order(s: SetGuess, o: Observation.Order, mine: Mine): Double {
        val theirs = mine.move ?: return 1.0
        val pm = mine.priority ?: return 1.0
        val form = formOf(data, s, o.state.mega) ?: return 1.0
        val pt = priorityOf(theirs, abilityAs(s, form), o.state.hpPercent, o.field.terrain)
        val theyFirst: Boolean = if (pt != pm) pt > pm else {
            val them = theirSpeed(data, s, o.state, o.field)
            val us = mine.speed
            if (them == us) return 0.5
            (them > us) != o.field.trickRoom
        }
        return if (theyFirst == o.theyFirst) 1.0 else 0.0
    }

    /**
     * Spec 6.1 moves: usage shares mixed by the posterior form weights. With k revealed, an unrevealed listed move gets
     * min(0.99, p (4 - k) / sum of unrevealed listed p); k = 4 sets the rest to 0. Revealed moves (seen, or used on me or in an
     * order log) are 1. Biggest first, ties by id.
     */
    fun moveGuesses(speciesId: String, sets: List<Weighted<SetGuess>>, observations: List<Observation>): List<MoveGuess> {
        val revealed = LinkedHashSet<String>()
        observations.forEach {
            when (it) {
                is Observation.MoveSeen -> revealed += it.moveId
                is Observation.DealtHit -> revealed += it.moveId
                is Observation.Order -> revealed += it.theirMoveId
                else -> Unit
            }
        }
        val weightOf = HashMap<String, Double>()
        sets.forEach { weightOf.merge(it.value.formId, it.p, Double::plus) }
        val base = LinkedHashMap<String, Double>()
        forms(speciesId).values.forEach { f -> f.moves.forEach { m -> base.merge(m.id, (weightOf[f.formId] ?: 0.0) * m.p, Double::plus) } }
        val k = minOf(revealed.size, 4)
        val unrevealed = base.filterKeys { it !in revealed }
        val sum = unrevealed.values.sum()
        val listed = unrevealed.map { (id, p) -> MoveGuess(id, if (k >= 4 || sum <= 0.0) 0.0 else min(0.99, p * (4 - k) / sum), false) }
        return (revealed.map { MoveGuess(it, 1.0, true) } + listed).sortedWith(compareBy({ -it.p }, { it.moveId }))
    }
}

/** [DefaultSetInference.evidence] through the interface; other engines (the stub) always fit (1.0). */
fun SetInference.evidence(belief: Belief, obs: Observation): Double = (this as? DefaultSetInference)?.evidence(belief, obs) ?: 1.0
