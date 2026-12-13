package app.pokihelp.core.designsystem

import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import app.pokihelp.R

@OptIn(ExperimentalTextApi::class)
private fun variable(res: Int, w: Int) =
    Font(res, weight = FontWeight(w), variationSettings = FontVariation.Settings(FontVariation.weight(w)))

val FlexFamily = FontFamily(listOf(600, 650, 700).map { variable(R.font.roboto_flex, it) })
val MonoFamily = FontFamily(listOf(400, 500, 600).map { variable(R.font.roboto_mono, it) })

val PokiTypography = Typography(
    displaySmall = TextStyle(fontSize = 36.sp, lineHeight = 44.sp),
    headlineMedium = TextStyle(fontFamily = FlexFamily, fontWeight = FontWeight(600), fontSize = 28.sp, lineHeight = 36.sp),
    headlineSmall = TextStyle(fontSize = 24.sp, lineHeight = 32.sp),
    titleLarge = TextStyle(fontFamily = FlexFamily, fontWeight = FontWeight(650), fontSize = 22.sp, lineHeight = 28.sp),
    titleMedium = TextStyle(fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 24.sp),
    bodyLarge = TextStyle(fontSize = 16.sp, lineHeight = 24.sp),
    bodyMedium = TextStyle(fontSize = 14.sp, lineHeight = 20.sp),
    labelLarge = TextStyle(fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp),
    labelMedium = TextStyle(fontWeight = FontWeight(600), fontSize = 12.sp, lineHeight = 16.sp),
)

/** Tabular figures for stats and numbers. */
// Roboto Mono gave the "." a full cell ("63 . 8%"); Flex with tabular figures keeps digits aligned and the point tight.
val NumberStyle = TextStyle(fontFamily = FlexFamily, fontFeatureSettings = "tnum")
