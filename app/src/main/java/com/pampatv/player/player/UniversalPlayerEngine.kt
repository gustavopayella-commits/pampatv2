package com.pampatv.player.player

import android.content.Context
import android.net.Uri
import android.os.Handler
import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.HttpDataSource
import androidx.media3.datasource.okhttp.OkHttpDataSource
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.exoplayer.upstream.DefaultLoadErrorHandlingPolicy
import androidx.media3.exoplayer.upstream.LoadErrorHandlingPolicy
import com.google.android.exoplayer2.C as LegacyC
import com.google.android.exoplayer2.DefaultLoadControl as LegacyDefaultLoadControl
import com.google.android.exoplayer2.DefaultRenderersFactory as LegacyDefaultRenderersFactory
import com.google.android.exoplayer2.ExoPlayer as LegacyExoPlayer
import com.google.android.exoplayer2.MediaItem as LegacyMediaItem
import com.google.android.exoplayer2.PlaybackException as LegacyPlaybackException
import com.google.android.exoplayer2.Player as LegacyPlayer
import com.google.android.exoplayer2.Tracks as LegacyTracks
import com.google.android.exoplayer2.audio.AudioAttributes as LegacyAudioAttributes
import com.google.android.exoplayer2.ext.okhttp.OkHttpDataSource as LegacyOkHttpDataSource
import com.google.android.exoplayer2.source.DefaultMediaSourceFactory as LegacyDefaultMediaSourceFactory
import com.google.android.exoplayer2.trackselection.DefaultTrackSelector as LegacyDefaultTrackSelector
import com.google.android.exoplayer2.upstream.DefaultLoadErrorHandlingPolicy as LegacyDefaultLoadErrorHandlingPolicy
import com.google.android.exoplayer2.upstream.HttpDataSource as LegacyHttpDataSource
import com.google.android.exoplayer2.upstream.LoadErrorHandlingPolicy as LegacyLoadErrorHandlingPolicy
import com.google.android.exoplayer2.video.VideoSize as LegacyVideoSize
import com.pampatv.player.data.remote.BufferProfile
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import okhttp3.ConnectionPool
import okhttp3.OkHttpClient
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.interfaces.IMedia
import org.videolan.libvlc.util.VLCVideoLayout
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

enum class ActiveEngine { MEDIA3, EXOPLAYER_CLASSIC, LIBVLC }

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
 * Reproductor universal híbrido de triple motor:
 * - AndroidX Media3 (principal moderno)
 * - ExoPlayer clásico 2.19.1 (alternativa clásica compatible con TV Box antiguos)
 * - LibVLC 3.6.5 (respaldo total para AC3/EAC3/DTS/MP2/MKV y audio sin sonido)
 */
class UniversalPlayerEngine(private val context: Context) {
    private val _telemetry = MutableStateFlow(PlayerTelemetry())
    val telemetry: StateFlow<PlayerTelemetry> = _telemetry.asStateFlow()

    private val mainHandler = Handler(Looper.getMainLooper())
    private val sharedConnectionPool = ConnectionPool(4, 2, TimeUnit.MINUTES)
    private val vlcReleaseExecutor = Executors.newSingleThreadExecutor { runnable ->
        Thread(runnable, "pampatv-vlc-release").apply { isDaemon = true }
    }

    private var currentUrl: String = ""
    private var currentUserAgent: String? = null
    private var currentReferrer: String? = null
    private var currentBuffer: BufferProfile? = null
    private var autoFailover: Boolean = true
    private var hardwareDecode: Boolean = true
    private var sessionCounter: Long = 0L
    private var autoReconnectAttempts: Int = 0
    private var pendingReconnectRunnable: Runnable? = null
    private var stabilityResetRunnable: Runnable? = null
    private var audioWatchdogRunnable: Runnable? = null
    private var vlcAudioCheckRunnable: Runnable? = null
    private var vlcPlayFallbackRunnable: Runnable? = null
    private var vlcWatchdogRunnable: Runnable? = null
    private var pendingVlcPlaySessionId: Long = 0L
    private var vlcSurfaceAttachedSessionId: Long = 0L
    @Volatile private var lastVlcTimeProgressMs: Long = 0L
    @Volatile private var vlcHasStartedPlaying: Boolean = false
    private var lastVlcBufferingUiPostMs: Long = 0L
    private var lastVlcPostedBufferingState: Boolean? = null

    var exoPlayer: ExoPlayer? = null
        private set
    var classicExoPlayer: LegacyExoPlayer? = null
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
        userAgent: String? = null,
        referrer: String? = null
    ) {
        currentUrl = url
        currentBuffer = buffer
        currentUserAgent = userAgent
        currentReferrer = referrer
        autoFailover = allowFailover
        hardwareDecode = useHardwareDecode
        autoReconnectAttempts = 0

        release()
        val nextSession = ++sessionCounter
        startEngineByType(preferredEngine, url, buffer, useHardwareDecode, userAgent, referrer, nextSession)
        _telemetry.value = PlayerTelemetry(
            activeEngine = preferredEngine,
            isBuffering = true,
            errorMessage = null,
            sessionId = nextSession
        )
    }

    @OptIn(UnstableApi::class)
    private fun startEngineByType(
        target: ActiveEngine,
        url: String,
        buffer: BufferProfile,
        hwDecode: Boolean,
        userAgent: String?,
        referrer: String?,
        sessionId: Long
    ) {
        when (target) {
            ActiveEngine.MEDIA3 -> startMedia3(url, buffer, hwDecode, userAgent, referrer, sessionId)
            ActiveEngine.EXOPLAYER_CLASSIC -> startClassicExoPlayer(url, buffer, hwDecode, userAgent, referrer, sessionId)
            ActiveEngine.LIBVLC -> startLibVlc(url, buffer, hwDecode, sessionId)
        }
    }

    private fun cancelScheduledTasks() {
        pendingReconnectRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingReconnectRunnable = null
        stabilityResetRunnable?.let { mainHandler.removeCallbacks(it) }
        stabilityResetRunnable = null
        audioWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        audioWatchdogRunnable = null
        vlcAudioCheckRunnable?.let { mainHandler.removeCallbacks(it) }
        vlcAudioCheckRunnable = null
        vlcPlayFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
        vlcPlayFallbackRunnable = null
        vlcWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        vlcWatchdogRunnable = null
    }

    private fun scheduleStabilityReset(sessionId: Long) {
        stabilityResetRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            if (sessionId == sessionCounter && _telemetry.value.isPlaying) {
                autoReconnectAttempts = 0
            }
        }
        stabilityResetRunnable = task
        mainHandler.postDelayed(task, 8000L)
    }

    private fun scheduleAudioFallbackCheck(sessionId: Long, hasUnsupportedAudio: () -> Boolean) {
        if (!autoFailover) return
        audioWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            if (sessionId != sessionCounter) return@Runnable
            if (_telemetry.value.activeEngine != ActiveEngine.LIBVLC && hasUnsupportedAudio()) {
                autoReconnectAttempts = 0
                switchEngine(ActiveEngine.LIBVLC, failover = true)
            }
        }
        audioWatchdogRunnable = task
        mainHandler.postDelayed(task, 1800L)
    }

    private fun scheduleAutoReconnect(
        targetEngine: ActiveEngine,
        sessionId: Long,
        fallbackErrorMessage: String,
        markDeadOnExhaust: Boolean
    ) {
        val buffer = currentBuffer ?: return
        if (sessionId != sessionCounter || currentUrl.isBlank()) return
        val maxRetries = buffer.maxRetries.coerceIn(3, 6)
        if (autoReconnectAttempts < maxRetries) {
            autoReconnectAttempts++
            val attempt = autoReconnectAttempts
            val delayMs = minOf(1200L + (attempt - 1) * 1000L, 4500L)
            _telemetry.value = _telemetry.value.copy(
                isBuffering = true,
                isPlaying = false,
                errorMessage = null,
                retryCount = attempt
            )
            pendingReconnectRunnable?.let { mainHandler.removeCallbacks(it) }
            val task = Runnable {
                if (sessionId != sessionCounter) return@Runnable
                restartEngineInternal(
                    target = targetEngine,
                    failover = _telemetry.value.failoverTriggered,
                    retryCount = attempt
                )
            }
            pendingReconnectRunnable = task
            mainHandler.postDelayed(task, delayMs)
            return
        }

        if (targetEngine != ActiveEngine.LIBVLC && autoFailover) {
            autoReconnectAttempts = 0
            val nextTarget = if (targetEngine == ActiveEngine.MEDIA3) ActiveEngine.EXOPLAYER_CLASSIC else ActiveEngine.LIBVLC
            switchEngine(nextTarget, failover = true)
        } else {
            _telemetry.value = _telemetry.value.copy(
                isBuffering = false,
                isPlaying = false,
                isDeadStream = markDeadOnExhaust,
                errorMessage = fallbackErrorMessage
            )
        }
    }

    private fun isLiveLikeUrl(url: String): Boolean {
        val lower = url.lowercase()
        val isVodExt = listOf(".mp4", ".mkv", ".avi", ".mov", ".webm", ".m4v").any {
            lower.substringBefore("?").substringBefore("#").endsWith(it)
        }
        return !isVodExt
    }

    private fun buildStreamOkHttp(url: String, buffer: BufferProfile): OkHttpClient {
        val isTsStream = url.contains(".ts", ignoreCase = true) ||
            url.contains("output=ts", ignoreCase = true) ||
            url.contains("mpegts", ignoreCase = true)
        val connectTimeoutSec = maxOf(buffer.timeoutSec, 15).toLong()
        val readTimeoutSec = (if (isTsStream) maxOf(buffer.timeoutSec, 30) else maxOf(buffer.timeoutSec, 25)).toLong()

        return OkHttpClient.Builder()
            .connectionPool(sharedConnectionPool)
            .connectTimeout(connectTimeoutSec, TimeUnit.SECONDS)
            .readTimeout(readTimeoutSec, TimeUnit.SECONDS)
            .writeTimeout(15, TimeUnit.SECONDS)
            .callTimeout(0, TimeUnit.SECONDS)
            .pingInterval(15, TimeUnit.SECONDS)
            .retryOnConnectionFailure(true)
            .followRedirects(true)
            .followSslRedirects(true)
            .build()
    }

    private fun buildDefaultHeaders(referrer: String?): Map<String, String> {
        val headers = linkedMapOf(
            "Accept" to "*/*",
            "Accept-Encoding" to "identity",
            "Connection" to "keep-alive"
        )
        if (!referrer.isNullOrBlank() && (referrer.startsWith("http://", true) || referrer.startsWith("https://", true))) {
            headers["Referer"] = referrer.trim()
        }
        return headers
    }

    @OptIn(UnstableApi::class)
    private fun startMedia3(
        url: String,
        buffer: BufferProfile,
        hwDecode: Boolean,
        userAgent: String?,
        referrer: String?,
        sessionId: Long
    ) {
        val okHttp = buildStreamOkHttp(url, buffer)
        val headers = buildDefaultHeaders(referrer)

        val dataSourceFactory = OkHttpDataSource.Factory(okHttp)
            .setUserAgent(userAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20")
            .setDefaultRequestProperties(headers)

        val loadErrorPolicy = object : DefaultLoadErrorHandlingPolicy(buffer.maxRetries.coerceAtLeast(5)) {
            override fun getRetryDelayMsFor(loadErrorInfo: LoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val ex = loadErrorInfo.exception
                if (ex is HttpDataSource.InvalidResponseCodeException && ex.responseCode in setOf(404, 410)) {
                    return C.TIME_UNSET
                }
                return minOf(1000L * loadErrorInfo.errorCount, 4000L)
            }
        }

        val safeMin = maxOf(buffer.minBufferMs, 4500).coerceIn(4500, 30000)
        val safeMax = maxOf(buffer.maxBufferMs, safeMin + 10000).coerceIn(safeMin + 5000, 60000)
        val safeStart = maxOf(buffer.playbackStartMs, 2000).coerceIn(1500, safeMin)
        val safeRebuffer = maxOf(buffer.rebufferMs, 3500).coerceIn(2500, safeMin)

        val loadControl = DefaultLoadControl.Builder()
            .setBufferDurationsMs(safeMin, safeMax, safeStart, safeRebuffer)
            .setBackBuffer(6000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = DefaultRenderersFactory(context).apply {
            setExtensionRendererMode(
                if (hwDecode) DefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                else DefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            )
            setEnableDecoderFallback(true)
        }

        val trackSelector = DefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setPreferredAudioLanguages("es", "spa", "en", "und")
                .build()
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val mediaItem = MediaItem.Builder()
            .setUri(Uri.parse(url))
            .setLiveConfiguration(
                MediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(4500L)
                    .setMinOffsetMs(2500L)
                    .setMaxOffsetMs(15000L)
                    .build()
            )
            .build()

        fun isMedia3AudioMissing(tracks: Tracks?): Boolean {
            val audioGroups = tracks?.groups?.filter { it.type == C.TRACK_TYPE_AUDIO && it.length > 0 } ?: return false
            if (audioGroups.isEmpty()) return false
            return audioGroups.none { it.isSelected }
        }

        exoPlayer = ExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(
                DefaultMediaSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
            )
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                volume = 1f

                addListener(object : Player.Listener {
                    override fun onTracksChanged(tracks: Tracks) {
                        if (sessionId != sessionCounter) return
                        if (isMedia3AudioMissing(tracks)) {
                            scheduleAudioFallbackCheck(sessionId) {
                                isMedia3AudioMissing(exoPlayer?.currentTracks)
                            }
                        } else {
                            audioWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (sessionId != sessionCounter) return
                        val nowPlaying = playbackState == Player.STATE_READY && playWhenReady
                        _telemetry.value = _telemetry.value.copy(
                            isBuffering = playbackState == Player.STATE_BUFFERING,
                            isPlaying = nowPlaying,
                            errorMessage = if (nowPlaying) null else _telemetry.value.errorMessage
                        )
                        if (nowPlaying) {
                            volume = 1f
                            scheduleStabilityReset(sessionId)
                            if (isMedia3AudioMissing(currentTracks)) {
                                scheduleAudioFallbackCheck(sessionId) {
                                    isMedia3AudioMissing(exoPlayer?.currentTracks)
                                }
                            }
                        } else if (playbackState == Player.STATE_ENDED && isLiveLikeUrl(url)) {
                            scheduleAutoReconnect(
                                targetEngine = ActiveEngine.MEDIA3,
                                sessionId = sessionId,
                                fallbackErrorMessage = "La transmisión se desconectó. Toca Recargar para volver a intentar.",
                                markDeadOnExhaust = false
                            )
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: VideoSize) {
                        if (sessionId != sessionCounter) return
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _telemetry.value = _telemetry.value.copy(
                                resolution = "${videoSize.width}x${videoSize.height}"
                            )
                        }
                    }

                    override fun onPlayerError(error: PlaybackException) {
                        if (sessionId != sessionCounter) return

                        if (error.errorCode == PlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            runCatching {
                                seekToDefaultPosition()
                                playWhenReady = true
                                prepare()
                            }
                            return
                        }

                        val cause = error.cause
                        val httpCode = if (cause is HttpDataSource.InvalidResponseCodeException) cause.responseCode else 0
                        val isPermanentDead = httpCode in setOf(404, 410) ||
                            error.errorCode == PlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                        if (isPermanentDead) {
                            _telemetry.value = _telemetry.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isDeadStream = true,
                                errorMessage = "Canal caído o no disponible (${if (httpCode > 0) "HTTP $httpCode" else "404"})."
                            )
                            return
                        }

                        val isTransientNetwork = httpCode in setOf(429, 500, 502, 503, 504, 520, 521, 522, 523, 524, 525, 526) ||
                            error.errorCode in setOf(
                                PlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                                PlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                                PlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                                PlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                            )

                        if (isTransientNetwork) {
                            scheduleAutoReconnect(
                                targetEngine = ActiveEngine.MEDIA3,
                                sessionId = sessionId,
                                fallbackErrorMessage = "Conexión inestable con el servidor${if (httpCode > 0) " (HTTP $httpCode)" else ""}.",
                                markDeadOnExhaust = httpCode in setOf(502, 503, 520, 521, 522, 523, 524, 525, 526)
                            )
                        } else if (autoFailover) {
                            autoReconnectAttempts = 0
                            switchEngine(ActiveEngine.EXOPLAYER_CLASSIC, failover = true)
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
                setMediaItem(mediaItem)
                videoScalingMode = C.VIDEO_SCALING_MODE_SCALE_TO_FIT
                playWhenReady = true
                prepare()
            }
    }

    private fun startClassicExoPlayer(
        url: String,
        buffer: BufferProfile,
        hwDecode: Boolean,
        userAgent: String?,
        referrer: String?,
        sessionId: Long
    ) {
        val okHttp = buildStreamOkHttp(url, buffer)
        val headers = buildDefaultHeaders(referrer)

        val dataSourceFactory = LegacyOkHttpDataSource.Factory(okHttp)
            .setUserAgent(userAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20")
            .setDefaultRequestProperties(headers)

        val loadErrorPolicy = object : LegacyDefaultLoadErrorHandlingPolicy(buffer.maxRetries.coerceAtLeast(5)) {
            override fun getRetryDelayMsFor(loadErrorInfo: LegacyLoadErrorHandlingPolicy.LoadErrorInfo): Long {
                val ex = loadErrorInfo.exception
                if (ex is LegacyHttpDataSource.InvalidResponseCodeException && ex.responseCode in setOf(404, 410)) {
                    return LegacyC.TIME_UNSET
                }
                return minOf(1000L * loadErrorInfo.errorCount, 4000L)
            }
        }

        val safeMin = maxOf(buffer.minBufferMs, 4500).coerceIn(4500, 30000)
        val safeMax = maxOf(buffer.maxBufferMs, safeMin + 10000).coerceIn(safeMin + 5000, 60000)
        val safeStart = maxOf(buffer.playbackStartMs, 2000).coerceIn(1500, safeMin)
        val safeRebuffer = maxOf(buffer.rebufferMs, 3500).coerceIn(2500, safeMin)

        val loadControl = LegacyDefaultLoadControl.Builder()
            .setBufferDurationsMs(safeMin, safeMax, safeStart, safeRebuffer)
            .setBackBuffer(6000, true)
            .setPrioritizeTimeOverSizeThresholds(true)
            .build()

        val renderersFactory = LegacyDefaultRenderersFactory(context).apply {
            setExtensionRendererMode(
                if (hwDecode) LegacyDefaultRenderersFactory.EXTENSION_RENDERER_MODE_ON
                else LegacyDefaultRenderersFactory.EXTENSION_RENDERER_MODE_PREFER
            )
            setEnableDecoderFallback(true)
        }

        val trackSelector = LegacyDefaultTrackSelector(context).apply {
            parameters = buildUponParameters()
                .setExceedAudioConstraintsIfNecessary(true)
                .setExceedRendererCapabilitiesIfNecessary(true)
                .setAllowAudioMixedMimeTypeAdaptiveness(true)
                .setAllowAudioMixedSampleRateAdaptiveness(true)
                .setAllowAudioMixedChannelCountAdaptiveness(true)
                .setPreferredAudioLanguages("es", "spa", "en", "und")
                .build()
        }

        val audioAttributes = LegacyAudioAttributes.Builder()
            .setUsage(LegacyC.USAGE_MEDIA)
            .setContentType(LegacyC.AUDIO_CONTENT_TYPE_MOVIE)
            .build()

        val mediaItem = LegacyMediaItem.Builder()
            .setUri(Uri.parse(url))
            .setLiveConfiguration(
                LegacyMediaItem.LiveConfiguration.Builder()
                    .setTargetOffsetMs(4500L)
                    .setMinOffsetMs(2500L)
                    .setMaxOffsetMs(15000L)
                    .build()
            )
            .build()

        fun isClassicAudioMissing(tracks: LegacyTracks?): Boolean {
            val audioGroups = tracks?.groups?.filter { it.type == LegacyC.TRACK_TYPE_AUDIO && it.length > 0 } ?: return false
            if (audioGroups.isEmpty()) return false
            return audioGroups.none { it.isSelected }
        }

        classicExoPlayer = LegacyExoPlayer.Builder(context, renderersFactory)
            .setTrackSelector(trackSelector)
            .setMediaSourceFactory(
                LegacyDefaultMediaSourceFactory(dataSourceFactory)
                    .setLoadErrorHandlingPolicy(loadErrorPolicy)
            )
            .setLoadControl(loadControl)
            .build()
            .apply {
                setAudioAttributes(audioAttributes, true)
                setHandleAudioBecomingNoisy(true)
                volume = 1f

                addListener(object : LegacyPlayer.Listener {
                    override fun onTracksChanged(tracks: LegacyTracks) {
                        if (sessionId != sessionCounter) return
                        if (isClassicAudioMissing(tracks)) {
                            scheduleAudioFallbackCheck(sessionId) {
                                isClassicAudioMissing(classicExoPlayer?.currentTracks)
                            }
                        } else {
                            audioWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
                        }
                    }

                    override fun onPlaybackStateChanged(playbackState: Int) {
                        if (sessionId != sessionCounter) return
                        val nowPlaying = playbackState == LegacyPlayer.STATE_READY && playWhenReady
                        _telemetry.value = _telemetry.value.copy(
                            isBuffering = playbackState == LegacyPlayer.STATE_BUFFERING,
                            isPlaying = nowPlaying,
                            errorMessage = if (nowPlaying) null else _telemetry.value.errorMessage
                        )
                        if (nowPlaying) {
                            volume = 1f
                            scheduleStabilityReset(sessionId)
                            if (isClassicAudioMissing(currentTracks)) {
                                scheduleAudioFallbackCheck(sessionId) {
                                    isClassicAudioMissing(classicExoPlayer?.currentTracks)
                                }
                            }
                        } else if (playbackState == LegacyPlayer.STATE_ENDED && isLiveLikeUrl(url)) {
                            scheduleAutoReconnect(
                                targetEngine = ActiveEngine.EXOPLAYER_CLASSIC,
                                sessionId = sessionId,
                                fallbackErrorMessage = "La transmisión se desconectó. Toca Recargar para volver a intentar.",
                                markDeadOnExhaust = false
                            )
                        }
                    }

                    override fun onVideoSizeChanged(videoSize: LegacyVideoSize) {
                        if (sessionId != sessionCounter) return
                        if (videoSize.width > 0 && videoSize.height > 0) {
                            _telemetry.value = _telemetry.value.copy(
                                resolution = "${videoSize.width}x${videoSize.height}"
                            )
                        }
                    }

                    override fun onPlayerError(error: LegacyPlaybackException) {
                        if (sessionId != sessionCounter) return

                        if (error.errorCode == LegacyPlaybackException.ERROR_CODE_BEHIND_LIVE_WINDOW) {
                            runCatching {
                                seekToDefaultPosition()
                                playWhenReady = true
                                prepare()
                            }
                            return
                        }

                        val cause = error.cause
                        val httpCode = if (cause is LegacyHttpDataSource.InvalidResponseCodeException) cause.responseCode else 0
                        val isPermanentDead = httpCode in setOf(404, 410) ||
                            error.errorCode == LegacyPlaybackException.ERROR_CODE_IO_FILE_NOT_FOUND
                        if (isPermanentDead) {
                            _telemetry.value = _telemetry.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isDeadStream = true,
                                errorMessage = "Canal caído o no disponible (${if (httpCode > 0) "HTTP $httpCode" else "404"})."
                            )
                            return
                        }

                        val isTransientNetwork = httpCode in setOf(429, 500, 502, 503, 504, 520, 521, 522, 523, 524, 525, 526) ||
                            error.errorCode in setOf(
                                LegacyPlaybackException.ERROR_CODE_IO_UNSPECIFIED,
                                LegacyPlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_FAILED,
                                LegacyPlaybackException.ERROR_CODE_IO_NETWORK_CONNECTION_TIMEOUT,
                                LegacyPlaybackException.ERROR_CODE_IO_BAD_HTTP_STATUS,
                                LegacyPlaybackException.ERROR_CODE_IO_READ_POSITION_OUT_OF_RANGE
                            )

                        if (isTransientNetwork) {
                            scheduleAutoReconnect(
                                targetEngine = ActiveEngine.EXOPLAYER_CLASSIC,
                                sessionId = sessionId,
                                fallbackErrorMessage = "Conexión inestable con el servidor${if (httpCode > 0) " (HTTP $httpCode)" else ""}.",
                                markDeadOnExhaust = httpCode in setOf(502, 503, 520, 521, 522, 523, 524, 525, 526)
                            )
                        } else if (autoFailover) {
                            autoReconnectAttempts = 0
                            switchEngine(ActiveEngine.LIBVLC, failover = true)
                        } else {
                            _telemetry.value = _telemetry.value.copy(
                                isBuffering = false,
                                isPlaying = false,
                                isDeadStream = false,
                                errorMessage = "ExoPlayer clásico: ${error.localizedMessage ?: "Error de flujo"}"
                            )
                        }
                    }
                })
                setMediaItem(mediaItem)
                videoScalingMode = LegacyC.VIDEO_SCALING_MODE_SCALE_TO_FIT
                playWhenReady = true
                prepare()
            }
    }

    private fun scheduleVlcAudioTrackCheck(sessionId: Long, delayMs: Long) {
        vlcAudioCheckRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = Runnable {
            if (sessionId != sessionCounter) return@Runnable
            val vp = vlcPlayer ?: return@Runnable
            runCatching {
                vp.setVolume(100)
                if (vp.audioTrack < 0) {
                    val firstValidAudio = vp.audioTracks?.firstOrNull { it.id >= 0 }?.id
                    if (firstValidAudio != null) {
                        vp.setAudioTrack(firstValidAudio)
                    }
                }
            }
        }
        vlcAudioCheckRunnable = task
        mainHandler.postDelayed(task, delayMs)
    }

    private fun scheduleVlcWatchdog(sessionId: Long) {
        vlcWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        val task = object : Runnable {
            override fun run() {
                if (sessionId != sessionCounter || _telemetry.value.activeEngine != ActiveEngine.LIBVLC) return
                val idleMs = System.currentTimeMillis() - lastVlcTimeProgressMs
                val stallLimitMs = if (vlcHasStartedPlaying) 9_500L else 12_500L
                if (idleMs > stallLimitMs) {
                    scheduleAutoReconnect(
                        targetEngine = ActiveEngine.LIBVLC,
                        sessionId = sessionId,
                        fallbackErrorMessage = "LibVLC: el flujo se detuvo o no responde.",
                        markDeadOnExhaust = _telemetry.value.failoverTriggered
                    )
                    return
                }
                mainHandler.postDelayed(this, 2500L)
            }
        }
        vlcWatchdogRunnable = task
        mainHandler.postDelayed(task, 3000L)
    }

    fun attachVlcLayout(layout: VLCVideoLayout, targetPlayer: VlcMediaPlayer?, sessionId: Long) {
        if (targetPlayer == null || targetPlayer !== vlcPlayer || sessionId != sessionCounter) return
        if (vlcSurfaceAttachedSessionId != sessionId) {
            runCatching { targetPlayer.detachViews() }
            runCatching { targetPlayer.attachViews(layout, null, true, false) }
            vlcSurfaceAttachedSessionId = sessionId
        }
        if (pendingVlcPlaySessionId == sessionId) {
            pendingVlcPlaySessionId = 0L
            vlcPlayFallbackRunnable?.let { mainHandler.removeCallbacks(it) }
            vlcPlayFallbackRunnable = null
            runCatching { targetPlayer.play() }
        }
    }

    fun detachVlcLayout(targetPlayer: VlcMediaPlayer?) {
        if (targetPlayer == null || targetPlayer !== vlcPlayer) return
        runCatching { targetPlayer.detachViews() }
        vlcSurfaceAttachedSessionId = 0L
    }

    private fun startLibVlc(url: String, buffer: BufferProfile, hwDecode: Boolean, sessionId: Long) {
        val vlcCacheMs = (buffer.playbackStartMs + 500).coerceIn(2000, 4500)
        val effectiveHwDecode = if (autoReconnectAttempts >= 2) false else hwDecode
        val options = arrayListOf(
            "--network-caching=$vlcCacheMs",
            "--live-caching=$vlcCacheMs",
            "--http-reconnect",
            "--clock-jitter=0",
            "--clock-synchro=0",
            "--drop-late-frames",
            "--no-mediacodec-dr",
            "--no-stats",
            "--no-osd",
            "--aout=android_audiotrack,opensles"
        )
        if (!effectiveHwDecode) {
            options.add("--avcodec-threads=2")
        }

        vlcHasStartedPlaying = false
        lastVlcTimeProgressMs = System.currentTimeMillis()
        lastVlcBufferingUiPostMs = 0L
        lastVlcPostedBufferingState = null
        vlcSurfaceAttachedSessionId = 0L
        pendingVlcPlaySessionId = sessionId

        val instance = LibVLC(context, options)
        libVlc = instance
        val player = VlcMediaPlayer(instance).apply {
            setEventListener { event ->
                when (event.type) {
                    VlcMediaPlayer.Event.Playing -> {
                        lastVlcTimeProgressMs = System.currentTimeMillis()
                        mainHandler.post {
                            if (sessionId != sessionCounter) return@post
                            vlcHasStartedPlaying = true
                            lastVlcPostedBufferingState = false
                            _telemetry.value = _telemetry.value.copy(
                                isPlaying = true,
                                isBuffering = false,
                                errorMessage = null
                            )
                            scheduleStabilityReset(sessionId)
                            scheduleVlcAudioTrackCheck(sessionId, 450L)
                        }
                    }
                    VlcMediaPlayer.Event.TimeChanged -> {
                        lastVlcTimeProgressMs = System.currentTimeMillis()
                        if (_telemetry.value.isBuffering || !_telemetry.value.isPlaying) {
                            mainHandler.post {
                                if (sessionId != sessionCounter) return@post
                                vlcHasStartedPlaying = true
                                lastVlcPostedBufferingState = false
                                _telemetry.value = _telemetry.value.copy(
                                    isPlaying = true,
                                    isBuffering = false,
                                    errorMessage = null
                                )
                            }
                        }
                    }
                    VlcMediaPlayer.Event.Vout -> {
                        if (event.voutCount > 0) {
                            lastVlcTimeProgressMs = System.currentTimeMillis()
                        }
                    }
                    VlcMediaPlayer.Event.ESAdded -> {
                        if (event.esChangedType == IMedia.Track.Type.Audio) {
                            mainHandler.post {
                                if (sessionId != sessionCounter) return@post
                                scheduleVlcAudioTrackCheck(sessionId, 250L)
                            }
                        }
                    }
                    VlcMediaPlayer.Event.Buffering -> {
                        val bufferingPct = event.buffering
                        val isNowBuffering = bufferingPct < 99f
                        if (!isNowBuffering) {
                            lastVlcTimeProgressMs = System.currentTimeMillis()
                        }
                        val now = System.currentTimeMillis()
                        if (lastVlcPostedBufferingState != isNowBuffering || now - lastVlcBufferingUiPostMs >= 350L) {
                            lastVlcBufferingUiPostMs = now
                            lastVlcPostedBufferingState = isNowBuffering
                            mainHandler.post {
                                if (sessionId != sessionCounter) return@post
                                if (_telemetry.value.isBuffering != isNowBuffering) {
                                    _telemetry.value = _telemetry.value.copy(
                                        isBuffering = isNowBuffering
                                    )
                                }
                            }
                        }
                    }
                    VlcMediaPlayer.Event.EndReached -> mainHandler.post {
                        if (sessionId != sessionCounter || !isLiveLikeUrl(url)) return@post
                        scheduleAutoReconnect(
                            targetEngine = ActiveEngine.LIBVLC,
                            sessionId = sessionId,
                            fallbackErrorMessage = "El servidor cerró la transmisión. Toca Recargar para volver a conectar.",
                            markDeadOnExhaust = false
                        )
                    }
                    VlcMediaPlayer.Event.EncounteredError -> mainHandler.post {
                        if (sessionId != sessionCounter) return@post
                        scheduleAutoReconnect(
                            targetEngine = ActiveEngine.LIBVLC,
                            sessionId = sessionId,
                            fallbackErrorMessage = "LibVLC: no se pudo mantener la conexión con el flujo.",
                            markDeadOnExhaust = _telemetry.value.failoverTriggered
                        )
                    }
                }
            }
            val media = Media(instance, Uri.parse(url)).apply {
                setHWDecoderEnabled(effectiveHwDecode, false)
                addOption(":network-caching=$vlcCacheMs")
                addOption(":live-caching=$vlcCacheMs")
                addOption(":http-reconnect")
                addOption(":audio-language=es,spa,en,und")
                val ua = currentUserAgent?.takeIf { it.isNotBlank() } ?: "VLC/3.0.20 LibVLC/3.0.20"
                addOption(":http-user-agent=$ua")
                currentReferrer?.takeIf { it.startsWith("http://", true) || it.startsWith("https://", true) }?.let { ref ->
                    addOption(":http-referrer=${ref.trim()}")
                }
            }
            this.media = media
            media.release()
        }
        vlcPlayer = player
        scheduleVlcWatchdog(sessionId)

        // Fallback por si el AndroidView demora en montarse en Compose
        val playFallback = Runnable {
            if (sessionId == sessionCounter && vlcPlayer === player && pendingVlcPlaySessionId == sessionId) {
                pendingVlcPlaySessionId = 0L
                runCatching { player.play() }
            }
        }
        vlcPlayFallbackRunnable = playFallback
        mainHandler.postDelayed(playFallback, 350L)
    }

    private fun restartEngineInternal(target: ActiveEngine, failover: Boolean, retryCount: Int) {
        val buffer = currentBuffer ?: return
        if (currentUrl.isBlank()) return
        release()
        val nextSession = ++sessionCounter
        startEngineByType(target, currentUrl, buffer, hardwareDecode, currentUserAgent, currentReferrer, nextSession)
        _telemetry.value = PlayerTelemetry(
            activeEngine = target,
            isBuffering = true,
            failoverTriggered = failover,
            retryCount = retryCount,
            sessionId = nextSession
        )
    }

    fun switchEngine(target: ActiveEngine, failover: Boolean = false) {
        autoReconnectAttempts = 0
        val nextRetries = if (failover) _telemetry.value.retryCount + 1 else 0
        restartEngineInternal(target, failover, nextRetries)
    }

    fun reconnect() {
        autoReconnectAttempts = 0
        restartEngineInternal(_telemetry.value.activeEngine, failover = false, retryCount = 0)
    }

    fun release() {
        cancelScheduledTasks()
        pendingVlcPlaySessionId = 0L
        vlcSurfaceAttachedSessionId = 0L
        exoPlayer?.release()
        exoPlayer = null
        classicExoPlayer?.release()
        classicExoPlayer = null

        val oldVlcPlayer = vlcPlayer
        val oldLibVlc = libVlc
        vlcPlayer = null
        libVlc = null
        if (oldVlcPlayer != null || oldLibVlc != null) {
            runCatching { oldVlcPlayer?.setEventListener(null) }
            runCatching { oldVlcPlayer?.detachViews() }
            vlcReleaseExecutor.execute {
                runCatching { oldVlcPlayer?.stop() }
                runCatching { oldVlcPlayer?.release() }
                runCatching { oldLibVlc?.release() }
            }
        }
    }
}
