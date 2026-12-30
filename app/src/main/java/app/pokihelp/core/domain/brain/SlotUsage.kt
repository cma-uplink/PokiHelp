package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Ability
import app.pokihelp.core.data.Item
import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Stats
import app.pokihelp.core.domain.Nature

/**
 * What players run on one Pokémon in one format, from one source only. [live]: Battle Data (whose natures are its own shares and
 * whose spreads are the ladder's nature + SP pairing, a guess: [pairingGuessed]); else Smogon or the sample file. [source] is the
 * full label with its date ("Battle data provided by Pokémon Champions Battle Data · updated 22 Dec 2026", "Smogon · Reg M-C · Nov 2026", "Sample").
 * Every share is 0..1, most used first. A card never takes a number from another source.
 */
data class SlotUsage(
    val moves: List<Pair<Move, Double>>,
    val abilities: List<Pair<Ability, Double>>,
    val items: List<Pair<Item, Double>>,
    val natures: List<Pair<Nature, Double>>,
    val spreads: List<Pair<Nature, Stats>>,
    val live: Boolean,
    val source: String,
    val pairingGuessed: Boolean,
    /** Each of [spreads]' share of sets, same order; empty when unknown (a live paired guess has none). */
    val spreadShares: List<Double> = emptyList(),
    /** Team species most paired with it first (live: the ladder's teammate ranks; Smogon: its teammates by share). Ranks only. */
    val teammates: List<String> = emptyList(),
    /** The share of teams that bring it, 0..1; 0 when the source gives only a rank (the live ladder). */
    val teamShare: Double = 0.0,
)
