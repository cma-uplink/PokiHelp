package app.pokihelp.core.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver

/** chip/onChip/rim are shared across themes; tint/onTint/accent are per theme. */
data class TypeColor(val chip: Color, val onChip: Color, val rim: Color, val tint: Color, val onTint: Color, val accent: Color)

class PokiTypeColors(private val map: Map<String, TypeColor>) {
    fun has(type: String) = map.containsKey(type.lowercase())
    operator fun get(type: String): TypeColor = map[type.lowercase()] ?: map.getValue("normal")
}

object MoveCategoryColors {
    val Physical = Color(0xFFFF6A3D)
    val Special = Color(0xFF4C8DFF)
    val Status = Color(0xFFB0ABC2)
    /** Ink for the pixel icon drawn on a category tile. */
    val OnTile = Color(0xFF1C1428)

    /** The flat fill of [category]'s badge. */
    fun fill(category: String): Color = when (category) {
        "Physical" -> Physical
        "Special" -> Special
        else -> Status
    }
}

private val LightTypes = PokiTypeColors(mapOf(
    "normal" to TypeColor(Color(0xFF9FA19F), Color(0xFF1C1428), Color(0xFF676967), Color(0xFFECE7DD), Color(0xFF4D4852), Color(0xFF838484)),
    "fire" to TypeColor(Color(0xFFE22527), Color(0xFFFFFFFF), Color(0xFF931819), Color(0xFFF9CFC5), Color(0xFF661924), Color(0xFFC42226)),
    "water" to TypeColor(Color(0xFF2D83F2), Color(0xFF1C1428), Color(0xFF1D559D), Color(0xFFD5E1ED), Color(0xFF213D71), Color(0xFF2A72D3)),
    "electric" to TypeColor(Color(0xFFFAC000), Color(0xFF1C1428), Color(0xFFA27D00), Color(0xFFFEEEBD), Color(0xFF6F5415), Color(0xFFA98205)),
    "grass" to TypeColor(Color(0xFF3FA129), Color(0xFF1C1428), Color(0xFF29691B), Color(0xFFD9E7C5), Color(0xFF284825), Color(0xFF398C28)),
    "ice" to TypeColor(Color(0xFF3DCEF3), Color(0xFF1C1428), Color(0xFF28869E), Color(0xFFD8F0ED), Color(0xFF275971), Color(0xFF2C8BA5)),
    "fighting" to TypeColor(Color(0xFFFF8000), Color(0xFF1C1428), Color(0xFFA65300), Color(0xFFFFE1BD), Color(0xFF713C15), Color(0xFFD06805)),
    "poison" to TypeColor(Color(0xFF9141CB), Color(0xFFFFFFFF), Color(0xFF5E2A84), Color(0xFFE9D4E5), Color(0xFF472462), Color(0xFF7F3AB2)),
    "ground" to TypeColor(Color(0xFF915121), Color(0xFFFFFFFF), Color(0xFF5E3515), Color(0xFFE9D7C3), Color(0xFF472A22), Color(0xFF7F4821)),
    "flying" to TypeColor(Color(0xFF81B9EF), Color(0xFF1C1428), Color(0xFF54789B), Color(0xFFE6ECED), Color(0xFF415170), Color(0xFF5F85AD)),
    "psychic" to TypeColor(Color(0xFFEF4179), Color(0xFF1C1428), Color(0xFF9B2A4F), Color(0xFFFCD4D5), Color(0xFF6B2443), Color(0xFFCF3A6C)),
    "bug" to TypeColor(Color(0xFF91A119), Color(0xFF1C1428), Color(0xFF5E6910), Color(0xFFE9E7C2), Color(0xFF47481F), Color(0xFF7F8C1A)),
    "rock" to TypeColor(Color(0xFFAFA981), Color(0xFF1C1428), Color(0xFF726E54), Color(0xFFEFE9D7), Color(0xFF534B46), Color(0xFF878166)),
    "ghost" to TypeColor(Color(0xFF704170), Color(0xFFFFFFFF), Color(0xFF492A49), Color(0xFFE2D4D3), Color(0xFF3B2440), Color(0xFF633A64)),
    "dragon" to TypeColor(Color(0xFF5060E1), Color(0xFFFFFFFF), Color(0xFF343E92), Color(0xFFDCDAEA), Color(0xFF2F306B), Color(0xFF4854C4)),
    "dark" to TypeColor(Color(0xFF624D4E), Color(0xFFFFFFFF), Color(0xFF403233), Color(0xFFE0D7CC), Color(0xFF352833), Color(0xFF574447)),
    "steel" to TypeColor(Color(0xFF60A1B8), Color(0xFF1C1428), Color(0xFF3E6978), Color(0xFFDFE7E2), Color(0xFF35485B), Color(0xFF568CA2)),
    "fairy" to TypeColor(Color(0xFFEF70EF), Color(0xFF1C1428), Color(0xFF9B499B), Color(0xFFFCDEED), Color(0xFF6B3670), Color(0xFFC35CC4)),
))

private val DarkTypes = PokiTypeColors(mapOf(
    "normal" to TypeColor(Color(0xFF9FA19F), Color(0xFF1C1428), Color(0xFF676967), Color(0xFF424456), Color(0xFFE4E0D6), Color(0xFF9FA19F)),
    "fire" to TypeColor(Color(0xFFE22527), Color(0xFFFFFFFF), Color(0xFF931819), Color(0xFF591A2D), Color(0xFFF7BEB5), Color(0xFFE22527)),
    "water" to TypeColor(Color(0xFF2D83F2), Color(0xFF1C1428), Color(0xFF1D559D), Color(0xFF1B3A72), Color(0xFFC4D8EE), Color(0xFF2D83F2)),
    "electric" to TypeColor(Color(0xFFFAC000), Color(0xFF1C1428), Color(0xFFA27D00), Color(0xFF614E20), Color(0xFFFEE9AA), Color(0xFFFAC000)),
    "grass" to TypeColor(Color(0xFF3FA129), Color(0xFF1C1428), Color(0xFF29691B), Color(0xFF21442E), Color(0xFFC9E0B5), Color(0xFF3FA129)),
    "ice" to TypeColor(Color(0xFF3DCEF3), Color(0xFF1C1428), Color(0xFF28869E), Color(0xFF215372), Color(0xFFC9EDEE), Color(0xFF3DCEF3)),
    "fighting" to TypeColor(Color(0xFFFF8000), Color(0xFF1C1428), Color(0xFFA65300), Color(0xFF633920), Color(0xFFFFD7AA), Color(0xFFFF8000)),
    "poison" to TypeColor(Color(0xFF9141CB), Color(0xFFFFFFFF), Color(0xFF5E2A84), Color(0xFF3D2365), Color(0xFFE0C5E3), Color(0xFF9141CB)),
    "ground" to TypeColor(Color(0xFF915121), Color(0xFFFFFFFF), Color(0xFF5E3515), Color(0xFF3D292B), Color(0xFFE0CAB3), Color(0xFF9A5F33)),
    "flying" to TypeColor(Color(0xFF81B9EF), Color(0xFF1C1428), Color(0xFF54789B), Color(0xFF384C71), Color(0xFFDCE7ED), Color(0xFF81B9EF)),
    "psychic" to TypeColor(Color(0xFFEF4179), Color(0xFF1C1428), Color(0xFF9B2A4F), Color(0xFF5D2349), Color(0xFFFBC5CC), Color(0xFFEF4179)),
    "bug" to TypeColor(Color(0xFF91A119), Color(0xFF1C1428), Color(0xFF5E6910), Color(0xFF3D4428), Color(0xFFE0E0B1), Color(0xFF91A119)),
    "rock" to TypeColor(Color(0xFFAFA981), Color(0xFF1C1428), Color(0xFF726E54), Color(0xFF47474C), Color(0xFFE9E3CE), Color(0xFFAFA981)),
    "ghost" to TypeColor(Color(0xFF704170), Color(0xFFFFFFFF), Color(0xFF492A49), Color(0xFF322346), Color(0xFFD7C5C9), Color(0xFF865E86)),
    "dragon" to TypeColor(Color(0xFF5060E1), Color(0xFFFFFFFF), Color(0xFF343E92), Color(0xFF272E6C), Color(0xFFCECEE9), Color(0xFF5060E1)),
    "dark" to TypeColor(Color(0xFF624D4E), Color(0xFFFFFFFF), Color(0xFF403233), Color(0xFF2D273A), Color(0xFFD3C9C0), Color(0xFF7B6869)),
    "steel" to TypeColor(Color(0xFF60A1B8), Color(0xFF1C1428), Color(0xFF3E6978), Color(0xFF2D445E), Color(0xFFD2E0DD), Color(0xFF60A1B8)),
    "fairy" to TypeColor(Color(0xFFEF70EF), Color(0xFF1C1428), Color(0xFF9B499B), Color(0xFF5D3371), Color(0xFFFBD3ED), Color(0xFFEF70EF)),
))

fun pokiTypeColors(dark: Boolean): PokiTypeColors = if (dark) DarkTypes else LightTypes

/** Sprite frame fill: the type colour over the card, at 22% by day and 25% at night (the design's `--t-tint`). */
fun spriteFrameFill(type: String, dark: Boolean): Color =
    LightTypes[type].chip.copy(alpha = if (dark) 0.25f else 0.22f).compositeOver(if (dark) PokiDarkExtended.cardFill else PokiLightExtended.cardFill)

/** The 1dp edge of a type tag: its own colour at 72% (the design's `--t-step`). */
fun TypeColor.tagEdge(): Color = Color(red = chip.red * 0.72f, green = chip.green * 0.72f, blue = chip.blue * 0.72f)

val LocalPokiTypeColors = staticCompositionLocalOf { LightTypes }
