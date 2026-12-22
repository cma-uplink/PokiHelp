package app.pokihelp.feature.home

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color

/** The hero card's edge when there is no grade yet (loading) and on the All teams page: the quiet card edge, no grade colour. */
@Composable
internal fun noGradeBand(): Color = MaterialTheme.colorScheme.outlineVariant
