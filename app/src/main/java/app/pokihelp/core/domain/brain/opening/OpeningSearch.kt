package app.pokihelp.core.domain.brain.opening

import app.pokihelp.core.data.GameData
import app.pokihelp.core.domain.brain.Member

/** How many turns are played with every choice weighed; one more is played with plain attacks to see where things stand. */
const val OPENING_TURNS = 2

/** Choices kept per side when both sides' pairs are weighed against each other. */
private const val MY_PAIRS = 7
private const val FOE_PAIRS = 4
/** Attacks kept per Pokémon: its best few by damage. */
private const val ATTACKS = 3

/**
 * Plays an opening for four of mine against four of theirs: leads first, then the back two, in the order they come in.
 *
 * Both sides choose a pair of actions each turn without seeing the other's. Mine is the pair that holds up best against the foe's
 * strongest few answers (half their average, half the worst of them), not the one with the best case. The foe's is the one that
 * hurts my good pairs most. Every pair is judged by playing it, and plain attacks after it, to the end of the horizon.
 *
 * Pure: the same eight Pokémon always give the same [Line]. [checkCancel] runs once per turn.
 */
class OpeningSearch(private val data: GameData) {

    fun play(mine: List<Member>, foes: List<Member>, turns: Int = OPENING_TURNS, checkCancel: () -> Unit = {}): Line {
        val game = Game(Arena(data, mine, foes), turns)
        val log = ArrayList<Step>()
        val s = game.arena.start(log)
        for (turn in 1..turns) {
            checkCancel()
            if (game.over(s)) break
            val (a, b) = game.choose(s, turn)
            game.arena.turn(s, a, b, turn, log)
        }
        return Line(mine, foes, log, game.worth(s, turns), s.hp.toList(), s.alive.toList())
    }

    /** A quick first look at a lead: one weighed turn and one plain one. For ranking many leads before the best are played out. */
    fun glance(mine: List<Member>, foes: List<Member>): Double {
        val game = Game(Arena(data, mine, foes), 1)
        val s = game.arena.start(null)
        val (a, b) = game.choose(s, 1)
        game.arena.turn(s, a, b, 1, null)
        return game.worth(s, 1)
    }

    private class Game(val arena: Arena, val horizon: Int) {

        fun over(s: State) = (0..1).all { s.place[it] < 0 } || (2..3).all { s.place[it] < 0 }

        /** The value of [s] after the turns still to come are played with plain attacks, and one beyond the horizon. */
        fun worth(s: State, after: Int): Double {
            val t = s.copy()
            for (turn in after + 1..horizon + 1) {
                if (over(t)) break
                arena.turn(t, plain(t, 0), plain(t, 1), turn, null)
            }
            return arena.value(t)
        }

        /** Both sides' best attacks, each Pokémon for itself. */
        private fun plain(s: State, side: Int): Array<Choice> = Array(2) { k -> s.place[side * 2 + k].let { if (it < 0 || !s.up(it)) Choice.WAIT else attacks(s, it, 1).firstOrNull()?.first ?: Choice.WAIT } }

        /** [u]'s attacks as things stand, best first: the HP they take, and as much again for a likely KO. What they cost an ally counts against them. */
        private fun attacks(s: State, u: Int, keep: Int): List<Pair<Choice, Double>> {
            val me = arena.unit(u)
            val out = ArrayList<Pair<Choice, Double>>(6)
            val a = arena.foe(s, u, 0)
            val b = arena.foe(s, u, 1)
            val ally = arena.allyOf(s, u)
            for (k in me.moves.indices) {
                val move = me.moves[k]
                if (move.category == "Status" || move.id == "fakeout" || s.lock[u] >= 0 && s.lock[u] != k || arena.charges(s, move)) continue
                fun gain(d: Int, both: Boolean): Double {
                    if (!s.up(d)) return 0.0
                    val h = arena.hit(s, u, d, k, both)
                    return s.alive[d] * h.accuracy * (minOf(h.mean, s.hp[d]) + h.ko(s.hp[d], arena.item(s, d) == "focussash"))
                }
                val cost = if (move.id in SELF_KO) 1.2 else 0.0
                if (arena.spreads(s, move)) {
                    val hitsAlly = move.target == "allAdjacent" && s.up(ally)
                    val both = listOf(s.up(a), s.up(b), hitsAlly).count { it } > 1
                    out += Choice(Act.ATTACK, move, AT_BOTH) to gain(a, both) + gain(b, both) - (if (hitsAlly) gain(ally, both) * 1.2 else 0.0) - cost
                } else {
                    if (s.up(a)) out += Choice(Act.ATTACK, move, 0) to gain(a, false) - cost
                    if (s.up(b)) out += Choice(Act.ATTACK, move, 1) to gain(b, false) - cost
                }
            }
            out.sortByDescending { it.second }
            return if (out.size > keep) out.subList(0, keep) else out
        }

        /** Everything sensible [u] can do this turn. */
        private fun choices(s: State, u: Int): List<Choice> {
            if (u < 0 || !s.up(u)) return listOf(Choice.WAIT)
            val me = arena.unit(u)
            val out = ArrayList<Choice>(8)
            attacks(s, u, ATTACKS).forEach { if (it.second > 0) out += it.first }
            val ally = arena.allyOf(s, u)
            val side = arena.side(u)
            for (k in me.moves.indices) {
                if (s.lock[u] >= 0 && s.lock[u] != k) continue
                val move = me.moves[k]
                val act = actOf(move) ?: continue
                if (act == Act.ATTACK || move.category == "Status" && s.taunt[u] > 0) continue
                fun eachFoe(ok: (Int) -> Boolean = { true }) { for (t in 0..1) arena.foe(s, u, t).let { if (s.up(it) && ok(it)) out += Choice(act, move, t) } }
                when (act) {
                    Act.FAKE_OUT -> if (s.turnsOut[u] == 0) eachFoe { arena.hit(s, u, it, k, false).mean > 0 }
                    Act.PROTECT -> if (!s.stalled[u]) out += Choice(act, move, AT_OWN)
                    Act.TAILWIND -> if (s.tailwind[side] == 0) out += Choice(act, move, AT_OWN)
                    Act.VEIL -> if (s.veil[side] == 0 && s.weather == app.pokihelp.core.domain.damage.Weather.SNOW) out += Choice(act, move, AT_OWN)
                    Act.WEATHER -> if (FIELD_WEATHER[move.id] != s.weather) out += Choice(act, move, AT_OWN)
                    Act.HELPING_HAND, Act.AFTER_YOU, Act.REDIRECT, Act.WIDE_GUARD, Act.QUICK_GUARD -> if (s.up(ally)) out += Choice(act, move, AT_OWN)
                    Act.SLEEP -> eachFoe { s.sleep[it] < DOWN }
                    Act.STATUS -> eachFoe { !s.paralysed[it] && !s.burned[it] }
                    Act.TAUNT -> eachFoe { s.taunt[it] == 0 }
                    Act.ENCORE -> eachFoe { s.lastMove[it] >= 0 && s.lockTurns[it] == 0 }
                    Act.PARTING -> eachFoe()
                    else -> out += Choice(act, move, AT_OWN)
                }
            }
            if (out.isEmpty()) out += Choice.WAIT
            return out
        }

        private fun pairs(s: State, side: Int): List<Array<Choice>> {
            val a = choices(s, s.place[side * 2])
            val b = choices(s, s.place[side * 2 + 1])
            val out = ArrayList<Array<Choice>>(a.size * b.size)
            for (x in a) for (y in b) {
                // Both standing still, or helping a partner that does not attack, wastes the turn.
                if (idle(x) && idle(y) || needsPartner(x) && idle(y) || needsPartner(y) && idle(x)) continue
                out += arrayOf(x, y)
            }
            return out.ifEmpty { listOf(arrayOf(a[0], b[0])) }
        }

        private fun idle(c: Choice) = c.act == Act.WAIT || c.act == Act.PROTECT || needsPartner(c)
        private fun needsPartner(c: Choice) = c.act == Act.HELPING_HAND || c.act == Act.AFTER_YOU

        /** The value for me when both pairs are played now. */
        private fun after(s: State, mine: Array<Choice>, foes: Array<Choice>, turn: Int): Double {
            val t = s.copy()
            arena.turn(t, mine, foes, turn, null)
            return worth(t, turn)
        }

        /** The pair each side plays this turn. */
        fun choose(s: State, turn: Int): Pair<Array<Choice>, Array<Choice>> {
            val mine = pairs(s, 0)
            val theirs = pairs(s, 1)
            // Narrow both lists down against the other side's plain attacks, then weigh what is left against each other.
            val plainFoe = plain(s, 1)
            val m = mine.map { it to after(s, it, plainFoe, turn) }.sortedByDescending { it.second }.take(MY_PAIRS).map { it.first }
            val best = m.first()
            val f = theirs.map { it to after(s, best, it, turn) }.sortedBy { it.second }.take(FOE_PAIRS).map { it.first }
            val table = Array(m.size) { i -> DoubleArray(f.size) { j -> after(s, m[i], f[j], turn) } }
            val mineBest = m.indices.maxByOrNull { i -> 0.5 * table[i].average() + 0.5 * table[i].min() } ?: 0
            // The foe can't see my choice either: it plays what is strong against all my good pairs, a little more against the one I make.
            val foeBest = f.indices.minByOrNull { j -> 0.5 * m.indices.sumOf { table[it][j] } / m.size + 0.5 * table[mineBest][j] } ?: 0
            return m[mineBest] to f[foeBest]
        }
    }
}
