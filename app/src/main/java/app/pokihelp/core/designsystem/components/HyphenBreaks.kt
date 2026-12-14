package app.pokihelp.core.designsystem.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString

/** Display-only: lets a name wrap after each hyphen and never before it. Keep the plain name in semantics and data. */
fun breakAfterHyphen(name: String): String = name.replace("-", "\u2060-\u200B")

/** Semantics text is the real name, never the joiner-laden display string. */
fun Modifier.realName(name: String): Modifier = clearAndSetSemantics { text = AnnotatedString(name) }
