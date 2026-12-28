package com.pampatv.player.ui.components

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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.pampatv.player.ui.theme.PampaColors

fun Modifier.tvFocusBorder(
    reduceAnimations: Boolean = false,
    cornerRadiusDp: Int = 14,
    focusedBorderColor: Color = PampaColors.NeonGreen,
    highlightBackground: Boolean = false,
    trackChildrenFocus: Boolean = false
): Modifier = composed {
    var focused by remember { mutableStateOf(false) }
    val shape = RoundedCornerShape(cornerRadiusDp.dp)
    this
        .zIndex(if (focused) 1f else 0f)
        .onFocusChanged { focused = if (trackChildrenFocus) it.hasFocus else it.isFocused }
        .then(
            if (focused && highlightBackground) {
                Modifier.background(focusedBorderColor.copy(alpha = 0.14f), shape)
            } else {
                Modifier
            }
        )
        .border(
            border = if (focused) {
                BorderStroke(3.dp, focusedBorderColor)
            } else {
                BorderStroke(1.dp, PampaColors.BorderHairline)
            },
            shape = shape
        )
}
