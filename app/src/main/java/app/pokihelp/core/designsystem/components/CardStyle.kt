package app.pokihelp.core.designsystem.components

import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.SlabDepth

/** Flat is the default; only tappable cards are raised, and one hero per screen carries a coloured band (F1). */
enum class CardKind { Flat, Tappable, Hero }

data class CardLook(val depth: SlabDepth, val bandWidth: Dp)

fun cardLook(kind: CardKind): CardLook = when (kind) {
    CardKind.Flat -> CardLook(SlabDepth.None, 0.dp)
    CardKind.Tappable -> CardLook(SlabDepth.Raised, 0.dp)
    CardKind.Hero -> CardLook(SlabDepth.None, 5.dp)
}
