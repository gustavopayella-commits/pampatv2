package com.pampatv.player.ui.components

import android.view.KeyEvent
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.clickable
import androidx.compose.foundation.focusable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.TextFieldColors
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.unit.dp
import com.pampatv.player.ui.theme.PampaColors
import kotlinx.coroutines.delay

/**
 * TV Box–friendly OutlinedTextField that stays non-editable while navigating with D-pad arrows
 * so the on-screen keyboard does NOT pop up until the user presses OK/Enter (or taps it).
 */
@Composable
fun TvOutlinedTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    label: (@Composable () -> Unit)? = null,
    placeholder: (@Composable () -> Unit)? = null,
    leadingIcon: (@Composable () -> Unit)? = null,
    singleLine: Boolean = true,
    shape: Shape = RoundedCornerShape(10.dp),
    colors: TextFieldColors = OutlinedTextFieldDefaults.colors(
        focusedBorderColor = PampaColors.ElectricBlue,
        unfocusedBorderColor = PampaColors.BorderHairline,
        focusedContainerColor = PampaColors.SurfaceDark,
        unfocusedContainerColor = PampaColors.SurfaceDark,
        focusedTextColor = PampaColors.TextPrimary,
        unfocusedTextColor = PampaColors.TextPrimary,
        cursorColor = PampaColors.NeonGreen
    ),
    visualTransformation: VisualTransformation = VisualTransformation.None,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    cornerRadiusDp: Int = 10
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val outerFocusRequester = remember { FocusRequester() }
    val inputFocusRequester = remember { FocusRequester() }
    var isEditing by remember { mutableStateOf(false) }
    var wasInputFocused by remember { mutableStateOf(false) }
    var pendingActivateOnUp by remember { mutableStateOf(false) }
    var pendingRefocusOuter by remember { mutableStateOf(false) }
    val noRipple = remember { MutableInteractionSource() }

    val deactivateEditing: (Boolean) -> Unit = { refocusOuter ->
        isEditing = false
        wasInputFocused = false
        pendingActivateOnUp = false
        pendingRefocusOuter = refocusOuter
        keyboardController?.hide()
    }

    LaunchedEffect(isEditing, pendingRefocusOuter) {
        if (isEditing) {
            // Brief frame pause ensures Android attaches IME only after the field is focusable
            delay(35L)
            runCatching { inputFocusRequester.requestFocus() }
            keyboardController?.show()
        } else if (pendingRefocusOuter) {
            pendingRefocusOuter = false
            delay(20L)
            runCatching { outerFocusRequester.requestFocus() }
        }
    }

    BackHandler(enabled = isEditing) {
        deactivateEditing(true)
    }

    val wrappedActions = remember(keyboardActions) {
        KeyboardActions(
            onDone = {
                val cb = keyboardActions.onDone
                deactivateEditing(cb == null)
                cb?.invoke(this)
            },
            onGo = {
                val cb = keyboardActions.onGo
                deactivateEditing(cb == null)
                cb?.invoke(this)
            },
            onSearch = {
                val cb = keyboardActions.onSearch
                deactivateEditing(cb == null)
                cb?.invoke(this)
            },
            onSend = {
                val cb = keyboardActions.onSend
                deactivateEditing(cb == null)
                cb?.invoke(this)
            },
            onNext = {
                val cb = keyboardActions.onNext
                deactivateEditing(false)
                cb?.invoke(this)
            },
            onPrevious = {
                val cb = keyboardActions.onPrevious
                deactivateEditing(false)
                cb?.invoke(this)
            }
        )
    }

    Box(
        modifier = modifier
            .focusRequester(outerFocusRequester)
            .onPreviewKeyEvent { keyEvent ->
                if (!isEditing) {
                    val code = keyEvent.nativeKeyEvent.keyCode
                    val isOkKey = code == KeyEvent.KEYCODE_DPAD_CENTER ||
                        code == KeyEvent.KEYCODE_ENTER ||
                        code == KeyEvent.KEYCODE_NUMPAD_ENTER ||
                        code == KeyEvent.KEYCODE_SPACE
                    if (isOkKey) {
                        when (keyEvent.nativeKeyEvent.action) {
                            KeyEvent.ACTION_DOWN -> {
                                pendingActivateOnUp = true
                                true
                            }
                            KeyEvent.ACTION_UP -> {
                                if (pendingActivateOnUp) {
                                    pendingActivateOnUp = false
                                    isEditing = true
                                }
                                true
                            }
                            else -> false
                        }
                    } else {
                        false
                    }
                } else {
                    false
                }
            }
            .then(
                if (!isEditing) {
                    Modifier
                        .tvFocusBorder(
                            cornerRadiusDp = cornerRadiusDp,
                            focusedBorderColor = PampaColors.ElectricBlue
                        )
                        .focusable()
                } else {
                    Modifier
                }
            )
    ) {
        OutlinedTextField(
            value = value,
            onValueChange = onValueChange,
            readOnly = !isEditing,
            label = label,
            placeholder = placeholder,
            leadingIcon = leadingIcon,
            singleLine = singleLine,
            shape = shape,
            colors = colors,
            visualTransformation = visualTransformation,
            keyboardOptions = keyboardOptions,
            keyboardActions = wrappedActions,
            modifier = Modifier
                .fillMaxWidth()
                .focusRequester(inputFocusRequester)
                .focusProperties { canFocus = isEditing }
                .onFocusChanged { state ->
                    if (isEditing) {
                        if (state.isFocused) {
                            wasInputFocused = true
                        } else if (wasInputFocused) {
                            deactivateEditing(false)
                        }
                    }
                }
        )

        if (!isEditing) {
            // Intercept touch taps on mobile/tablet while keeping D-pad focus on the outer Box
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .clickable(
                        interactionSource = noRipple,
                        indication = null
                    ) {
                        isEditing = true
                    }
            )
        }
    }
}
