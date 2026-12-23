package app.pokihelp.feature.drills

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.art.TypeIcon
import app.pokihelp.core.designsystem.components.CardKind
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.PixelSurface
import app.pokihelp.core.designsystem.components.PixelText
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.segmentRowSizes
import app.pokihelp.core.designsystem.eyebrowNow
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.feature.dex.previewDetailData

private fun optionLabel(m: Double) = "×" + when (m) { 0.25 -> "¼"; 0.5 -> "½"; else -> m.toInt().toString() }

/** One word pair for every right or wrong answer in Drills and the daily quiz (Q118). */
const val RIGHT_WORD = "Right"
const val WRONG_WORD = "Wrong"

internal fun answerWord(right: Boolean): String = if (right) RIGHT_WORD else WRONG_WORD

/** A tile answers only until the first answer; after it the tile is plain: not clickable, not announced as a button. */
internal fun answerTileClickable(answer: Double?): Boolean = answer == null

/** Answer columns: 2 on Compact windows (2 × 2 for a single type, 2 × 3 for a dual type), else one row of [count]. */
internal fun quizColumns(count: Int, compact: Boolean): Int = if (compact) 2 else count

/** The daily quiz: one type question a day, with its streak; after the answer, the right one and why. */
@Composable
fun QuizCard(quiz: QuizQuestion, answer: Double?, onAnswer: (Double) -> Unit, modifier: Modifier = Modifier, streak: Int = 0) {
    val t = MaterialTheme.pokiType
    PixelCard(
        modifier, kind = CardKind.Hero, band = MaterialTheme.pokiColors.value,
        contentPadding = PaddingValues(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 14.dp), contentGap = 10.dp,
    ) {
        Row(Modifier.fillMaxWidth().heightIn(min = 32.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
            "Daily quiz".uppercase().let { caps ->
                PixelText(caps, Modifier.weight(1f, fill = false).semantics { heading() }, style = t.eyebrowNow(caps), color = MaterialTheme.colorScheme.onSurfaceVariant, spokenText = "Daily quiz")
            }
            if (streak > 0) Text("$streak-day streak", style = t.body, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            TypeIcon(quiz.attackType, size = 32.dp)
            Text(
                buildAnnotatedString {
                    append("How effective is ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.attackType) }
                    append(" against ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.defender.name) }
                    append(" (${quiz.defender.types.joinToString("/")})?")
                },
                Modifier.weight(1f), style = t.cardTitle,
            )
        }
        // Balanced equal rows: 2 + 2 or 2 + 2 + 2 on Compact, one row on wider screens.
        val cols = quizColumns(quiz.options.size, LocalWidthClass.current == WidthClass.Compact)
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            var next = 0
            segmentRowSizes(quiz.options.size, cols).forEach { n ->
                val rowOptions = quiz.options.subList(next, next + n); next += n
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    rowOptions.forEach { o ->
                        val correct = answer != null && o == quiz.answer
                        val wrong = answer == o && o != quiz.answer
                        AnswerTile(o, correct, wrong, Modifier.weight(1f), if (answerTileClickable(answer)) ({ onAnswer(o) }) else null)
                    }
                }
            }
        }
        if (answer != null) {
            val ok = answer == quiz.answer
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                PixelIcon(if (ok) PixelIcons.check else PixelIcons.cross, null)
                Text(answerWord(ok), style = t.cardTitle)
            }
            Text(quiz.explanation, style = t.body)
        }
    }
}

/** A c4 slab answer; after the answer the right one has a 2dp success edge and a tick, a wrong pick a 2dp error edge and a cross. Fills stay quiet. */
@Composable
private fun AnswerTile(option: Double, correct: Boolean, wrong: Boolean, modifier: Modifier, onClick: (() -> Unit)?) {
    val edge = if (correct) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.error
    PixelSurface(
        modifier.semantics {
            if (correct) stateDescription = "Right answer" else if (wrong) stateDescription = "Your answer, wrong"
        },
        shape = PixelShapes.c4, color = MaterialTheme.pokiColors.raisedFill, shadow = 2.dp, onClick = onClick, role = if (onClick != null) Role.Button else null, tileHeight = 56.dp,
    ) {
        if (correct || wrong) Box(Modifier.matchParentSize().border(2.dp, edge, PixelShapes.c4))
        Row(Modifier.align(Alignment.Center).padding(horizontal = Spacing.xs), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
            if (correct) PixelIcon(PixelIcons.check, null, tint = edge)
            if (wrong) PixelIcon(PixelIcons.cross, null, tint = edge)
            PixelNumber(
                optionLabel(option), LocalContentColor.current, Modifier.padding(start = if (correct || wrong) 4.dp else 0.dp),
                style = MaterialTheme.pokiType.numberMid, contentDescription = multiplierSpoken(option),
            )
        }
    }
}

private val previewQuiz = QuizQuestion(
    "Water", previewDetailData.speciesById.getValue("garchomp"), 1.0, listOf(0.0, 0.25, 0.5, 1.0, 2.0, 4.0),
    "Water is 2× against Ground, and ½× against Dragon, so 1× total.",
)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun QuizOpenNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { QuizCard(previewQuiz, null, {}, streak = 3) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun QuizAnsweredDark() =
    PokiHelpTheme(darkTheme = true) { Surface { QuizCard(previewQuiz, 4.0, {}) } }
