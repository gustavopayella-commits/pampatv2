package com.pampatv.iptv.player

import android.content.Context
import android.net.Uri
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer

enum class BufferProfile(
    val minBufferMs: Int,
    val maxBufferMs: Int,
    val playbackMs: Int,
    val rebufferMs: Int,
    val maxRetries: Int
) {
    FAST(4_000, 12_000, 1_500, 2_500, 2),
    BALANCED(10_000, 30_000, 2_500, 5_000, 4),
    STABLE(24_000, 60_000, 4_000, 8_000, 7)
}

enum class EngineType { AUTO, MEDIA3, LIBVLC }

/**
 * Hybrid Universal IPTV Playback Engine:
 * Uses AndroidX Media3 ExoPlayer as primary engine and seamlessly falls back to LibVLC
 * when unsupported codecs (AC3/EAC3/DTS/MKV) or stream errors occur.
 */
class HybridPlayerEngine(
    private val context: Context,
    private val profile: BufferProfile = BufferProfile.BALANCED,
    private val lowRamMode: Boolean = false
) {
    var activeEngine: EngineType = EngineType.MEDIA3
        private set

    var exoPlayer: ExoPlayer? = null
        private set

    private var libVlc: LibVLC? = null
    var vlcPlayer: VlcMediaPlayer? = null
        private set

    private var currentUrl: String? = null
    private var retriesUsed = 0

    fun play(
        url: String,
        preferred: EngineType = EngineType.AUTO,
        onStatus: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        currentUrl = url
        retriesUsed = 0

        val useVlcFirst = preferred == EngineType.LIBVLC ||
            (preferred == EngineType.AUTO && (url.endsWith(".mkv", true) || url.startsWith("rtsp://", true)))

        if (useVlcFirst) {
            startLibVlc(url, onStatus, onError)
        } else {
            startMedia3(url, preferred == EngineType.AUTO, onStatus, onError)
        }
    }

    private fun startMedia3(
        url: String,
        allowFallback: Boolean,
        onStatus: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        releaseVlc()
        activeEngine = EngineType.MEDIA3
        onStatus("Conectando con Media3 ExoPlayer...")

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(
                if (lowRamMode) profile.minBufferMs.coerceAtMost(8_000) else profile.minBufferMs,
                if (lowRamMode) profile.maxBufferMs.coerceAtMost(20_000) else profile.maxBufferMs,
                profile.playbackMs,
                profile.rebufferMs
            )
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val trackSelector = DefaultTrackSelector(context)
        val player = exoPlayer ?: ExoPlayer.Builder(context)
            .setLoadControl(loadControl)
            .setTrackSelector(trackSelector)
            .build()
            .also { exoPlayer = it }

        player.clearMediaItems()
        player.setMediaItem(MediaItem.fromUri(url))
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(state: Int) {
                when (state) {
                    Player.STATE_BUFFERING -> onStatus("Almacenando búfer...")
                    Player.STATE_READY -> {
                        retriesUsed = 0
                        onStatus("Reproduciendo (Media3)")
                    }
                    else -> Unit
                }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (retriesUsed < profile.maxRetries) {
                    retriesUsed++
                    onStatus("Reintentando conexión ($retriesUsed/${profile.maxRetries})...")
                    player.prepare()
                    player.play()
                } else if (allowFallback) {
                    onStatus("Cambiando automáticamente a LibVLC...")
                    startLibVlc(url, onStatus, onError)
                } else {
                    onError("Error Media3: ${error.errorCodeName}")
                }
            }
        })
        player.prepare()
        player.playWhenReady = true
    }

    private fun startLibVlc(
        url: String,
        onStatus: (String) -> Unit,
        onError: (String) -> Unit
    ) {
        releaseExo()
        activeEngine = EngineType.LIBVLC
        onStatus("Conectando con LibVLC (Fallback Universal)...")

        val options = arrayListOf(
            "--network-caching=${profile.minBufferMs}",
            "--live-caching=${profile.playbackMs}",
            "--clock-jitter=0",
            "--clock-synchro=0",
            if (lowRamMode) "--avcodec-hw=none" else "--avcodec-hw=any"
        )
        val vlc = libVlc ?: LibVLC(context, options).also { libVlc = it }
        val player = vlcPlayer ?: VlcMediaPlayer(vlc).also { vlcPlayer = it }

        try {
            val media = Media(vlc, Uri.parse(url))
            media.setHWDecoderEnabled(!lowRamMode, false)
            media.addOption(":network-caching=${profile.minBufferMs}")
            player.media = media
            media.release()
            player.play()
            onStatus("Reproduciendo (LibVLC)")
        } catch (ex: Exception) {
            onError("Error LibVLC: ${ex.message ?: "desconocido"}")
        }
    }

    fun reconnect(onStatus: (String) -> Unit, onError: (String) -> Unit) {
        val url = currentUrl ?: return
        play(url, EngineType.AUTO, onStatus, onError)
    }

    private fun releaseExo() {
        exoPlayer?.release()
        exoPlayer = null
    }

    private fun releaseVlc() {
        vlcPlayer?.stop()
        vlcPlayer?.release()
        vlcPlayer = null
        libVlc?.release()
        libVlc = null
    }

    fun release() {
        releaseExo()
        releaseVlc()
    }
}
