package app.pokihelp.feature.drills

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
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
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.pokihelp.core.designsystem.LocalNarrowWindow
import app.pokihelp.core.designsystem.LocalWidthClass
import app.pokihelp.core.designsystem.PixelShapes
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing
import app.pokihelp.core.designsystem.WidthClass
import app.pokihelp.core.designsystem.art.PixelIcons
import app.pokihelp.core.designsystem.components.PixelCard
import app.pokihelp.core.designsystem.components.PixelIcon
import app.pokihelp.core.designsystem.components.PixelNumber
import app.pokihelp.core.designsystem.components.multiplierSpoken
import app.pokihelp.core.designsystem.components.segmentRowSizes
import app.pokihelp.core.designsystem.pokiType
import app.pokihelp.core.designsystem.pokiColors
import app.pokihelp.core.domain.QuizQuestion
import app.pokihelp.feature.dex.previewDetailData

private fun optionLabel(m: Double) = "×" + when (m) { 0.25 -> "¼"; 0.5 -> "½"; else -> m.toInt().toString() }

/** The daily quiz: one type question a day; after the answer, the right one and why. */
@Composable
fun QuizCard(quiz: QuizQuestion, answer: Double?, onAnswer: (Double) -> Unit, modifier: Modifier = Modifier) {
    PixelCard(modifier) {
            Text(
                buildAnnotatedString {
                    append("How effective is ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.attackType) }
                    append(" against ")
                    withStyle(SpanStyle(fontWeight = FontWeight.SemiBold)) { append(quiz.defender.name) }
                    append(" (${quiz.defender.types.joinToString("/")})?")
                },
                // One step smaller on narrow windows so the question stays within two lines.
                style = if (LocalNarrowWindow.current) MaterialTheme.pokiType.bodyLarge.copy(fontWeight = FontWeight.SemiBold) else MaterialTheme.typography.titleMedium,
            )
            // Balanced equal rows: 2 + 2 on Compact, one row on wider screens.
            val cols = if (LocalWidthClass.current == WidthClass.Compact) 2 else quiz.options.size
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
              var next = 0
              segmentRowSizes(quiz.options.size, cols).forEach { n ->
                val rowOptions = quiz.options.subList(next, next + n); next += n
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                rowOptions.forEach { o ->
                    val correct = answer != null && o == quiz.answer
                    val wrong = answer == o && o != quiz.answer
                    val container = when {
                        correct -> MaterialTheme.pokiColors.successContainer
                        wrong -> MaterialTheme.colorScheme.errorContainer
                        else -> MaterialTheme.colorScheme.surface
                    }
                    Surface(
                        onClick = { onAnswer(o) }, enabled = answer == null,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).semantics {
                            if (correct) stateDescription = "Correct answer" else if (wrong) stateDescription = "Your answer, not quite"
                        },
                        shape = PixelShapes.c4, color = container,
                        contentColor = if (correct) MaterialTheme.pokiColors.onSuccessContainer else MaterialTheme.colorScheme.onSurface,
                        border = BorderStroke(if (correct) 2.dp else 1.dp, if (correct) MaterialTheme.pokiColors.success else MaterialTheme.colorScheme.outline),
                    ) {
                        Row(Modifier.padding(horizontal = Spacing.xs), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                            if (correct) PixelIcon(PixelIcons.check, null)
                            if (wrong) PixelIcon(PixelIcons.cross, null)
                            PixelNumber(
                                optionLabel(o), LocalContentColor.current, Modifier.padding(start = if (correct || wrong) 2.dp else 0.dp),
                                style = MaterialTheme.typography.labelLarge, contentDescription = multiplierSpoken(o),
                            )
                        }
                    }
                }
                }
              }
            }
            if (answer != null) {
                val ok = answer == quiz.answer
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    PixelIcon(if (ok) PixelIcons.check else PixelIcons.cross, null)
                    Text(if (ok) "Correct" else "Not quite", style = MaterialTheme.typography.titleMedium)
                }
                Text(quiz.explanation, style = MaterialTheme.typography.bodyMedium)
            }
    }
}

private val previewQuiz = QuizQuestion(
    "Water", previewDetailData.speciesById.getValue("garchomp"), 1.0, listOf(0.0, 0.25, 0.5, 1.0, 2.0, 4.0),
    "Water is 2× against Ground, and ½× against Dragon, so 1× total.",
)
@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun QuizOpenNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { QuizCard(previewQuiz, null, {}) } }
@Preview(showBackground = true, widthDp = 411, backgroundColor = 0xFF121430) @Composable private fun QuizAnsweredDark() =
    PokiHelpTheme(darkTheme = true) { Surface { QuizCard(previewQuiz, 4.0, {}) } }
