package com.yashlok.ytbyyashlok.ui.screens.player.components

import androidx.compose.ui.hapticfeedback.HapticFeedback
import androidx.compose.ui.hapticfeedback.HapticFeedbackType

internal fun HapticFeedback.playerTick() = performHapticFeedback(HapticFeedbackType.TextHandleMove)

internal fun HapticFeedback.playerPress() = performHapticFeedback(HapticFeedbackType.LongPress)
