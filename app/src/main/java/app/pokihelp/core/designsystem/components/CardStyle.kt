package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.SlabDepth

/** Flat is the default; only tappable cards are raised, and one hero per screen carries a coloured band (F1). */
enum class CardKind { Flat, Tappable, Hero }

data class CardLook(val depth: SlabDepth, val shadow: Dp, val bandWidth: Dp)

fun cardLook(kind: CardKind): CardLook = when (kind) {
    CardKind.Flat -> CardLook(SlabDepth.None, 0.dp, 0.dp)
    CardKind.Tappable -> CardLook(SlabDepth.Low, 2.dp, 0.dp)
    CardKind.Hero -> CardLook(SlabDepth.None, 0.dp, 4.dp)
}
