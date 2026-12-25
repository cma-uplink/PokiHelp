package app.pokihelp.core.domain

import app.pokihelp.core.data.Stats
import kotlinx.serialization.Serializable

enum class Stat(val short: String) {
    HP("HP"), ATK("Atk"), DEF("Def"), SPA("SpA"), SPD("SpD"), SPE("Spe")
}

/** All 25 main-series natures; Champions has 21 of them (see [CHAMPIONS_NATURES]). Saved by name through [NatureSerializer]. */
@Serializable(with = NatureSerializer::class)
enum class Nature(val plus: Stat?, val minus: Stat?) {
    HARDY(null, null), LONELY(Stat.ATK, Stat.DEF), BRAVE(Stat.ATK, Stat.SPE), ADAMANT(Stat.ATK, Stat.SPA),
    NAUGHTY(Stat.ATK, Stat.SPD), BOLD(Stat.DEF, Stat.ATK), DOCILE(null, null), RELAXED(Stat.DEF, Stat.SPE),
    IMPISH(Stat.DEF, Stat.SPA), LAX(Stat.DEF, Stat.SPD), TIMID(Stat.SPE, Stat.ATK), HASTY(Stat.SPE, Stat.DEF),
    SERIOUS(null, null), JOLLY(Stat.SPE, Stat.SPA), NAIVE(Stat.SPE, Stat.SPD), MODEST(Stat.SPA, Stat.ATK),
    MILD(Stat.SPA, Stat.DEF), QUIET(Stat.SPA, Stat.SPE), BASHFUL(null, null), RASH(Stat.SPA, Stat.SPD),
    CALM(Stat.SPD, Stat.ATK), GENTLE(Stat.SPD, Stat.DEF), SASSY(Stat.SPD, Stat.SPE), CAREFUL(Stat.SPD, Stat.SPA),
    QUIRKY(null, null);

    val displayName: String get() = name.lowercase().replaceFirstChar { it.uppercase() }
    val label: String get() = if (plus == null) displayName else "$displayName (+${plus.short} −${minus!!.short})"
}

fun spTotal(sp: Stats): Int = sp.total

/** Champions level-50 stats (Showdown champions/scripts.ts): IVs fixed, SP replaces EVs. */
fun statsAt50(base: Stats, sp: Stats = Stats.ZERO, nature: Nature = DEFAULT_NATURE, maxSpPerStat: Int = 32): Stats =
    statsAt50(base, sp, nature.plus, nature.minus, maxSpPerStat)

/** Same formula with the +10% and −10% stats given directly; the detail SP preview can set one without the other. */
fun statsAt50(base: Stats, sp: Stats, plus: Stat?, minus: Stat?, maxSpPerStat: Int = 32): Stats {
    Stat.entries.forEach { require(sp[it] in 0..maxSpPerStat) { "SP for $it out of range: ${sp[it]}" } }
    fun other(stat: Stat): Int {
        val raw = base[stat] + sp[stat] + 20
        return when (stat) {
            plus -> raw * 110 / 100
            minus -> raw * 90 / 100
            else -> raw
        }
    }
    return Stats(
        hp = base.hp + sp.hp + 75,
        atk = other(Stat.ATK), def = other(Stat.DEF), spa = other(Stat.SPA),
        spd = other(Stat.SPD), spe = other(Stat.SPE),
    )
}
