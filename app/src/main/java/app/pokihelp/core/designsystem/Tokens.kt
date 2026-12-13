package app.pokihelp.core.designsystem

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.ui.unit.dp

object Spacing {
    val xs = 4.dp
    val sm = 8.dp
    val md = 12.dp
    val lg = 16.dp
    val xl = 24.dp
    val screen = 16.dp
}

object Motion {
    val standard = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    const val standardMs = 300
    val emphasizedDecelerate = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)
    const val emphasizedMs = 400
    const val countUpMs = 600

    fun <T> spriteSpring() = spring<T>(dampingRatio = 0.85f, stiffness = 400f)
    fun <T> chipSpring() = spring<T>(dampingRatio = 0.6f, stiffness = 1500f)
    fun <T> sheetSpring() = spring<T>(dampingRatio = 0.8f, stiffness = 380f)
}
