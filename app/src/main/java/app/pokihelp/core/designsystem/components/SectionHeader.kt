package app.pokihelp.core.designsystem.components

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import app.pokihelp.core.designsystem.PokiHelpTheme
import app.pokihelp.core.designsystem.Spacing

/** Screen section header: Silkscreen 16 (the chrome style, clamped at 1.15x), a TalkBack heading, Spacing.sm below. Wraps at words, never truncates. */
@Composable
fun SectionHeader(text: String, modifier: Modifier = Modifier) =
    PixelText(text, modifier.semantics { heading() }.padding(bottom = Spacing.sm), maxLines = Int.MAX_VALUE)

@Preview(showBackground = true, widthDp = 320, fontScale = 1.3f) @Composable private fun SectionHeaderNarrow() =
    PokiHelpTheme(darkTheme = false) { Surface { SectionHeader("Recent & favourites") } }
@Preview(showBackground = true, backgroundColor = 0xFF121430) @Composable private fun SectionHeaderDark() =
    PokiHelpTheme(darkTheme = true) { Surface { SectionHeader("My teams") } }
