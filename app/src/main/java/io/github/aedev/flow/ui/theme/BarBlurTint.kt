package io.github.aedev.flow.ui.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color

/**
 * Liquid Glass tint overlay for Flow's top bars.
 * Kept much lighter than YouTube's old 75% frosted blur smear so real-time AGSL lensing shines through.
 */
val ColorScheme.topBarBlurTint: Color
    get() = background.copy(alpha = TOP_BAR_TINT_ALPHA)

/**
 * Liquid Glass tint overlay for Flow's floating & standard bottom bars.
 * Reduced from 81% solid frosted smear to a crisp adaptive glass veil so warped background light remains visible.
 */
fun bottomBarBlurTint(container: Color): Color = container.copy(alpha = BOTTOM_BAR_TINT_ALPHA)

private const val TOP_BAR_TINT_ALPHA = 0.24f
private const val BOTTOM_BAR_TINT_ALPHA = 0.22f
