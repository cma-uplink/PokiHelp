package app.pokihelp.core.domain

import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder

/**
 * The natures Pokémon Champions does not have. The game calls natures "Stat Alignments" (the app keeps "nature") and has 21,
 * not 25: the four redundant neutral ones below were removed, and Serious is the only neutral one left.
 * Source: ChampsDex, "Pokémon Champions natures guide 2026", https://champsdex.com/posts/pokemon-champions-natures-guide-2026/
 * (verified 2026-12-20). If the game adds any back, take it out of this set: every picker, default and check follows it.
 */
val NOT_IN_CHAMPIONS_NATURES: Set<Nature> = setOf(Nature.HARDY, Nature.DOCILE, Nature.BASHFUL, Nature.QUIRKY)

/** The natures a player can pick in Champions, in [Nature] order. */
val CHAMPIONS_NATURES: List<Nature> = Nature.entries.filter { it !in NOT_IN_CHAMPIONS_NATURES }

/** The neutral nature the app starts every build with; with no Stat Points it means "no nature chosen yet". */
val DEFAULT_NATURE: Nature get() = Nature.SERIOUS

val Nature.inChampions: Boolean get() = this !in NOT_IN_CHAMPIONS_NATURES

/** No stat raised or lowered. Old saves can still hold Hardy, Docile, Bashful or Quirky; they count as neutral too. */
val Nature.isNeutral: Boolean get() = plus == null

/** The nature as Champions has it: a removed neutral one becomes [DEFAULT_NATURE] (same stats); every other one stays. */
fun Nature.inGame(): Nature = if (inChampions) this else DEFAULT_NATURE

/** "Jolly", "jolly" or "JOLLY" -> the game's nature ([inGame]: "Hardy" reads as Serious); null when no nature has that name. */
fun natureNamed(name: String): Nature? = Nature.entries.firstOrNull { it.name.equals(name.trim(), ignoreCase = true) }?.inGame()

/**
 * Natures in saved JSON (teams, owned builds, match logs): written by name, read through [inGame], so a team saved with Hardy
 * before Champions dropped it loads as Serious. An unknown name still fails, as the plain enum serializer did.
 */
object NatureSerializer : KSerializer<Nature> {
    override val descriptor: SerialDescriptor = PrimitiveSerialDescriptor("app.pokihelp.core.domain.Nature", PrimitiveKind.STRING)
    override fun serialize(encoder: Encoder, value: Nature) = encoder.encodeString(value.name)
    override fun deserialize(decoder: Decoder): Nature {
        val name = decoder.decodeString()
        return Nature.entries.firstOrNull { it.name == name }?.inGame() ?: throw SerializationException("Unknown nature \"$name\"")
    }
}
