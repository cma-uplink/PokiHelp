package app.pokihelp.core.domain.replay

import app.pokihelp.core.domain.displayName
import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.brain.Tone
import app.pokihelp.core.domain.damage.Terrain
import app.pokihelp.core.domain.damage.Weather
import app.pokihelp.core.domain.pro.FieldState
import app.pokihelp.core.domain.pro.TheirSpeedState
import app.pokihelp.core.domain.pro.priorityOf
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlin.math.roundToInt

/**
 * One Pokémon of a replay. [speciesId]: the team species (preview form) when the game data knows it. [nickname] is the player's
 * text: kept for matching only, never shown. [moves], [item], [ability] and [megaForm] hold only ids found in the game data;
 * [ability] is the team species' own (a Mega's fixed ability is not stored). [hpEnd]: last seen HP percent.
 */
data class ReplayMon(val side: Int, val speciesId: String?, val nickname: String, val brought: Boolean, val led: Boolean,
                     val moves: List<String>, val item: String?, val itemGone: Boolean, val ability: String?, val megaForm: String?,
                     val fainted: Boolean, val hpEnd: Double, val fromSheet: Boolean, val name: String = speciesId ?: "")
data class ReplayEvent(val turn: Int, val text: String, val kind: EventKind)
enum class EventKind { MOVE, DAMAGE, KO, CRIT, MISS, MEGA, FIELD, SWITCH, OTHER }
data class KeyMoment(val turn: Int, val text: String, val tone: Tone)
data class SpeedFact(val turn: Int, val faster: String, val slower: String, val conditions: String)

/** Speed conditions on my Pokémon at the time of an [OrderFact]. */
data class MyOrderState(val stage: Int, val paralyzed: Boolean, val itemGone: Boolean, val mega: Boolean, val hpPercent: Double)
/** A speed fact between my Pokémon [mine] and theirs [theirs] (indexes into [ReplayReview.mons]), for set inference. */
data class OrderFact(val turn: Int, val mine: Int, val theirs: Int, val myMoveId: String, val theirMoveId: String, val theyFirst: Boolean,
                     val field: FieldState, val state: TheirSpeedState, val my: MyOrderState)

/**
 * A parsed replay (spec 6.9). [players]: cleaned names, index 0 = Side 1; they stay on the phone. [mySide]: the side the user
 * picked (texts say "you" / "they" and tones follow it); null = not picked. [turns][0] is "Start". [startedAt]: the battle's
 * first `|t:|` time (epoch seconds), 0 when the log has none. [ratingsAfter]: each
 * side's ladder rating after the battle, when the log says. [orders] are filled only when [mySide] is known.
 */
data class ReplayReview(
    val id: String, val formatId: String, val doubles: Boolean, val players: List<String>, val rating: Int?,
    val uploadedAt: Long, val winner: Int?, val mons: List<ReplayMon>, val turns: List<List<ReplayEvent>>,
    val moments: List<KeyMoment>, val speedFacts: List<SpeedFact>, val openSheets: Boolean, val notChampions: Boolean,
    val format: String = formatId, val mySide: Int? = null, val ratingsAfter: List<Int?> = listOf(null, null),
    val orders: List<OrderFact> = emptyList(), val tie: Boolean = false, val forfeit: Boolean = false,
    val startedAt: Long = 0,
)

/** What the replay JSON says around the log. [uploadedAt]: epoch seconds. */
data class ReplayMeta(val id: String, val formatId: String, val format: String, val players: List<String>, val rating: Int?,
                      val uploadedAt: Long, val mySide: Int? = null)

/** Replays fetched are capped at 2 MB; these caps bound the work on anything that gets past it. */
const val REPLAY_MAX_BYTES = 2_000_000L
private const val MAX_LINES = 60_000
private const val MAX_LINE = 4_000
private const val MAX_TURNS = 1_000
private const val MAX_MONS = 12 // 6 a side; a log that claims more is ignored past this
private const val MAX_ACTIONS = 12 // moves per turn used for speed facts
private const val MAX_EVENTS = 2_000
private const val MAX_MOMENTS = 300
private const val MAX_FACTS = 200
private const val NAME_MAX = 18 // Showdown's own limit on user names
private val FORMAT_ID = Regex("[a-z0-9]{1,80}")
private val BIDI_AND_CONTROL = Regex("[\\p{Cc}\\p{Cf}]")
private val RATING_LINE = Regex("^(.{1,18})'s rating: (\\d{1,5}) &rarr; <strong>(\\d{1,5})</strong>")
private val PROTECTS = setOf("protect", "detect", "spikyshield", "kingsshield", "banefulbunker", "obstruct", "silktrap", "burningbulwark", "maxguard")
/** Moves that change who moves next: pairs after them in a turn say nothing about Speed. */
private val ORDER_MOVES = setOf("afteryou", "quash", "instruct")

/** Showdown's toID: lowercase letters and digits only. */
internal fun toId(s: String): String = s.lowercase().filter { it in 'a'..'z' || it in '0'..'9' }

/** Player text made safe to show: no control or direction characters, trimmed, capped. */
internal fun cleanText(s: String, max: Int): String = s.replace(BIDI_AND_CONTROL, "").trim().take(max)

private val lenient = Json { ignoreUnknownKeys = true }

/**
 * Null when [json] isn't a Showdown replay JSON (no valid id, no log). Everything in it is untrusted: the id must pass
 * [replayIdOf], names are cleaned and capped, numbers are range-checked and the log is read with caps.
 */
fun parseReplay(json: String, data: GameData, mySide: Int? = null): ReplayReview? = runCatching {
    if (json.length > REPLAY_MAX_BYTES) return null
    val o = lenient.parseToJsonElement(json) as? JsonObject ?: return null
    fun str(key: String) = (o[key] as? JsonPrimitive)?.takeIf { it.isString }?.content
    fun num(key: String) = (o[key] as? JsonPrimitive)?.content?.toLongOrNull()
    val id = str("id")?.takeIf { replayIdOf("replay.pokemonshowdown.com/$it") == it } ?: return null
    val log = str("log") ?: return null
    val players = (o["players"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.takeIf { p -> p.isString }?.content }
        ?.take(2)?.map { cleanText(it, NAME_MAX) }.orEmpty()
    val formatId = str("formatid")?.takeIf { FORMAT_ID.matches(it) } ?: id.substringBefore('-')
    val meta = ReplayMeta(
        id, formatId, cleanText(str("format") ?: formatId, 80), players,
        num("rating")?.takeIf { it in 1..9_999 }?.toInt(), num("uploadtime")?.takeIf { it in 0..4_102_444_800 } ?: 0L, mySide,
    )
    parseReplayLog(log, meta, data)
}.getOrNull()

/** The review of a protocol [log]. Never throws on odd lines: unknown or malformed lines are skipped. */
fun parseReplayLog(log: String, meta: ReplayMeta, data: GameData): ReplayReview = LogReader(meta, data).read(log)

/** One `|showteam|` entry: nickname, species, item, ability, moves (ids, unchecked). */
data class PackedSet(val nickname: String, val species: String, val item: String, val ability: String, val moves: List<String>)

/** Showdown's packed team (`]`-separated sets of `|` fields); at most 6 sets, 4 moves each. */
fun parsePackedTeam(packed: String): List<PackedSet> = packed.split(']').take(6).mapNotNull { entry ->
    val f = entry.split('|')
    if (f.size < 5) return@mapNotNull null
    val nick = f[0]
    PackedSet(nick, toId(f[1].ifEmpty { nick }), toId(f[2]), toId(f[3]), f[4].split(',').map(::toId).filter { it.isNotEmpty() }.take(4))
}.filter { it.species.isNotEmpty() }

private class Mon(val side: Int, var nick: String, val species: Species?, val rawName: String) {
    var brought = false; var led = false; val moves = LinkedHashSet<String>(); var item: String? = null; var itemGone = false
    var ability: String? = null; var mega: Species? = null; var fainted = false; var hp = 100.0; var fromSheet = false
    var stage = 0; var paralyzed = false; var assigned = false
    var swapped = false // got an item by Trick and the like: later item lines aren't about its own set
    val form: Species? get() = mega ?: species
}

private class Hit(val target: Mon) { var drop = 0.0; var fainted = false; var crit = false; var missed = false; var immune = false; var blocked = false }

private class Pending(val user: Mon, val moveId: String, val moveName: String, val target: Mon?, val spread: Boolean, val index: Int) {
    val hits = ArrayList<Hit>()
    fun hit(m: Mon) = hits.firstOrNull { it.target === m } ?: Hit(m).also { hits += it }
}

/** The field as it was when a move was used: speed facts must not read it at the end of the turn, after upkeep. */
private class FieldSnap(val weather: Weather, val terrain: Terrain, val tailwind: List<Boolean>)

private class Action(val mon: Mon, val moveId: String, val priority: Int?, val clean: Boolean, val tags: String, val my: MyOrderState,
                     val their: TheirSpeedState, val field: FieldSnap)

private class LogReader(val meta: ReplayMeta, val data: GameData) {
    val mySide = meta.mySide?.takeIf { it == 0 || it == 1 }
    val players = List(2) { meta.players.getOrNull(it)?.takeIf { n -> n.isNotEmpty() } }
    val mons = ArrayList<Mon>()
    val active = HashMap<String, Mon>()
    val turns = arrayListOf(ArrayList<ReplayEvent>())
    val moments = ArrayList<KeyMoment>()
    val speedFacts = ArrayList<SpeedFact>()
    val orders = ArrayList<OrderFact>()
    val teamSize = arrayOfNulls<Int>(2)
    var bring: Int? = null // |teampreview|N: how many each side brings
    var startedAt = 0L
    var events = 0
    val ratingsAfter = arrayOfNulls<Int>(2)
    val leaders = ArrayList<Int?>() // after each turn: the side with more Pokémon left, or null
    var doubles = false; var started = false; var winner: Int? = null; var tie = false; var forfeit: String? = null; var sheets = false
    var weather = Weather.NONE; var terrain = Terrain.NONE; var trickRoom = false; val tailwind = BooleanArray(2)
    var pending: Pending? = null
    val actions = ArrayList<Action>()
    var speedChanged = false // in this turn
    val orderAffected = HashSet<Mon>() // Quick Claw and the like, this turn
    var lastHit = HashMap<Mon, Pair<Mon, String>>() // who last hit each Pokémon with which move, this turn
    var lastResidual = HashMap<Mon, String>()

    val turn get() = turns.size - 1
    private var ambiguousCache: Set<String>? = null // recomputed only when a Pokémon is added
    val ambiguous: Set<String> get() = ambiguousCache
        ?: mons.groupBy { it.species?.id ?: it.rawName }.filterValues { ms -> ms.map { it.side }.toSet().size > 1 }.keys.also { ambiguousCache = it }
    fun addMon(m: Mon): Mon? = if (mons.size >= MAX_MONS) null else m.also { mons += it; ambiguousCache = null }

    fun read(log: String): ReplayReview {
        for (raw in log.lineSequence().take(MAX_LINES)) {
            if (raw.length > MAX_LINE || !raw.startsWith('|')) continue
            if (turns.size > MAX_TURNS + 1) break
            line(raw.split('|').drop(1))
        }
        endTurn()
        return build()
    }

    // ---- names -------------------------------------------------------------------------------------------------------
    fun speciesName(m: Mon) = m.form?.let(::displayName) ?: m.rawName
    /** [n] with "your" / "their" (or the side) when both sides have this species. */
    fun name(m: Mon, n: String = speciesName(m)): String {
        if ((m.species?.id ?: m.rawName) !in ambiguous) return n
        return when (mySide) { null -> "$n (Side ${m.side + 1})"; m.side -> "your $n"; else -> "their $n" }
    }
    fun title(m: Mon, n: String = speciesName(m)) = name(m, n).replaceFirstChar { it.uppercase() }
    fun who(side: Int) = when (mySide) { null -> players[side] ?: "Side ${side + 1}"; side -> "You"; else -> "They" }
    fun sideOf(side: Int) = when (mySide) { null -> "${players[side] ?: "Side ${side + 1}"}'s side"; side -> "your side"; else -> "their side" }
    fun good(side: Int?) = when { mySide == null || side == null -> Tone.INFO; side == mySide -> Tone.GOOD; else -> Tone.BAD }
    fun pct(d: Double) = d.roundToInt().coerceIn(0, 100)

    fun event(text: String, kind: EventKind) { if (events++ < MAX_EVENTS) turns.last() += ReplayEvent(turn, text, kind) }
    fun moment(text: String, tone: Tone) { if (moments.size < MAX_MOMENTS) moments += KeyMoment(turn, "${turnLabel(turn)}: $text", tone) }

    // ---- idents --------------------------------------------------------------------------------------------------------
    /** "p1a: Name" -> side 0, position "p1a", nickname. */
    fun ident(s: String?): Triple<Int, String?, String>? {
        if (s == null || s.length < 3 || s[0] != 'p') return null
        val side = when (s[1]) { '1' -> 0; '2' -> 1; else -> return null }
        val colon = s.indexOf(": ")
        if (colon < 0) return null
        val pos = s.substring(0, colon).takeIf { it.length == 3 && it[2] in 'a'..'c' }
        return Triple(side, pos, s.substring(colon + 2).take(40))
    }
    fun monOf(s: String?): Mon? {
        val (side, pos, nick) = ident(s) ?: return null
        pos?.let { p -> active[p]?.takeIf { it.nick == nick }?.let { return it } }
        return mons.firstOrNull { it.side == side && it.assigned && it.nick == nick }
    }
    fun speciesOf(details: String): Pair<Species?, String> {
        val raw = details.substringBefore(',').trim().removeSuffix("-*").take(40)
        return data.speciesById[toId(raw)] to cleanText(raw, 40)
    }
    fun sameLine(a: Species, b: Species) = a.id == b.id || a.baseSpecies == b.baseSpecies
    /** The preview Pokémon a first switch-in is (by species, then by species line), or a new one. */
    fun claim(side: Int, nick: String, details: String): Mon? {
        val (sp, raw) = speciesOf(details)
        val free = mons.filter { it.side == side && !it.assigned }
        val m = sp?.let { s -> free.firstOrNull { it.species?.id == s.id } ?: free.firstOrNull { it.species != null && sameLine(it.species, s) } }
            ?: free.firstOrNull { sp == null && it.rawName == raw }
            ?: addMon(Mon(side, nick, sp, raw)) ?: return null
        m.assigned = true; m.nick = nick
        if (sp != null && sp.isMega && m.species?.id != sp.id) m.mega = sp
        return m
    }
    fun tag(args: List<String>, key: String) = args.firstOrNull { it.startsWith("[$key]") }?.removePrefix("[$key]")?.trim()

    // ---- lines ---------------------------------------------------------------------------------------------------------
    fun line(p: List<String>) {
        val cmd = p.getOrNull(0) ?: return
        val a = p.drop(1)
        when (cmd) {
            "" -> flush()
            "gametype" -> doubles = a.getOrNull(0) == "doubles"
            "poke" -> ident("${a.getOrNull(0)}a: x")?.let { (side, _, _) ->
                if (mons.count { it.side == side } < 6) a.getOrNull(1)?.let { d -> speciesOf(d).let { (sp, raw) -> addMon(Mon(side, "", sp, raw)) } }
            }
            "teamsize" -> ident("${a.getOrNull(0)}a: x")?.let { (side, _, _) -> teamSize[side] = a.getOrNull(1)?.toIntOrNull()?.takeIf { it in 1..6 } }
            "showteam" -> ident("${a.getOrNull(0)}a: x")?.let { (side, _, _) -> showTeam(side, a.drop(1).joinToString("|")) } // the packed team holds "|" itself
            "start" -> started = true
            "teampreview" -> bring = a.getOrNull(0)?.toIntOrNull()?.takeIf { it in 1..6 }
            "t:" -> if (startedAt == 0L) startedAt = a.getOrNull(0)?.toLongOrNull()?.takeIf { it in 1..4_102_444_800 } ?: 0L
            "switch", "drag", "replace" -> switchIn(a)
            "turn" -> { endTurn(); turns.add(ArrayList()) }
            "upkeep" -> flush()
            "move" -> move(a)
            "-damage" -> damage(a)
            "-heal" -> heal(a)
            "faint" -> faint(a)
            "-crit" -> monOf(a.getOrNull(0))?.let { t -> pending?.let { pm -> pm.hit(t).crit = true } }
            "-miss" -> monOf(a.getOrNull(1))?.let { t -> pending?.let { pm -> pm.hit(t).missed = true } }
            "-immune" -> { monOf(a.getOrNull(0))?.let { t -> pending?.let { pm -> pm.hit(t).immune = true } }; fromTags(a) }
            "-activate" -> activate(a)
            "detailschange" -> monOf(a.getOrNull(0))?.let { m -> speciesOf(a.getOrNull(1).orEmpty()).first?.takeIf { it.isMega }?.let { m.mega = it } }
            "-mega" -> monOf(a.getOrNull(0))?.let { m -> mega(m, toId(a.getOrNull(2).orEmpty())) }
            "-ability" -> ability(a)
            "-item" -> monOf(a.getOrNull(0))?.let { m ->
                val by = tag(a, "from")?.takeIf { it.startsWith("move:") }
                if (by == null) setItem(m, a.getOrNull(1)) else m.swapped = true // an item got by Trick isn't the set's own
                event(if (by != null) "${title(m)} got ${itemName(a.getOrNull(1))} from ${fromText(by)}" else "${title(m)}'s ${itemName(a.getOrNull(1))} was revealed", EventKind.OTHER)
            }
            "-enditem" -> monOf(a.getOrNull(0))?.let { m ->
                val id = toId(a.getOrNull(1).orEmpty())
                setItem(m, a.getOrNull(1)); if (!m.swapped) m.itemGone = true
                if (id == "custapberry") orderAffected += m
                if (id == "choicescarf" || m.ability == "unburden") changeSpeed()
                val how = when (toId(tag(a, "from")?.removePrefix("move:").orEmpty())) {
                    "knockoff" -> "was knocked off"
                    "thief", "covet" -> "was stolen"
                    "" -> if (id == "airballoon") "popped" else "was used up"
                    else -> "was lost"
                }
                event("${title(m)}'s ${itemName(a.getOrNull(1))} $how", EventKind.OTHER)
            }
            "cant" -> monOf(a.getOrNull(0))?.let { m -> flush(); event("${title(m)} ${cantText(a.getOrNull(1).orEmpty())}", EventKind.OTHER) }
            "-sidestart", "-sideend" -> sideCondition(a, cmd == "-sidestart")
            "-fieldstart", "-fieldend" -> fieldCondition(a, cmd == "-fieldstart")
            "-weather" -> weather(a)
            "-status" -> monOf(a.getOrNull(0))?.let { m -> if (a.getOrNull(1) == "par") { m.paralyzed = true; changeSpeed() } }
            "-curestatus" -> monOf(a.getOrNull(0))?.let { m -> if (a.getOrNull(1) == "par") { m.paralyzed = false; changeSpeed() } }
            "-boost", "-unboost" -> boost(a, if (cmd == "-boost") 1 else -1)
            "-clearboost", "-clearallboost", "-clearnegativeboost" -> {
                (if (cmd == "-clearallboost") active.values.toList() else listOfNotNull(monOf(a.getOrNull(0)))).forEach { it.stage = if (cmd == "-clearnegativeboost") maxOf(0, it.stage) else 0 }
                changeSpeed()
            }
            "win" -> { flush(); winner = playerIndex(a.getOrNull(0).orEmpty()) }
            "tie" -> { flush(); tie = true }
            "-message" -> a.getOrNull(0)?.takeIf { it.endsWith(" forfeited.") }?.let { t ->
                val side = playerIndex(t.removeSuffix(" forfeited."))
                forfeit = (side?.let { who(it) } ?: "A player") + " forfeited"
                event("$forfeit.", EventKind.OTHER)
            }
            "raw" -> RATING_LINE.find(a.joinToString("|"))?.let { r ->
                playerIndex(r.groupValues[1])?.let { side -> ratingsAfter[side] = r.groupValues[3].toInt().takeIf { it in 1..9_999 } }
            }
        }
        if (cmd != "-ability" && cmd != "-immune") fromTags(a)
    }

    /** The exact cleaned name first, then by toID (names of only symbols have an empty toID and match exactly only). */
    fun playerIndex(name: String): Int? {
        val clean = cleanText(name, NAME_MAX)
        players.indexOfFirst { it != null && it == clean }.takeIf { it >= 0 }?.let { return it }
        val n = toId(clean).takeIf { it.isNotEmpty() } ?: return null
        return players.indexOfFirst { it != null && toId(it) == n }.takeIf { it >= 0 }
    }

    fun switchIn(a: List<String>) {
        flush()
        val (side, pos, nick) = ident(a.getOrNull(0)) ?: return
        if (pos == null) return
        val old = active[pos]
        old?.let { it.stage = 0 }
        val m = mons.firstOrNull { it.side == side && it.assigned && it.nick == nick } ?: claim(side, nick, a.getOrNull(1).orEmpty()) ?: return
        speciesOf(a.getOrNull(1).orEmpty()).first?.takeIf { it.isMega }?.let { m.mega = it }
        m.stage = 0; m.brought = true
        if (!started || turn == 0) m.led = true
        hpOf(a.getOrNull(2))?.let { m.hp = it }
        m.paralyzed = a.getOrNull(2)?.endsWith(" par") == true
        active[pos] = m
        event("${who(side)} sent in ${speciesName(m)}", EventKind.SWITCH)
    }

    fun hpOf(s: String?): Double? {
        val hp = s?.substringBefore(' ') ?: return null
        if (s.contains("fnt") || hp == "0") return 0.0
        val cur = hp.substringBefore('/').toDoubleOrNull()?.takeIf { it.isFinite() } ?: return null
        val max = hp.substringAfter('/', "100").toDoubleOrNull()?.takeIf { it > 0 } ?: return null
        return (cur / max * 100).coerceIn(0.0, 100.0)
    }

    fun move(a: List<String>) {
        flush()
        val user = monOf(a.getOrNull(0)) ?: return
        val id = toId(a.getOrNull(1).orEmpty())
        val move = data.movesById[id]
        val from = tag(a, "from")
        if (move != null && (from == null || from == "lockedmove") && id != "struggle") user.moves += id
        val target = monOf(a.getOrNull(2))?.takeIf { it !== user }
        val spread = a.any { it.startsWith("[spread]") }
        val index = turns.last().size
        event("", EventKind.MOVE) // placeholder: the text is written when the move's lines end ([flush])
        pending = Pending(user, id, move?.name ?: cleanText(a.getOrNull(1).orEmpty(), 30), target, spread, index)
        if (move != null && from == null && turn > 0 && actions.size < MAX_ACTIONS) {
            actions += Action(user, id, priorityFor(user, id), !speedChanged && !trickRoom && user !in orderAffected, tags(user), myState(user), theirState(user),
                FieldSnap(weather, terrain, tailwind.toList()))
        }
        if (id in ORDER_MOVES) changeSpeed()
    }

    /** The move's priority if every ability the Pokémon could have gives the same; null when it depends on an unknown ability. */
    fun priorityFor(m: Mon, moveId: String): Int? {
        val move = data.movesById[moveId] ?: return null
        val form = m.form ?: return null
        val abilities = m.ability?.takeIf { m.mega == null }?.let { setOf(it) }
            ?: listOfNotNull(form.abilities.slot0, form.abilities.slot1, form.abilities.hidden).map(::toId).toSet()
        return abilities.map { priorityOf(move, it, m.hp, terrain) }.toSet().singleOrNull()
    }

    fun tags(m: Mon): String = buildList {
        if (tailwind[m.side]) add(when (mySide) { null -> "Side ${m.side + 1} Tailwind"; m.side -> "my Tailwind"; else -> "their Tailwind" })
        if (m.stage != 0) add((if (m.stage > 0) "+" else "") + "${m.stage} Speed")
        if (m.paralyzed) add("paralysed")
    }.joinToString(", ")

    fun myState(m: Mon) = MyOrderState(m.stage, m.paralyzed, m.itemGone, m.mega != null, m.hp)
    fun theirState(m: Mon) = TheirSpeedState(m.stage, tailwind[m.side], m.paralyzed, m.itemGone, m.hp, m.mega != null)

    fun damage(a: List<String>) {
        val t = monOf(a.getOrNull(0)) ?: return
        val after = hpOf(a.getOrNull(1)) ?: return
        val drop = (t.hp - after).coerceAtLeast(0.0)
        t.hp = after
        val from = tag(a, "from")
        val pm = pending
        if (from == null && pm != null) {
            val h = pm.hit(t); h.drop += drop; if (after <= 0.0) h.fainted = true
            lastHit[t] = pm.user to pm.moveId; lastResidual.remove(t)
        } else {
            val why = fromText(from)
            lastResidual[t] = why; lastHit.remove(t)
            if (after > 0.0) event("${title(t)} lost ${pct(drop)}%" + (if (why.isNotEmpty()) " ($why)" else ""), EventKind.DAMAGE)
        }
    }

    fun heal(a: List<String>) {
        val t = monOf(a.getOrNull(0)) ?: return
        val after = hpOf(a.getOrNull(1)) ?: return
        val gain = (after - t.hp).coerceAtLeast(0.0)
        t.hp = after
        val why = fromText(tag(a, "from"))
        event("${title(t)} healed ${pct(gain)}%" + (if (why.isNotEmpty()) " ($why)" else ""), EventKind.OTHER)
    }

    fun fromText(from: String?): String = when {
        from == null -> ""
        from.startsWith("item:") -> itemName(from.removePrefix("item:"))
        from.startsWith("ability:") -> abilityName(from.removePrefix("ability:"))
        from.startsWith("move:") -> data.movesById[toId(from.removePrefix("move:"))]?.name ?: ""
        toId(from) in setOf("psn", "tox") -> "poison"
        toId(from) == "brn" -> "burn"
        else -> cleanText(from, 24)
    }
    fun itemName(s: String?) = data.itemsById[toId(s.orEmpty())]?.name ?: cleanText(s.orEmpty(), 24).ifEmpty { "item" }
    fun abilityName(s: String) = data.abilitiesById[toId(s)]?.name ?: cleanText(s, 24)

    fun faint(a: List<String>) {
        val t = monOf(a.getOrNull(0)) ?: return
        t.fainted = true; t.hp = 0.0
        event("${title(t)} fainted", EventKind.KO)
        val by = lastHit[t]
        val text = when {
            by != null -> "${title(by.first)}'s ${data.movesById[by.second]?.name ?: "attack"} KO'd ${name(t)}"
            lastResidual[t]?.isNotEmpty() == true -> "${title(t)} fainted (${lastResidual[t]})"
            else -> "${title(t)} fainted"
        }
        moment(text, good(1 - t.side))
    }

    fun activate(a: List<String>) {
        val m = monOf(a.getOrNull(0))
        val what = a.getOrNull(1).orEmpty()
        val pm = pending
        if (m != null && pm != null && toId(what.removePrefix("move:")) in PROTECTS) {
            pm.hit(m).blocked = true
            moment("${title(m)}'s ${data.movesById[toId(what.removePrefix("move:"))]?.name ?: "Protect"} blocked ${pm.moveName}", good(m.side))
        }
        if (m != null && (what == "item: Quick Claw" || what == "ability: Quick Draw")) orderAffected += m
        if (m != null && what.startsWith("item:")) setItem(m, what.removePrefix("item:"))
        if (m != null && what.startsWith("ability:")) giveAbility(listOf(m), what.removePrefix("ability:"))
    }

    fun mega(m: Mon, stone: String) {
        if (stone in data.itemsById) { m.item = stone }
        if (m.mega == null) m.mega = data.species.firstOrNull { it.isMega && it.megaItem == stone }
        val text = "${title(m, m.species?.let(::displayName) ?: m.rawName)} Mega Evolved"
        event(text, EventKind.MEGA)
        moment(text, Tone.INFO)
    }

    fun setItem(m: Mon, name: String?) { toId(name.orEmpty()).takeIf { it in data.itemsById && !m.swapped }?.let { if (m.item == null) m.item = it } }

    /** Gives [ability] to the first of [candidates] whose species can have it (the log's "[of]" is not always the owner). */
    fun giveAbility(candidates: List<Mon>, ability: String) {
        val id = toId(ability).takeIf { it in data.abilitiesById } ?: return
        val owner = candidates.firstOrNull { c -> canHave(c, id) } ?: return
        if (owner.mega == null && owner.ability == null) owner.ability = id
    }
    fun canHave(m: Mon, id: String): Boolean {
        val s = m.form ?: return false
        return listOfNotNull(s.abilities.slot0, s.abilities.slot1, s.abilities.hidden).any { toId(it) == id }
    }

    fun ability(a: List<String>) {
        val first = monOf(a.getOrNull(0))
        val of = monOf(tag(a, "of"))
        val shown = a.getOrNull(1).orEmpty()
        giveAbility(listOfNotNull(first, of), shown)
        tag(a, "from")?.takeIf { it.startsWith("ability:") }?.let { giveAbility(listOfNotNull(first, of), it.removePrefix("ability:")) }
        first?.let { event("${title(it)}'s ${abilityName(shown)}", EventKind.OTHER) }
    }

    /** "[from] ability: X" / "[from] item: X" on any line: the "[of]" Pokémon, else the line's own. */
    fun fromTags(a: List<String>) {
        val from = tag(a, "from") ?: return
        val first = monOf(a.getOrNull(0))
        val of = monOf(tag(a, "of"))
        when {
            from.startsWith("ability:") -> giveAbility(listOfNotNull(of, first), from.removePrefix("ability:"))
            from.startsWith("item:") -> (of ?: first)?.let { setItem(it, from.removePrefix("item:")) }
        }
    }

    fun boost(a: List<String>, sign: Int) {
        if (a.getOrNull(1) != "spe") return
        val m = monOf(a.getOrNull(0)) ?: return
        m.stage = (m.stage + sign * (a.getOrNull(2)?.toIntOrNull() ?: 0)).coerceIn(-6, 6)
        changeSpeed()
    }

    fun changeSpeed() { if (turn > 0) speedChanged = true }

    fun sideCondition(a: List<String>, start: Boolean) {
        val side = ident(a.getOrNull(0)?.let { if (':' in it) it else "$it: x" })?.first ?: return
        val what = a.getOrNull(1).orEmpty().removePrefix("move:").trim()
        val id = toId(what)
        val name = data.movesById[id]?.name ?: return
        if (id == "tailwind") { tailwind[side] = start; changeSpeed() }
        event("$name ${if (start) "started" else "ended"} on ${sideOf(side)}", EventKind.FIELD)
        if (start && id == "tailwind") moment("Tailwind on ${sideOf(side)}", good(side))
    }

    fun fieldCondition(a: List<String>, start: Boolean) {
        val id = toId(a.getOrNull(0).orEmpty().removePrefix("move:"))
        val name = data.movesById[id]?.name ?: return
        when (id) {
            "trickroom" -> { trickRoom = start; changeSpeed() }
            "grassyterrain" -> terrain = if (start) Terrain.GRASSY else Terrain.NONE
            "electricterrain" -> terrain = if (start) Terrain.ELECTRIC else Terrain.NONE
            "psychicterrain" -> terrain = if (start) Terrain.PSYCHIC else Terrain.NONE
            "mistyterrain" -> terrain = if (start) Terrain.MISTY else Terrain.NONE
        }
        event("$name ${if (start) "started" else "ended"}", EventKind.FIELD)
        if (start && (id == "trickroom" || id.endsWith("terrain"))) moment("$name started", Tone.INFO)
    }

    fun weather(a: List<String>) {
        if (a.any { it == "[upkeep]" }) return
        val w = when (toId(a.getOrNull(0).orEmpty())) {
            "sunnyday", "desolateland" -> Weather.SUN
            "raindance", "primordialsea" -> Weather.RAIN
            "sandstorm" -> Weather.SAND
            "snowscape", "snow", "hail" -> Weather.SNOW
            "none" -> Weather.NONE
            else -> return
        }
        if (w == weather) return
        weather = w
        changeSpeed()
        val text = if (w == Weather.NONE) "The weather cleared" else "${weatherName(w)} started"
        event(text, EventKind.FIELD)
        if (w != Weather.NONE) moment(text, Tone.INFO)
    }
    fun weatherName(w: Weather) = when (w) { Weather.SUN -> "Sun"; Weather.RAIN -> "Rain"; Weather.SAND -> "Sandstorm"; Weather.SNOW -> "Snow"; Weather.NONE -> "No weather" }

    fun cantText(reason: String) = when (toId(reason)) {
        "flinch" -> "flinched"
        "par" -> "is paralysed and couldn't move"
        "slp" -> "is asleep"
        "frz" -> "is frozen"
        "recharge" -> "must recharge"
        else -> "couldn't move"
    }

    fun showTeam(side: Int, packed: String) {
        sheets = true
        for (set in parsePackedTeam(packed)) {
            val sp = data.speciesById[set.species] ?: continue
            val m = mons.firstOrNull { it.side == side && !it.fromSheet && it.species?.id == sp.id }
                ?: mons.firstOrNull { it.side == side && !it.fromSheet && it.species != null && sameLine(it.species, sp) } ?: continue
            m.fromSheet = true
            set.item.takeIf { it in data.itemsById }?.let { m.item = it }
            set.ability.takeIf { it in data.abilitiesById }?.let { m.ability = it }
            val seen = m.moves.toList(); m.moves.clear()
            (set.moves.filter { it in data.movesById } + seen).forEach { m.moves += it }
        }
    }

    // ---- turn bookkeeping ----------------------------------------------------------------------------------------------
    fun flush() {
        val pm = pending ?: return
        pending = null
        val user = title(pm.user)
        val hits = pm.hits
        val text = when {
            pm.spread || hits.size > 1 -> "$user used ${pm.moveName}" + (if (hits.isEmpty()) "" else ": " + hits.joinToString(", ") { "${title(it.target)} ${hitText(it)}" })
            hits.size == 1 -> "$user used ${pm.moveName} on ${name(hits[0].target)} (${hitText(hits[0])})"
            pm.target != null -> "$user used ${pm.moveName} on ${name(pm.target)}"
            else -> "$user used ${pm.moveName}"
        }
        val events = turns.last()
        if (pm.index < events.size) events[pm.index] = ReplayEvent(turn, text, EventKind.MOVE)
        for (h in hits) {
            val tone = good(pm.user.side)
            if (h.crit) { event("A critical hit on ${name(h.target)}", EventKind.CRIT); moment("$user's ${pm.moveName} landed a critical hit on ${name(h.target)}", tone) }
            if (h.missed) { event("${pm.moveName} missed ${name(h.target)}", EventKind.MISS); moment("$user's ${pm.moveName} missed ${name(h.target)}", good(h.target.side)) }
            if (!h.fainted && h.drop >= 50.0) moment("$user's ${pm.moveName} took ${pct(h.drop)}% from ${name(h.target)}", tone)
        }
    }
    fun hitText(h: Hit) = when {
        h.blocked -> "protected"
        h.missed -> "missed"
        h.immune -> "no effect"
        h.fainted -> "fainted"
        else -> "-${pct(h.drop)}%"
    }

    fun endTurn() {
        flush()
        if (turn > 0) {
            speedFactsOfTurn()
            leaders += leader()
        }
        actions.clear(); speedChanged = false; orderAffected.clear(); lastHit.clear(); lastResidual.clear()
    }

    /** Pokémon left: the number brought (team preview's pick, never more than the team) minus faints. */
    fun left(side: Int): Int {
        val sent = mons.count { it.side == side && it.brought }
        val size = maxOf(sent, listOfNotNull(bring, teamSize[side]).minOrNull() ?: sent)
        return size - mons.count { it.side == side && it.fainted }
    }
    fun leader(): Int? = left(0).compareTo(left(1)).let { if (it > 0) 0 else if (it < 0) 1 else null }

    fun speedFactsOfTurn() {
        val clean = actions.filter { it.clean && it.priority != null }
        for (i in clean.indices) for (j in i + 1 until clean.size) {
            val a = clean[i]; val b = clean[j]
            if (a.mon.side == b.mon.side || a.priority != b.priority || a.mon === b.mon) continue
            if (speedFacts.size >= MAX_FACTS) return
            fun label(x: Action) = title(x.mon) + (if (x.tags.isNotEmpty()) " (${x.tags})" else "")
            val f = a.field // both moved under it: nothing changed Speed between them (clean actions only)
            val conditions = listOfNotNull(weatherName(f.weather).takeIf { f.weather != Weather.NONE }).joinToString(", ")
            speedFacts += SpeedFact(turn, label(a), label(b), conditions)
            val my = mySide ?: continue
            val (mine, theirs) = if (a.mon.side == my) a to b else b to a
            val field = FieldState(doubles, f.weather, f.terrain, false, myTailwind = f.tailwind[my], theirTailwind = f.tailwind[1 - my])
            orders += OrderFact(turn, mons.indexOf(mine.mon), mons.indexOf(theirs.mon), mine.moveId, theirs.moveId, theyFirst = a === theirs,
                field, theirs.their, mine.my)
        }
    }

    fun turningPoint(win: Int) {
        var point: Int? = null
        leaders.forEachIndexed { i, l -> if (l == win && (if (i == 0) null else leaders[i - 1]) != win) point = i + 1 }
        point?.let { t -> if (moments.size < MAX_MOMENTS + 1) moments += KeyMoment(t, "${turnLabel(t)}: turning point. ${who(win)} took the lead for good", good(win)) }
    }

    fun build(): ReplayReview {
        val win = winner
        if (win != null) turningPoint(win)
        val sorted = moments.sortedBy { it.turn }.toMutableList()
        val last = turn
        val first = mySide ?: win ?: 0 // "You lost 0-2": the user's side first when known
        val score = "${left(first).coerceAtLeast(0)}-${left(1 - first).coerceAtLeast(0)}"
        val result = when {
            tie -> KeyMoment(last, "Result: a tie", Tone.INFO)
            win == null -> null
            forfeit != null -> KeyMoment(last, "Result: $forfeit. " + resultWords(win), good(win))
            else -> KeyMoment(last, "Result: ${resultWords(win)} $score", good(win))
        }
        result?.let { sorted += it }
        val ordered = mons.sortedBy { it.side }
        return ReplayReview(
            id = meta.id, formatId = meta.formatId, doubles = doubles, players = List(2) { players[it] ?: "Side ${it + 1}" }, rating = meta.rating,
            uploadedAt = meta.uploadedAt, winner = if (tie) null else win,
            mons = ordered.map { m ->
                ReplayMon(m.side, m.species?.id, m.nick, m.brought, m.led, m.moves.toList(), m.item, m.itemGone, m.ability, m.mega?.id,
                    m.fainted, m.hp, m.fromSheet, m.species?.let(::displayName) ?: m.rawName)
            },
            turns = turns.map { it.toList() }, moments = sorted, speedFacts = speedFacts, openSheets = sheets,
            notChampions = !meta.formatId.startsWith("gen9champions"), format = meta.format, mySide = mySide,
            ratingsAfter = ratingsAfter.toList(),
            orders = orders.map { o -> o.copy(mine = ordered.indexOf(mons[o.mine]), theirs = ordered.indexOf(mons[o.theirs])) },
            tie = tie, forfeit = forfeit != null, startedAt = startedAt,
        )
    }
    fun resultWords(win: Int) = when (mySide) { null -> "${who(win)} won"; win -> "You won"; else -> "You lost" }
}

/** "Start" for turn 0, else "Turn N". */
fun turnLabel(turn: Int) = if (turn == 0) "Start" else "Turn $turn"
