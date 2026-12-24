package com.pampatv.player.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.border
import androidx.compose.foundation.focusable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.scale
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.unit.dp
import com.pampatv.player.ui.theme.PampaColors

fun Modifier.tvFocusBorder(
    reduceAnimations: Boolean = false,
    cornerRadiusDp: Int = 14
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        targetValue = if (focused && !reduceAnimations) 1.04f else 1f,
        label = "dpadScale"
    )
    this
        .scale(scale)
        .onFocusChanged { focused = it.isFocused }
        .border(
            border = if (focused) {
                BorderStroke(2.dp, PampaColors.NeonGreen)
            } else {
                BorderStroke(1.dp, PampaColors.BorderHairline)
            },
            shape = RoundedCornerShape(cornerRadiusDp.dp)
        )
        .focusable()
}
