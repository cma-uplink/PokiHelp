package app.pokihelp.core.designsystem.components

/** Display-only: lets a name wrap after each hyphen and never before it. Keep the plain name in semantics and data. */
fun breakAfterHyphen(name: String): String = name.replace("-", "\u2060-\u200B")
