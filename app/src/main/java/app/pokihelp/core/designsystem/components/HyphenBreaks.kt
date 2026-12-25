package app.pokihelp.core.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

private const val MIN_TAIL = 3
private val HYPHEN = Regex("-")
private val NAME_WORD_SPLIT = Regex("(?<=-)|\\s+")

/**
 * True when [tail] is a final segment too short to stand alone on a line ("Z" in "Garchomp-Mega-Z"). A gender letter is not: at 2x
 * text "Basculegion-M" is wider than a 360 dp row, so "M" may wrap alone rather than the name break mid-word.
 */
private fun isShortTail(tail: String) = tail.length < MIN_TAIL && tail.none { it == '-' || it.isWhitespace() } && tail !in GENDER_TAILS

private val GENDER_TAILS = setOf("M", "F")

/**
 * Display-only: lets a name wrap after each hyphen and never before it, except that a final segment under 3 characters
 * stays glued to the segment before it ("Garchomp-" / "Mega-Z"). Keep the plain name in semantics and data.
 */
fun breakAfterHyphen(name: String): String =
    HYPHEN.replace(name) { m -> if (isShortTail(name.substring(m.range.last + 1))) "\u2060-\u2060" else "\u2060-\u200B" }

private val PARENS = Regex("\\([^)]*\\)")

/** Display-only: spaces inside "(…)" become no-break spaces, so a parenthetical wraps as one piece ("Adamant" / "(+Atk −SpA)"). */
fun keepParensTogether(text: String): String = PARENS.replace(text) { it.value.replace(' ', '\u00A0') }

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
internal fun nameWords(name: String): List<String> {
    val words = name.split(NAME_WORD_SPLIT).filter { it.isNotEmpty() }.ifEmpty { listOf("") }
    // Same rule as breakAfterHyphen: a short final segment is glued to the hyphenated word before it.
    if (words.size >= 2 && isShortTail(words.last()) && words[words.size - 2].endsWith("-"))
        return words.dropLast(2) + (words[words.size - 2] + words.last())
    return words
}
