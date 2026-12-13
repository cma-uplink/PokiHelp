package app.pokihelp.core.designsystem

import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

/** chip/onChip are shared across themes; tint/onTint/accent are per theme. */
data class TypeColor(val chip: Color, val onChip: Color, val tint: Color, val onTint: Color, val accent: Color)

class PokiTypeColors(private val map: Map<String, TypeColor>) {
    fun has(type: String) = map.containsKey(type.lowercase())
    operator fun get(type: String): TypeColor = map[type.lowercase()] ?: map.getValue("normal")
}

object MoveCategoryColors {
    val Physical = Color(0xFFD9541E)
    val Special = Color(0xFF3D6FE0)
    val Status = Color(0xFF7A7986)
}

private val LightTypes = PokiTypeColors(mapOf(
    "normal" to TypeColor(Color(0xFF9FA19F), Color(0xFF1B1B1F), Color(0xFFE7E8E6), Color(0xFF393C3B), Color(0xFF5C5F5D)),
    "fire" to TypeColor(Color(0xFFE22527), Color(0xFFFFFFFF), Color(0xFFFFE2DE), Color(0xFF5B2F2A), Color(0xFF84514B)),
    "water" to TypeColor(Color(0xFF2D83F2), Color(0xFF1B1B1F), Color(0xFFDFE8FF), Color(0xFF293C5B), Color(0xFF4D5F80)),
    "electric" to TypeColor(Color(0xFFFAC000), Color(0xFF1B1B1F), Color(0xFFFFE5B1), Color(0xFF4B3909), Color(0xFF715C29)),
    "grass" to TypeColor(Color(0xFF3FA129), Color(0xFF1B1B1F), Color(0xFFD2F1C3), Color(0xFF294121), Color(0xFF4B6541)),
    "ice" to TypeColor(Color(0xFF3DCEF3), Color(0xFF1B1B1F), Color(0xFFC3EFFF), Color(0xFF0E414E), Color(0xFF386472)),
    "fighting" to TypeColor(Color(0xFFFF8000), Color(0xFF1B1B1F), Color(0xFFFFE3D3), Color(0xFF583216), Color(0xFF815436)),
    "poison" to TypeColor(Color(0xFF9141CB), Color(0xFFFFFFFF), Color(0xFFF6E1FF), Color(0xFF483356), Color(0xFF6C567B)),
    "ground" to TypeColor(Color(0xFF915121), Color(0xFFFFFFFF), Color(0xFFFFE3D3), Color(0xFF523521), Color(0xFF795740)),
    "flying" to TypeColor(Color(0xFF81B9EF), Color(0xFF1B1B1F), Color(0xFFD9EAFF), Color(0xFF293D50), Color(0xFF4D6075)),
    "psychic" to TypeColor(Color(0xFFEF4179), Color(0xFF1B1B1F), Color(0xFFFFE1E5), Color(0xFF5A2E38), Color(0xFF82505B)),
    "bug" to TypeColor(Color(0xFF91A119), Color(0xFF1B1B1F), Color(0xFFE6EDB1), Color(0xFF393F13), Color(0xFF5C6233)),
    "rock" to TypeColor(Color(0xFFAFA981), Color(0xFF1B1B1F), Color(0xFFEFE9C8), Color(0xFF3F3C25), Color(0xFF635F45)),
    "ghost" to TypeColor(Color(0xFF704170), Color(0xFFFFFFFF), Color(0xFFFEDFF8), Color(0xFF493548), Color(0xFF6E576C)),
    "dragon" to TypeColor(Color(0xFF5060E1), Color(0xFFFFFFFF), Color(0xFFE6E6FF), Color(0xFF35395C), Color(0xFF585C81)),
    "dark" to TypeColor(Color(0xFF624D4E), Color(0xFFFFFFFF), Color(0xFFFFE1E2), Color(0xFF4E3537), Color(0xFF735759)),
    "steel" to TypeColor(Color(0xFF60A1B8), Color(0xFF1B1B1F), Color(0xFFD3ECF7), Color(0xFF283F47), Color(0xFF4B626B)),
    "fairy" to TypeColor(Color(0xFFEF70EF), Color(0xFF1B1B1F), Color(0xFFFFDFF8), Color(0xFF50314E), Color(0xFF765372)),
))

private val DarkTypes = PokiTypeColors(mapOf(
    "normal" to TypeColor(Color(0xFF9FA19F), Color(0xFF1B1B1F), Color(0xFF393C3B), Color(0xFFE1E3E0), Color(0xFFB7B9B7)),
    "fire" to TypeColor(Color(0xFFE22527), Color(0xFFFFFFFF), Color(0xFF5B2F2A), Color(0xFFFFDAD6), Color(0xFFEAA9A1)),
    "water" to TypeColor(Color(0xFF2D83F2), Color(0xFF1B1B1F), Color(0xFF293C5B), Color(0xFFD6E3FF), Color(0xFFA7B9DF)),
    "electric" to TypeColor(Color(0xFFFAC000), Color(0xFF1B1B1F), Color(0xFF4B3909), Color(0xFFFDDFA0), Color(0xFFD1B67A)),
    "grass" to TypeColor(Color(0xFF3FA129), Color(0xFF1B1B1F), Color(0xFF294121), Color(0xFFCDEBBD), Color(0xFFA4C196)),
    "ice" to TypeColor(Color(0xFF3DCEF3), Color(0xFF1B1B1F), Color(0xFF0E414E), Color(0xFFBCEAFA), Color(0xFF93C0CF)),
    "fighting" to TypeColor(Color(0xFFFF8000), Color(0xFF1B1B1F), Color(0xFF583216), Color(0xFFFFDCC7), Color(0xFFE6AD88)),
    "poison" to TypeColor(Color(0xFF9141CB), Color(0xFFFFFFFF), Color(0xFF483356), Color(0xFFF3DAFF), Color(0xFFCAAFD9)),
    "ground" to TypeColor(Color(0xFF915121), Color(0xFFFFFFFF), Color(0xFF523521), Color(0xFFFFDCC7), Color(0xFFDCB095)),
    "flying" to TypeColor(Color(0xFF81B9EF), Color(0xFF1B1B1F), Color(0xFF293D50), Color(0xFFD0E5FD), Color(0xFFA6BBD2)),
    "psychic" to TypeColor(Color(0xFFEF4179), Color(0xFF1B1B1F), Color(0xFF5A2E38), Color(0xFFFFD9DF), Color(0xFFE6A8B4)),
    "bug" to TypeColor(Color(0xFF91A119), Color(0xFF1B1B1F), Color(0xFF393F13), Color(0xFFE1E7AC), Color(0xFFB7BD85)),
    "rock" to TypeColor(Color(0xFFAFA981), Color(0xFF1B1B1F), Color(0xFF3F3C25), Color(0xFFE9E3C2), Color(0xFFBFB99A)),
    "ghost" to TypeColor(Color(0xFF704170), Color(0xFFFFFFFF), Color(0xFF493548), Color(0xFFF8DAF3), Color(0xFFCDB0C8)),
    "dragon" to TypeColor(Color(0xFF5060E1), Color(0xFFFFFFFF), Color(0xFF35395C), Color(0xFFDFE0FF), Color(0xFFB2B6E0)),
    "dark" to TypeColor(Color(0xFF624D4E), Color(0xFFFFFFFF), Color(0xFF4E3537), Color(0xFFFFDADB), Color(0xFFD3B0B2)),
    "steel" to TypeColor(Color(0xFF60A1B8), Color(0xFF1B1B1F), Color(0xFF283F47), Color(0xFFCEE6F1), Color(0xFFA4BDC7)),
    "fairy" to TypeColor(Color(0xFFEF70EF), Color(0xFF1B1B1F), Color(0xFF50314E), Color(0xFFFFD6F8), Color(0xFFD6ACCF)),
))

fun pokiTypeColors(dark: Boolean): PokiTypeColors = if (dark) DarkTypes else LightTypes

val LocalPokiTypeColors = staticCompositionLocalOf { LightTypes }
