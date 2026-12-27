package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.data.TEAM_SIZE
import app.pokihelp.core.data.TeamSlot
import app.pokihelp.core.domain.ALL_TYPES
import app.pokihelp.core.domain.Stat
import app.pokihelp.core.domain.displayName
import app.pokihelp.core.domain.multiplier
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** The parts of a set Fit team can change, in the order the preview lists them. */
enum class FitField { ITEM, ABILITY, MOVE, NATURE, SP }

/**
 * One field Fit team would change (owner 2026-12-26): [label] ("Item", "Move 2", "Nature", "SP"), the [old] and [new] value in words,
 * and [why] it changes, in plain words. [oldId] and [newId] are the item, ability or move ids (null for nature and SP, or an empty place).
 */
data class FieldChange(
    val field: FitField, val label: String, val old: String, val new: String, val why: String? = null,
    val oldId: String? = null, val newId: String? = null,
)

/** One Pokémon whose set would change: its slot, its name and each changed field. */
data class MemberChange(val slot: Int, val name: String, val changes: List<FieldChange>)

/**
 * What Fit team or Fit whole team would do, shown before anything changes: the team as it is ([original]) and as proposed
 * ([proposed]), the members that change, the names of those that don't ([unchanged]), the team score before and after, how many
 * members the team has ([filled]), and up to two lines of what the whole change fixes ([fixes], the diffReasons wording).
 */
data class FitPreview(
    val original: List<TeamSlot>, val proposed: List<TeamSlot>, val members: List<MemberChange>, val unchanged: List<String>,
    val before: Double, val after: Double, val filled: Int, val fixes: List<String>,
) {
    /** The slots whose set would change. */
    val slots: Set<Int> get() = members.mapTo(LinkedHashSet()) { it.slot }

    /** [original] with only the [chosen] slots' new sets. */
    fun team(chosen: Set<Int>): List<TeamSlot> = original.mapIndexed { i, s -> if (i in chosen) proposed[i] else s }
}

/** Empty item or move place, in a preview line. */
const val FIT_NONE = "None"

/** A Stat Points spread in short form: "32 HP / 32 SpA / 2 Spe"; "None" with no points spent. */
fun spShort(sp: Stats): String = Stat.entries.filter { sp[it] > 0 }.joinToString(" / ") { "${sp[it]} ${it.short}" }.ifEmpty { FIT_NONE }

/**
 * The fields that differ between [old] and [new], in [FitField] order, without reasons. Moves are compared as a set: a move that only
 * changed place is no change; each new move is paired with a dropped one (the one in its own place first) and named by its new place.
 */
fun slotChanges(data: GameData, old: TeamSlot, new: TeamSlot): List<FieldChange> {
    val out = ArrayList<FieldChange>()
    fun item(id: String?) = id?.let { data.itemsById[it]?.name ?: it } ?: FIT_NONE
    fun ability(id: String?) = id?.let { data.abilitiesById[it]?.name ?: it } ?: FIT_NONE
    fun move(id: String?) = id?.let { data.movesById[it]?.name ?: it } ?: FIT_NONE
    if (old.item != new.item) out += FieldChange(FitField.ITEM, "Item", item(old.item), item(new.item), oldId = old.item, newId = new.item)
    if (old.ability != new.ability) out += FieldChange(FitField.ABILITY, "Ability", ability(old.ability), ability(new.ability), oldId = old.ability, newId = new.ability)
    val removed = old.moves.withIndex().filter { (_, m) -> m != null && m !in new.moves }.toMutableList()
    val added = new.moves.withIndex().filter { (_, m) -> m != null && m !in old.moves }
    val moves = ArrayList<Pair<Int, FieldChange>>()
    for ((place, id) in added) {
        val gone = removed.firstOrNull { it.index == place } ?: removed.firstOrNull()
        if (gone != null) removed.remove(gone)
        moves += place to FieldChange(FitField.MOVE, "Move ${place + 1}", move(gone?.value), move(id), oldId = gone?.value, newId = id)
    }
    for ((place, id) in removed) moves += place to FieldChange(FitField.MOVE, "Move ${place + 1}", move(id), FIT_NONE, oldId = id)
    out += moves.sortedBy { it.first }.map { it.second }
    if (old.nature != new.nature) out += FieldChange(FitField.NATURE, "Nature", old.nature.displayName, new.nature.displayName)
    if (old.sp != new.sp) out += FieldChange(FitField.SP, "SP", spShort(old.sp), spShort(new.sp))
    return out
}

/** [now] with [change] taken back to how it is on [was]: what the change alone brings is the score with it less the score without. */
internal fun revert(now: TeamSlot, was: TeamSlot, change: FieldChange): TeamSlot = when (change.field) {
    FitField.ITEM -> now.copy(item = was.item)
    FitField.ABILITY -> now.copy(ability = was.ability)
    FitField.NATURE -> now.copy(nature = was.nature)
    FitField.SP -> now.copy(sp = was.sp)
    FitField.MOVE -> {
        val place = change.newId?.let { now.moves.indexOf(it) } ?: -1
        if (place >= 0) now.copy(moves = now.moves.toMutableList().also { it[place] = change.oldId })
        else now.copy(moves = now.moves.toMutableList().also { m -> m.indexOf(null).takeIf { it >= 0 }?.let { m[it] = change.oldId } })
    }
}

/**
 * The preview of going from [original] to [proposed] (owner 2026-12-26: "explain why, don't just suggest things"). Each changed field
 * gets one reason: what the team score loses when only that field goes back ([diffReasons], the reason wording used everywhere),
 * a reason not already given for this Pokémon; else what it does in plain facts ([fieldFact]: "Speed 152 (was 105): outspeeds
 * Garchomp", "Hits Water and Ground super-effectively"); else the score it adds, never a bare change. CPU work: off the main thread.
 */
fun fitPreview(brain: TeamBrain, original: List<TeamSlot>, proposed: List<TeamSlot>, checkCancel: () -> Unit = {}): FitPreview {
    val data = brain.context.data
    val was = pad(original)
    val now = pad(proposed)
    val before = brain.score(was)
    val after = brain.score(now)
    val changed = now.indices.filter { was[it] != now[it] && now[it].speciesId != null && was[it].speciesId == now[it].speciesId }
    val members = changed.mapNotNull { i ->
        checkCancel()
        val fields = slotChanges(data, was[i], now[i]).takeIf { it.isNotEmpty() } ?: return@mapNotNull null
        MemberChange(i, nameOf(data, now[i]), explain(brain, now, i, was[i], fields, after, checkCancel))
    }
    val shown = members.mapTo(HashSet()) { it.slot }
    val unchanged = now.indices.filter { it !in shown && now[it].speciesId != null }.map { nameOf(data, now[it]) }
    val fixes = diffReasons(before, after, REASON_POOL).filter { it.points > 0 }.map { it.text }.distinct().take(2)
    return FitPreview(was, now, members, unchanged, before.total, after.total, now.count { it.speciesId != null }, fixes)
}

private fun pad(slots: List<TeamSlot>) = (slots + List(TEAM_SIZE) { TeamSlot() }).take(TEAM_SIZE)

private fun nameOf(data: GameData, slot: TeamSlot) = slot.speciesId?.let { displayName(data, it) }.orEmpty()

/** Reasons read from one score diff before the positive ones are kept. */
private const val REASON_POOL = 50

private fun explain(brain: TeamBrain, team: List<TeamSlot>, i: Int, was: TeamSlot, fields: List<FieldChange>, now: TeamScore, checkCancel: () -> Unit): List<FieldChange> {
    val b = brain as? DefaultTeamBrain
    val used = HashSet<String>()
    return fields.map { c ->
        checkCancel()
        val back = revert(team[i], was, c)
        val without = brain.score(team.toMutableList().also { it[i] = back })
        // A nature or Stat Points change says the benchmark it crosses first (owner 2026-12-26): "Survives Kingambit's Sucker Punch".
        val bench = if (b != null && (c.field == FitField.SP || c.field == FitField.NATURE))
            benchmarks(b, back, team[i], team.any { "trickroom" in it.moves }).firstOrNull { it !in used } else null
        // A duel it now wins comes before the score's own words (2026-12-26: reasons from real matchups).
        val duel = b?.let { matchupFacts(it, team.toMutableList().also { t -> t[i] = back }, team, i).gainLines.firstOrNull { l -> l !in used } }
        val scored = diffReasons(without, now, REASON_POOL).filter { it.points > 0 }.map(::whyText).firstOrNull { it !in used }
        val why = bench ?: duel ?: scored ?: b?.let { fieldFact(it, team, i, back, c) }?.takeIf { it !in used } ?: scoreFact(b, team[i], c, now.total - without.total)
        used += why
        c.copy(why = why)
    }
}

/** A reason in the preview's words: the diff's own line, except unspent points, whose line names the problem rather than the fix. */
private fun whyText(r: Reason): String = if (r.key.startsWith("power:sp:")) "Spends the Stat Points it had left" else r.text

/** The last word on a field with no reason and no fact: the score it adds, else what players run, else that it goes with the rest. */
private fun scoreFact(b: DefaultTeamBrain?, slot: TeamSlot, c: FieldChange, gain: Double): String {
    if (gain >= 0.05) return "Team score +${String.format(Locale.ROOT, "%.1f", gain)} with this change"
    val u = b?.builds?.usageOf(slot)
    val share = when (c.field) {
        FitField.ITEM -> u?.items?.firstOrNull { it.first.id == c.newId }?.second
        FitField.ABILITY -> u?.abilities?.firstOrNull { it.first.id == c.newId }?.second
        FitField.MOVE -> u?.moves?.firstOrNull { it.first.id == c.newId }?.second
        FitField.NATURE -> u?.natures?.firstOrNull { it.first.displayName == c.new }?.second
        FitField.SP -> null
    }
    if (share != null && share >= 0.05) return "On ${(share * 100).roundToInt()}% of the sets players run"
    return FIT_GOES_WITH
}

/** A change whose effect only shows together with the other changes to the set. */
const val FIT_GOES_WITH = "Goes with the other changes to this set"

/** A field's effect in plain facts, or null: what a move brings, what an item or ability does, what a nature or spread does to Speed. */
internal fun fieldFact(b: DefaultTeamBrain, team: List<TeamSlot>, i: Int, back: TeamSlot, c: FieldChange): String? {
    val data = b.data
    val now = team[i]
    return when (c.field) {
        FitField.MOVE -> c.newId?.let(data.movesById::get)?.let { moveFact(b, now, it, c.oldId?.let(data.movesById::get)) }
        FitField.ITEM -> c.newId?.let { id -> b.itemsFor(team, i, 8).suggested.firstOrNull { it.itemId == id }?.reasons?.firstOrNull()?.text }
            ?: c.newId?.let(data.itemsById::get)?.desc?.let(::firstSentence)
        FitField.ABILITY -> c.newId?.let(data.abilitiesById::get)?.desc?.let(::firstSentence)
        FitField.NATURE, FitField.SP -> statFact(b, team, back, now)
    }
}

/** The first sentence of a description, without its full stop. */
private fun firstSentence(text: String): String? = text.trim().substringBefore(". ").removeSuffix(".").takeIf { it.isNotBlank() }

/** What [move] brings to [slot]: its job, the types only it hits super-effectively, its same-type boost, or more power than [old]. */
private fun moveFact(b: DefaultTeamBrain, slot: TeamSlot, move: Move, old: Move?): String? {
    val kinds = MoveKinds.of(move)
    ROLE_FACTS.firstOrNull { it.first in kinds }?.let { return it.second }
    if (move.category == "Status" || move.power <= 0) return null
    val chart = b.data.typeChart
    val rest = slot.moves.filterNotNull().filter { it != move.id }.mapNotNull(b.data.movesById::get).filter { it.category != "Status" && it.power > 0 }
    val only = ALL_TYPES.filter { t -> multiplier(chart, move.type, listOf(t)) > 1.0 && rest.none { multiplier(chart, it.type, listOf(t)) > 1.0 } }
    if (only.isNotEmpty()) return "Hits ${typeList(only)} super-effectively"
    val form = memberFacts(b.data, slot)?.form
    if (form != null && move.type in form.types) return "Same-type attack: 1.5× damage"
    if (old != null && old.power in 1 until move.power) return "More power: ${move.power} (was ${old.power})"
    return null
}

/** "Water", "Water and Ground", "Water, Ground and Rock", "Water, Ground and 2 more". */
internal fun typeList(types: List<String>): String = when {
    types.size == 1 -> types[0]
    types.size <= 3 -> types.dropLast(1).joinToString(", ") + " and " + types.last()
    else -> types.take(2).joinToString(", ") + " and ${types.size - 2} more"
}

private val ROLE_FACTS = listOf(
    MoveKind.FAKE_OUT to "Adds Fake Out: a foe flinches on turn 1",
    MoveKind.PROTECT to "Adds Protect: blocks attacks for a turn",
    MoveKind.TAILWIND to "Adds Tailwind: doubles your side's Speed",
    MoveKind.TRICK_ROOM to "Adds Trick Room: slower Pokémon move first",
    MoveKind.SPEED_CONTROL to "Adds speed control: lowers foes' Speed",
    MoveKind.REDIRECT to "Draws attacks away from its partner",
    MoveKind.HELPING_HAND to "Powers up its partner's attack",
    MoveKind.RECOVERY to "Heals itself",
    MoveKind.PRIORITY to "Moves first: priority",
    MoveKind.PIVOT to "Hits, then switches out",
    MoveKind.SETUP to "Raises its own stats",
    MoveKind.STAT_DROP to "Lowers foes' stats",
    MoveKind.WEATHER to "Sets the weather",
    MoveKind.TERRAIN to "Sets the terrain",
    MoveKind.STATUS to "Inflicts a status condition",
)

private val STAT_NAMES = mapOf(Stat.HP to "HP", Stat.ATK to "Attack", Stat.DEF to "Defense", Stat.SPA to "Sp. Atk", Stat.SPD to "Sp. Def", Stat.SPE to "Speed")

/**
 * What a nature or spread change does, by the stats in battle: Speed first when it moves ("Speed 152 (was 105): outspeeds Garchomp",
 * "Speed 50 (was 85): moves sooner under Trick Room"), else the stat that rises most ("Sp. Atk 150 (was 130): hits harder").
 */
private fun statFact(b: DefaultTeamBrain, team: List<TeamSlot>, back: TeamSlot, now: TeamSlot): String? {
    val old = memberFacts(b.data, back) ?: return null
    val new = memberFacts(b.data, now) ?: return null
    if (new.speed != old.speed) {
        val head = "Speed ${new.speed} (was ${old.speed})"
        if (new.speed > old.speed) {
            val passed = b.threats.filter { it.speed in old.speed until new.speed }.maxByOrNull { it.speed }
            return passed?.let { "$head: outspeeds ${it.name}" } ?: head
        }
        if (team.any { s -> "trickroom" in s.moves }) return "$head: moves sooner under Trick Room"
    }
    val gain = listOf(Stat.HP, Stat.ATK, Stat.DEF, Stat.SPA, Stat.SPD).maxByOrNull { new.stats[it] - old.stats[it] }
    if (gain == null || new.stats[gain] <= old.stats[gain]) return if (new.speed != old.speed) "Speed ${new.speed} (was ${old.speed})" else null
    val what = when (gain) { Stat.ATK, Stat.SPA -> "hits harder"; else -> "takes hits better" }
    return "${STAT_NAMES.getValue(gain)} ${new.stats[gain]} (was ${old.stats[gain]}): $what"
}

/**
 * The preview's score line: a full team "Grade B · 70 → 76" (both letters when the grade changes: "Grade B → A · 70 → 76"); a team
 * still being built "4/6 so far · 41 → 45". A change too small to show in whole points gets one decimal ("70.2 → 70.6").
 */
fun fitScoreLine(before: Double, after: Double, filled: Int): String {
    val a = before.roundToInt()
    val b = after.roundToInt()
    val numbers = if (a != b || abs(before - after) < 0.05) "$a → $b" else "${String.format(Locale.ROOT, "%.1f", before)} → ${String.format(Locale.ROOT, "%.1f", after)}"
    val was = gradeOf(before, filled)
    val now = gradeOf(after, filled)
    return when {
        was == null || now == null -> "$filled/$TEAM_SIZE so far · $numbers"
        was == now -> "Grade ${was.label} · $numbers"
        else -> "Grade ${was.label} → ${now.label} · $numbers"
    }
}

/** TalkBack's words for one change: "Clawitzer, item: Life Orb to Choice Specs. Answers Garchomp". */
fun changeSpoken(name: String, c: FieldChange): String =
    "$name, ${if (c.field == FitField.SP) "Stat Points" else c.label.lowercase()}: ${c.old} to ${c.new}" + (c.why?.let { ". $it" } ?: "")
