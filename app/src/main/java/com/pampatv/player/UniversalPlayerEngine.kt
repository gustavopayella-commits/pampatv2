package com.pampatv.player.player

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.pampatv.player.data.remote.BufferProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import java.util.concurrent.TimeUnit

enum class ActiveEngine { MEDIA3, LIBVLC }

data class PlayerTelemetry(
    val activeEngine: ActiveEngine = ActiveEngine.MEDIA3,
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = false,
    val resolution: String = "Auto",
    val errorMessage: String? = null,
    val failoverTriggered: Boolean = false,
    val retryCount: Int = 0,
    val sessionId: Long = 0L,
    val isDeadStream: Boolean = false
)

/**
 * Hybrid Universal Player combining AndroidX Media3 ExoPlayer (primary) with LibVLC (fallback).
 * Supports automatic failover, manual engine switching, adaptive LoadControl buffers, and
 * hardware/software decoder selection.
 */
class UniversalPlayerEngine(private val context: Context) {
    private val _telemetry = MutableStateFlow(PlayerTelemetry())
    val telemetry: StateFlow<PlayerTelemetry> = _telemetry.asStateFlow()

    private var currentUrl: String = ""
    private var currentUserAgent: String? = null
    private var currentBuffer: BufferProfile? = null
    private var autoFailover: Boolean = true
    private var hardwareDecode: Boolean = true
    private var sessionCounter: Long = 0L
    private val sharedConnectionPool = ConnectionPool(4, 30, TimeUnit.SECONDS)

    var exoPlayer: ExoPlayer? = null
        private set
    var libVlc: LibVLC? = null
        private set
    var vlcPlayer: VlcMediaPlayer? = null
        private set

    @OptIn(UnstableApi::class)
    fun play(
        url: String,
        buffer: BufferProfile,
        preferredEngine: ActiveEngine = ActiveEngine.MEDIA3,
        allowFailover: Boolean = true,
        useHardwareDecode: Boolean = true,
        userAgent: String? = null
    ) {
        currentUrl = url
        currentBuffer = buffer
        currentUserAgent = userAgent
        autoFailover = allowFailover
        hardwareDecode = useHardwareDecode

        release()
        val nextSession = ++sessionCounter
        if (preferredEngine == ActiveEngine.MEDIA3) {
            startMedia3(url, buffer, useHardwareDecode, userAgent)
        } else {
            startLibVlc(url, buffer, useHardwareDecode)
        }
        _telemetry.value = PlayerTelemetry(
            activeEngine = preferredEngine,
            isBuffering = true,
            errorMessage = null,
            sessionId = nextSession
        )
    }

    @OptIn(UnstableApi::class)
    private fun startMedia3(url: String, buffer: BufferProfile, hwDecode: Boolean, userAgent: String?) {
        val isTsStream = url.contains(".ts", ignoreCase = true) ||
            url.contains("output=ts", ignoreCase = true) ||
            url.contains("mpegts", ignoreCase = true)
        val readTimeoutSec = if (isTsStream) maxOf(buffer.timeoutSec, 20) else buffer.timeoutSec
        val okHttp = OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .connectTimeout(buffer.timeoutSec.toLong(), TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec.toLong(), TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()

        val dataSourceFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent(userAgent ?: "VLC/3.0.20 LibVLC/3.0.20")
            .setDefaultRequestProperties(
                mapOf(
                    "Accept" to "*/*",
                    "Accept-Encoding" to "identity",
                    "Connection" to "keep-alive"
                )
            )

        val safeMin = buffer.minBufferMs.coerceIn(1000, 30000)
        val safeMax = maxOf(buffer.maxBufferMs, safeMin + 2000).coerceAtMost(60000)
        val safeStart = buffer.playbackStartMs.coerceIn(500, safeMin)
        val safeRebuffer = buffer.rebufferMs.coerceIn(1000, safeMin)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(safeMin, safeMax, safeStart, safeRebuffer)
            .setBackBuffer(2500, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(
                if (hwDecode) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            )
            setEnableDecoderFallback(true)
        }

        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setMediaSourceFactory(DefaultMediaSourceFactory(dataSourceFactory))
            .setLoadControl(loadControl)
            .build()
            .apply {
                addListener(object : Player.Listener {
                    override fun onPlaybackStateChanged(playbackState: Int) {
                        _telemetry.value = _telemetry.value.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            isPlaying = playbackState == Player.STATE_READY && playWhenReady
                        )
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _telemetry.value = _telemetry.value.copy(
                                resolution = "${videoSize.width}x${videoSize.height}"
                            )
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        val cause = error.cause
                        val isHttpDead = cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException &&
                            cause.responseCode in setOf(404, 410, 502, 503, 520, 521, 522, 523, 524, 525, 526)
                        val isMissing = error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                        if (isHttpDead || isMissing) {
                            _telemetry.value = _telemetry.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isDeadStream = true,
                                errorMessage = "Canal caído o no disponible (${if (cause is androidx.media3.datasource.HttpDataSource.InvalidResponseCodeException) "HTTP ${cause.responseCode}" else "404"})."
                            )
                        } else if (autoFailover) {
                            switchEngine(ActiveEngine.LIBVLC, failover = true)
                        } else {
                            _telemetry.value = _telemetry.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isDeadStream = false,
                                errorMessage = "Media3: ${error.localizedMessage ?: "Error de flujo"}"
                            )
                        }
                    }
                })
                setMediaItem(MediaItem.fromUri(Uri.parse(url)))
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                playWhenReady = true
                prepare()
            }
    }

    private fun startLibVlc(url: String, buffer: BufferProfile, hwDecode: Boolean) {
        val cacheMs = buffer.minBufferMs.coerceIn(1500, 10000)
        val options = arrayListOf(
            "--network-caching=$cacheMs",
            "--live-caching=$cacheMs",
            "--file-caching=$cacheMs",
            "--sout-mux-caching=1500",
            "--http-reconnect",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--drop-late-frames",
            "--skip-frames"
        )
        libVlc = LibVLC(context, options)
        vlcPlayer = VlcMediaPlayer(libVlc).apply {
            setEventListener { event ->
                when (event.type) {
                    VlcMediaPlayer.Event.Playing -> _telemetry.value = _telemetry.value.copy(
                        isPlaying = true, isBuffering = false, errorMessage = null
                    )
                    VlcMediaPlayer.Event.Buffering -> _telemetry.value = _telemetry.value.copy(
                        isBuffering = event.buffering < 99f
                    )
                    VlcMediaPlayer.Event.EncounteredError -> _telemetry.value = _telemetry.value.copy(
                        isPlaying = false,
                        isBuffering = false,
                        isDeadStream = _telemetry.value.failoverTriggered,
                        errorMessage = "LibVLC: no se pudo abrir el flujo."
                    )
                }
            }
            val media = Media(libVlc, Uri.parse(url)).apply {
                setHWDecoderEnabled(hwDecode, false)
                addOption(":network-caching=$cacheMs")
                addOption(":live-caching=$cacheMs")
                addOption(":clock-jitter=0")
                addOption(":http-reconnect")
                val ua = currentUserAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20"
                addOption(":http-user-agent=$ua")
            }
            this.media = media
            media.release()
            play()
        }
    }

    fun switchEngine(target: ActiveEngine, failover: Boolean = false) {
        val buffer = currentBuffer ?: return
        if (currentUrl.isBlank()) return
        release()
        val nextSession = ++sessionCounter
        val nextRetries = _telemetry.value.retryCount + 1
        if (target == ActiveEngine.MEDIA3) {
            startMedia3(currentUrl, buffer, hardwareDecode, currentUserAgent)
        } else {
            startLibVlc(currentUrl, buffer, hardwareDecode)
        }
        _telemetry.value = PlayerTelemetry(
            activeEngine = target,
            isBuffering = true,
            failoverTriggered = failover,
            retryCount = nextRetries,
            sessionId = nextSession
        )
    }

    fun reconnect() {
        switchEngine(_telemetry.value.activeEngine, failover = false)
    }

    fun release() {
        exoPlayer?.release()
        exoPlayer = null
        vlcPlayer?.let { vp ->
            runCatching { vp.detachViews() }
            runCatching { vp.stop() }
            runCatching { vp.release() }
        }
        vlcPlayer = null
        libVlc?.let { lv -> runCatching { lv.release() } }
        libVlc = null
    }
}
