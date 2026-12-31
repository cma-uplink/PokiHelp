package app.pokihelp.feature.teams.brainui

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.paneTitle
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.components.PixelButton
import app.pokihelp.core.designsystem.components.PixelDialog
import app.pokihelp.core.designsystem.pokiType

/** A battle word and what it means in one or two plain sentences. [forms]: every way the app writes it. */
data class Term(val name: String, val meaning: String, val forms: List<String> = listOf(name))

/** The one list of words that can be tapped in the app's own sentences. */
val TERMS = listOf(
    Term("Tailwind", "A move that doubles the Speed of your whole side for four turns."),
    Term("Trick Room", "A move that turns the order around for five turns: the slower Pokémon goes first. Moves with priority still go before all others."),
    Term("OHKO", "One-hit knock-out: a single hit takes all the HP.", listOf("OHKO", "OHKOs")),
    Term("2HKO", "Two-hit knock-out: it takes two hits to bring the target down.", listOf("2HKO", "2HKOs")),
    Term("Priority", "A move with priority goes before moves without it, however slow its user is. Fake Out and Sucker Punch have it.", listOf("priority", "Priority")),
    Term("Fake Out", "Goes first and makes the target miss its turn, but only works on the user's first turn in battle."),
    Term("Intimidate", "An ability that lowers the Attack of both foes when its holder comes in. Physical attackers then hit less hard."),
    Term("Spread move", "A move that hits more than one target. When it hits two or more, each takes three quarters of the damage.", listOf("spread move", "spread moves", "Spread move", "Spread moves")),
    Term("Same-type attack", "An attack of one of the user's own types. It does half as much damage again.", listOf("same-type attack", "same-type attacks", "STAB")),
    Term("Redirection", "Moves such as Follow Me and Rage Powder pull the foes' single-target attacks onto their user, so the partner is safe.", listOf("Redirection", "redirection", "Follow Me", "Rage Powder")),
    Term("Hyper Offense", "A team of fast, strong attackers that tries to win before the foes can set anything up."),
    Term("Balance", "A team with a mix of attackers and sturdy Pokémon that can play fast or slow."),
    Term("One against one", "Both Pokémon alone on the field, hitting each other until one falls. In a real battle partners change it.", listOf("one against one")),
)

private val byForm: Map<String, Term> = TERMS.flatMap { t -> t.forms.map { it to t } }.toMap()
private val anyForm = Regex(byForm.keys.sortedByDescending { it.length }.joinToString("|", "(?<![\\p{L}\\d-])(?:", ")(?![\\p{L}\\d-])") { Regex.escape(it) })

/** Where [text] has a word of [TERMS]: the first time each one stands there. */
fun termsIn(text: String): List<Pair<IntRange, Term>> = anyForm.findAll(text).map { it.range to byForm.getValue(it.value) }.distinctBy { it.second }.toList()

/** [text] with its battle words underlined; a tap on one says what it means. For sentences only, never inside something that is tapped as a whole. */
@Composable
fun TermText(text: String, modifier: Modifier = Modifier, style: TextStyle = MaterialTheme.pokiType.body, color: Color = LocalContentColor.current) {
    val found = remember(text) { termsIn(text) }
    if (found.isEmpty()) { Text(text, modifier, style = style, color = color); return }
    var open by rememberSaveable(text) { mutableStateOf<String?>(null) }
    val line = remember(text) {
        val look = TextLinkStyles(SpanStyle(textDecoration = TextDecoration.Underline))
        buildAnnotatedString {
            var at = 0
            found.forEach { (range, term) ->
                append(text, at, range.first)
                withLink(LinkAnnotation.Clickable(term.name, look) { open = term.name }) { append(text, range.first, range.last + 1) }
                at = range.last + 1
            }
            append(text, at, text.length)
        }
    }
    Text(line, modifier, style = style, color = color)
    TERMS.firstOrNull { it.name == open }?.let { t -> TermDialog(t) { open = null } }
}

@Composable
private fun TermDialog(term: Term, onClose: () -> Unit) = PixelDialog(onClose, Modifier.semantics { paneTitle = term.name }) { TermBody(term, onClose) }

/** The pop-up's content, without the window, for screenshots. */
@Composable
internal fun TermBody(term: Term, onClose: () -> Unit) {
    Text(term.name, Modifier.semantics { heading() }, style = MaterialTheme.pokiType.title)
    Text(term.meaning, Modifier.padding(top = 8.dp, bottom = 16.dp), style = MaterialTheme.pokiType.body)
    PixelButton("Got it", onClose, Modifier.fillMaxWidth())
}
