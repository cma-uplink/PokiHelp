package app.pokihelp.feature.meta

import app.pokihelp.core.designsystem.Sprites
import app.pokihelp.core.designsystem.components.firstFitting
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.components.SpriteSlot
import app.pokihelp.core.designsystem.components.breakAfterHyphen
import app.pokihelp.core.designsystem.components.drawValueBar
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.feature.pro.PercentText

/** A share as a short block bar; [fraction] 0..1 of the bar's width (the list scales so its top entry fills it). */
@Composable
fun ShareBar(fraction: Double, modifier: Modifier = Modifier, width: Dp = 56.dp, height: Dp = 8.dp) {
    val c = MaterialTheme.colorScheme
    val v = MaterialTheme.pokiColors.value
    val t = MaterialTheme.pokiColors.track
    Canvas(modifier.width(width).height(height)) {
        val f = fraction.toFloat().coerceIn(0f, 1f)
        drawValueBar(f, f, v, v, t, c.outline)
    }
}

/** Display-only: "Mega Charizard Y" wraps before "Charizard", so the last letter never stands alone. */
internal fun glueShortTail(name: String): String {
    val i = name.lastIndexOf(' ')
    return if (i > 0 && name.length - i <= 2) name.replaceRange(i, i + 1, "\u00A0") else name
}

/** One option and its share: an optional sprite, the name (wraps by words), a bar and the percent. */
@Composable
fun ShareLineRow(label: String, p: Double, modifier: Modifier = Modifier, spriteId: String? = null, type: String? = null, scale: Double = 1.0) {
    Row(
        modifier.fillMaxWidth().heightIn(min = 32.dp).clearAndSetSemantics { contentDescription = "$label, ${app.pokihelp.feature.pro.percentText(p).replace("<", "under ")}" },
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        if (spriteId != null) SpriteSlot(spriteId, type ?: "normal", Sprites.inline, contentDescription = null)
        Text(breakAfterHyphen(label), Modifier.weight(1f), style = MaterialTheme.pokiType.body)
        ShareBar(if (scale > 0) p / scale else 0.0, width = 48.dp)
        PercentText(p, Modifier.widthIn(min = 52.dp))
    }
}

/** The first of [shorts] (longest first) whose width fits [roomPx], else the shortest, which then ends in an ellipsis. */
internal fun pickSource(shorts: List<String>, widthsPx: List<Int>, roomPx: Int): String = shorts.getOrElse(firstFitting(widthsPx, roomPx)) { shorts.last() }
