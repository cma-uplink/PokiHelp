package app.pokihelp.core.domain.brain

import app.pokihelp.core.data.Move
import app.pokihelp.core.data.Species
import app.pokihelp.core.domain.damage.ATE
import app.pokihelp.core.domain.damage.NO_TYPE_CHANGE
import app.pokihelp.feature.teams.abilityTypeModifier

/**
 * What an ability does to a move's power and type, for move scoring (spec A 1). Only boosts that need no battle state:
 * Guts, Blaze, Analytic, Protosynthesis and the like depend on the turn, so they stay out. The calc does not read this
 * table; AbilityEffectsTest proves the two agree on every damaging move.
 */
object AbilityEffects {
    /** A power rule: [factor] when [applies] holds for the move (its type already changed by the ability). */
    private class Boost(val factor: Double, val applies: (move: Move, type: String) -> Boolean)

    private fun flag(f: String, factor: Double) = Boost(factor) { m, _ -> m.has(f) }
    private fun type(t: String, factor: Double) = Boost(factor) { _, type -> type == t }
    private fun physical(factor: Double) = Boost(factor) { m, _ -> m.category == "Physical" }
    private val turnsNormal = Boost(1.2) { m, _ -> m.type == "Normal" && m.id !in NO_TYPE_CHANGE }

    // The factors are the calc's own (Damage.kt): 6144/4096 = 1.5, 5325/4096 ≈ 1.3, 4915/4096 ≈ 1.2, 8192/4096 = 2.
    private val boosts: Map<String, Boost> = mapOf(
        "technician" to Boost(1.5) { m, _ -> m.power in 1..60 },
        "megalauncher" to flag("pulse", 1.5),
        "strongjaw" to flag("bite", 1.5),
        "sharpness" to flag("slicing", 1.5),
        "steelyspirit" to type("Steel", 1.5),
        "toughclaws" to flag("contact", 1.3),
        "punkrock" to flag("sound", 1.3),
        "sheerforce" to Boost(1.3) { m, _ -> m.secondary || m.id == "electroshot" || m.id == "orderup" },
        "ironfist" to flag("punch", 1.2),
        "reckless" to Boost(1.2) { m, _ -> m.recoil },
        "normalize" to Boost(1.2) { m, _ -> m.id !in NO_TYPE_CHANGE },
        "hugepower" to physical(2.0),
        "purepower" to physical(2.0),
        "gorillatactics" to physical(1.5),
        "dragonsmaw" to type("Dragon", 1.5),
        "firemane" to type("Fire", 1.5),
        "steelworker" to type("Steel", 1.5),
        "rockypayload" to type("Rock", 1.5),
        "transistor" to type("Electric", 1.3),
        "waterbubble" to type("Water", 2.0),
    ) + ATE.keys.associateWith { turnsNormal }

    /** Adaptability: STAB ×2 instead of ×1.5. Its effect shows in the STAB line, so it has no boost label. */
    private const val ADAPTABILITY = "adaptability"
    private const val ADAPTABILITY_FACTOR = 4.0 / 3

    /** Ability ids with a power or type rule. Liquid Voice only changes type. */
    val covered: Set<String> = boosts.keys + ADAPTABILITY + "liquidvoice"

    /** Display names for the labels, so [boostLabel] needs no GameData. */
    val names: Map<String, String> = mapOf(
        "technician" to "Technician", "megalauncher" to "Mega Launcher", "strongjaw" to "Strong Jaw", "sharpness" to "Sharpness",
        "steelyspirit" to "Steely Spirit", "toughclaws" to "Tough Claws", "punkrock" to "Punk Rock", "sheerforce" to "Sheer Force",
        "ironfist" to "Iron Fist", "reckless" to "Reckless", "aerilate" to "Aerilate", "pixilate" to "Pixilate",
        "refrigerate" to "Refrigerate", "galvanize" to "Galvanize", "dragonize" to "Dragonize", "normalize" to "Normalize",
        "liquidvoice" to "Liquid Voice", "hugepower" to "Huge Power", "purepower" to "Pure Power", "gorillatactics" to "Gorilla Tactics",
        "dragonsmaw" to "Dragon's Maw", "firemane" to "Fire Mane", "steelworker" to "Steelworker", "rockypayload" to "Rocky Payload",
        "transistor" to "Transistor", "waterbubble" to "Water Bubble", "adaptability" to "Adaptability",
    )

    /** The partner's job of abilities that guard the ally (Doubles). */
    private val partnerEffects: Map<String, String> = mapOf(
        "armortail" to "Blocks Fake Out and other priority moves aimed at your side",
        "queenlymajesty" to "Blocks Fake Out and other priority moves aimed at your side",
        "dazzling" to "Blocks Fake Out and other priority moves aimed at your side",
        "friendguard" to "Partner takes 25% less damage",
        "telepathy" to "Takes no damage from the partner's moves",
    )

    /** The move's type once the ability has acted: -ate abilities and Normalize, Liquid Voice on sound moves. */
    fun typeAfterAbility(abilityId: String?, move: Move): String {
        if (abilityId == null || move.id in NO_TYPE_CHANGE) return move.type
        ATE[abilityId]?.let { if (move.type == "Normal") return it }
        return when {
            abilityId == "normalize" -> "Normal"
            abilityId == "liquidvoice" && move.has("sound") -> "Water"
            else -> move.type
        }
    }

    /** How much the ability multiplies [move]'s damage for [user]; 1.0 for status moves and abilities with no rule. */
    fun powerMultiplier(abilityId: String?, move: Move, user: Species): Double {
        if (abilityId == null || move.category == "Status") return 1.0
        if (abilityId == ADAPTABILITY) return if (typeAfterAbility(abilityId, move) in user.types) ADAPTABILITY_FACTOR else 1.0
        return boostFactor(abilityId, move)
    }

    /** "Mega Launcher ×1.5" when the ability boosts [move], else null (and always null for Adaptability). */
    fun boostLabel(abilityId: String?, move: Move): String? {
        if (abilityId == null || move.category == "Status") return null
        val factor = boostFactor(abilityId, move).takeIf { it > 1.0 } ?: return null
        val shown = if (factor == Math.floor(factor)) factor.toInt().toString() else factor.toString()
        return "${names.getValue(abilityId)} ×$shown"
    }

    /** True when a partner with [abilityId] takes nothing from a [moveType] move: Levitate, Water Absorb, Telepathy... */
    fun partnerImmuneTo(abilityId: String?, moveType: String): Boolean =
        abilityId == "telepathy" || abilityTypeModifier(abilityId, moveType) == 0.0

    /** The one-line partner job for Armor Tail, Queenly Majesty, Dazzling, Friend Guard and Telepathy, else null. */
    fun partnerEffect(abilityId: String?): String? = partnerEffects[abilityId]

    private fun boostFactor(abilityId: String, move: Move): Double {
        val boost = boosts[abilityId] ?: return 1.0
        return if (boost.applies(move, typeAfterAbility(abilityId, move))) boost.factor else 1.0
    }
}
