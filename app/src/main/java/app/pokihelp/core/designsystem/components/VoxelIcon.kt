package app.pokihelp.core.designsystem.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.Dp
import app.pokihelp.core.designsystem.Dense
import app.pokihelp.core.designsystem.art.PixelImage

/** A colourful voxel icon (24px art) at the largest whole-number scale that fits [size]. Decorative unless [contentDescription] is set. */
@Composable
fun VoxelIcon(icon: ImageVector, contentDescription: String?, modifier: Modifier = Modifier, size: Dp = Dense.voxel) =
    PixelImage(icon, artPx = 24, targetDp = size, contentDescription = contentDescription, modifier = modifier)
