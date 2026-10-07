package com.yashlok.ytbyyashlok.ui.components

import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.CornerBasedShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeEffect
import dev.chrisbanes.haze.materials.ExperimentalHazeMaterialsApi
import dev.chrisbanes.haze.materials.HazeMaterials

/**
 * A constrained liquid-glass material for the floating player/navigation surfaces.
 * It remains disabled by default and falls back to a normal Material 3 surface below API 31.
 */
@OptIn(ExperimentalHazeMaterialsApi::class)
@Composable
fun Modifier.liquidGlass(
    state: HazeState,
    shape: CornerBasedShape,
    enabled: Boolean,
): Modifier {
    val supported = enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val surface = MaterialTheme.colorScheme.surface
    val edge = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.65f)
    return clip(shape)
        .then(
            if (supported) {
                Modifier.hazeEffect(state, HazeMaterials.thin(surface))
                    .background(surface.copy(alpha = 0.34f), shape)
            } else {
                Modifier.background(surface, shape)
            },
        )
        .border(width = 0.5.dp, color = edge, shape = shape)
}
