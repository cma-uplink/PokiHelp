package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.GameData
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.damage.Battler
import app.pokihelp.core.domain.damage.Field
import java.util.concurrent.ConcurrentHashMap

/**
 * One move into one target as a duel reads it ([bestDuelHit]), kept by what the calc looks at: the attacker's side of it and the target's.
 * A set with one move changed, or its points moved from Speed to HP, then works out only the hits that really change. A search tries
 * hundreds of such sets. Every value is a pure calculation, so a full map starts over and costs time, never another answer.
 */
internal object HitCache {
    private const val CAP = 150_000
    private const val ID_BITS = 24
    private const val MOVE_BITS = 10

    /** Moves that read a stat of the side it is not kept for: worked out every time. */
    private val ODD_MOVES = setOf("bodypress", "foulplay", "electroball", "gyroball", "finalgambit", "endeavor")
    /** Abilities that read all five stats. */
    private val ALL_STATS = setOf("protosynthesis", "quarkdrive")

    /** A battler without what it can't show in this role, and what the duel reads of the build beside it. */
    private data class SideKey(val battler: Battler, val read: String?)

    /** Everything kept for one version of the game data. */
    private class Store(val data: GameData) {
        val hits = ConcurrentHashMap<Long, Any>()
        val ids = ConcurrentHashMap<SideKey, Int>()
        val moves = ConcurrentHashMap<Move, Int>()
        val next = java.util.concurrent.atomic.AtomicInteger()
        val nextMove = java.util.concurrent.atomic.AtomicInteger()
    }
    /** A member's number in the store it was given for. */
    internal class Id(val store: Any, val id: Int)
    private val NOTHING = Any()
    @Volatile private var store: Store? = null

    private fun storeFor(data: GameData): Store = store?.takeIf { it.data === data } ?: synchronized(this) { store?.takeIf { it.data === data } ?: Store(data).also { store = it } }

    private fun Store.idOf(key: SideKey): Int = ids[key] ?: run {
        if (ids.size >= CAP) ids.clear() // numbers are never used twice, so an old one only finds nothing
        ids.computeIfAbsent(key) { next.getAndIncrement() }
    }

    private fun attackerId(s: Store, m: Member, intimidated: Boolean): Int {
        (if (intimidated) m.hitIdIntimidated else m.hitId)?.takeIf { it.store === s }?.let { return it.id }
        val b = if (intimidated) m.attackerIntimidated else m.attacker
        val shown = b.copy(stats = Stats(0, b.stats.atk, 0, b.stats.spa, 0, 0), speed = 0)
        val id = Id(s, s.idOf(SideKey(shown, m.ability)))
        if (intimidated) m.hitIdIntimidated = id else m.hitId = id
        return id.id
    }

    private fun targetId(s: Store, m: Member): Int {
        m.targetId?.takeIf { it.store === s }?.let { return it.id }
        val b = m.defender
        val id = Id(s, s.idOf(SideKey(b.copy(stats = Stats(b.stats.hp, 0, b.stats.def, 0, b.stats.spd, 0), speed = 0), "target ${m.slot.item}")))
        m.targetId = id
        return id.id
    }

    /** [work]'s hit of [move] from [a] into [b] on [field] (null: it does nothing), kept when both sides can be told apart by what they show. */
    fun hit(data: GameData, a: Member, b: Member, move: Move, field: Field, intimidated: Boolean, work: () -> DuelHit?): DuelHit? {
        if (move.id in ODD_MOVES || a.ability in ALL_STATS || b.ability in ALL_STATS) return work()
        val s = storeFor(data)
        val x = attackerId(s, a, intimidated)
        val y = targetId(s, b)
        val m = s.moves[move] ?: s.moves.computeIfAbsent(move) { s.nextMove.getAndIncrement() }
        if (x or y ushr ID_BITS != 0 || m ushr MOVE_BITS != 0) return work()
        val key = (x.toLong() shl ID_BITS or y.toLong() shl MOVE_BITS or m.toLong()) shl 4 or (field.weather.ordinal.toLong() shl 1) or (if (field.doubles) 1L else 0L)
        s.hits[key]?.let { return it as? DuelHit }
        val v = work()
        if (s.hits.mappingCount() >= CAP) s.hits.clear()
        s.hits[key] = v ?: NOTHING
        return v
    }
}
