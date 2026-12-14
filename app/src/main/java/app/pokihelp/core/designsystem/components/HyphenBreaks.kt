package app.pokihelp.core.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/** Display-only: lets a name wrap after each hyphen and never before it. Keep the plain name in semantics and data. */
fun breakAfterHyphen(name: String): String = name.replace("-", "\u2060-\u200B")

/** Semantics text is the real name, never the joiner-laden display string. */
fun Modifier.realName(name: String): Modifier = clearAndSetSemantics { text = AnnotatedString(name) }

/** Index of the first (biggest) width that fits [availablePx], or -1 when none does. */
internal fun firstFitting(widthsPx: List<Int>, availablePx: Int): Int = widthsPx.indexOfFirst { it <= availablePx }

/** Where a name goes: beside its neighbour, or full width below it when no style fits beside. */
internal data class NamePlacement(val below: Boolean, val styleIndex: Int)

/**
 * Widths are the widest single word per style, biggest style first. The biggest style that fits beside wins;
 * otherwise the name drops below and the biggest style that fits the full width wins (the smallest if none does).
 */
internal fun pickNamePlacement(widestWordPx: List<Int>, besidePx: Int, belowPx: Int): NamePlacement {
    val beside = firstFitting(widestWordPx, besidePx)
    if (beside >= 0) return NamePlacement(false, beside)
    val below = firstFitting(widestWordPx, belowPx)
    return NamePlacement(true, if (below >= 0) below else widestWordPx.lastIndex.coerceAtLeast(0))
}

/** The unbreakable pieces of a name as drawn: split at spaces and after each hyphen, the hyphen staying with the word before it. */
internal fun nameWords(name: String): List<String> = name.split(Regex("(?<=-)|\\s+")).filter { it.isNotEmpty() }.ifEmpty { listOf("") }
