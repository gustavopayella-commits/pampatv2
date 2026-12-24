package com.pampatv.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.pampatv.player.ui.theme.PampaColors

fun Modifier.tvFocusBorder(
    reduceAnimations: Boolean = false,
    cornerRadiusDp: Int = 14,
    focusedBorderColor: Color = PampaColors.NeonGreen,
    highlightBackground: Boolean = false
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reduceAnimations) 1.035f else 1f,
        label = "dpadScale"
    )
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    this
        .scale(scale)
        .onFocusChanged { focused = it.isFocused }
        .then(
            if (focused && highlightBackground) {
                Modifier.background(focusedBorderColor.copy(alpha = 0.12f), shape)
            } else {
                Modifier
            }
        )
        .border(
            border = if (focused) {
                BorderStroke(2.5.dp, focusedBorderColor)
            } else {
                BorderStroke(1.dp, PampaColors.BorderHairline)
            },
            shape = shape
        )
}
