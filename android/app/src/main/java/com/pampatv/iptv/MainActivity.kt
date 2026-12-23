package com.pampatv.iptv

import android.os.Bundle
import android.view.KeyEvent
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.runtime.mutableStateOf
import com.pampatv.iptv.ui.PaMpATvHomeScreen
import com.pampatv.iptv.ui.PaMpATvTheme

class MainActivity : ComponentActivity() {
    private val lastRemoteAction = mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val app = application as PaMpATvApplication
        setContent {
            PaMpATvTheme {
                PaMpATvHomeScreen(
                    database = app.database,
                    deviceProfile = app.deviceProfile,
                    remoteAction = lastRemoteAction.value,
                    onConsumeRemoteAction = { lastRemoteAction.value = null }
                )
            }
        }
    }

    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean {
        when (keyCode) {
            KeyEvent.KEYCODE_CHANNEL_UP -> {
                lastRemoteAction.value = "CH_UP"
                return true
            }
            KeyEvent.KEYCODE_CHANNEL_DOWN -> {
                lastRemoteAction.value = "CH_DOWN"
                return true
            }
            KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE -> {
                lastRemoteAction.value = "TOGGLE_PLAY"
                return true
            }
            KeyEvent.KEYCODE_BOOKMARK, KeyEvent.KEYCODE_STAR -> {
                lastRemoteAction.value = "TOGGLE_FAVORITE"
                return true
            }
        }
        return super.onKeyDown(keyCode, event)
    }
}
