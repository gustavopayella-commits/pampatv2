package com.pampatv.player

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.pampatv.player.data.hardware.DeviceHardwareProfiler
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.local.PampaDatabase
import com.pampatv.player.data.remote.AppUpdateInfo
import com.pampatv.player.data.repository.IptvRepository
import com.pampatv.player.data.security.AdminAuthManager
import com.pampatv.player.work.PlaylistSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PampaTvApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _initialSyncDone = MutableStateFlow(false)
    val initialSyncDone: StateFlow<Boolean> = _initialSyncDone.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    private val _mandatoryUpdate = MutableStateFlow<AppUpdateInfo?>(null)
    val mandatoryUpdate: StateFlow<AppUpdateInfo?> = _mandatoryUpdate.asStateFlow()

    fun clearMandatoryUpdate() {
        _mandatoryUpdate.value = null
    }

    lateinit var database: PampaDatabase
        private set
    lateinit var repository: IptvRepository
        private set
    @Volatile
    lateinit var hardwareProfile: HardwareProfile
        private set
    lateinit var adminAuthManager: AdminAuthManager
        private set

    override fun onCreate() {
        super.onCreate()
        // Instant lightweight profile (no MediaCodecList IPC on main thread during cold launch)
        hardwareProfile = buildFastInitialProfile()
        database = PampaDatabase.getInstance(this)
        repository = IptvRepository(this, database, hardwareProfile)
        adminAuthManager = AdminAuthManager()

        // Defer slow hardware codec scan, WorkManager scheduling, and Drive sync off the main thread
        appScope.launch {
            runCatching {
                hardwareProfile = DeviceHardwareProfiler.detect(this@PampaTvApplication)
            }
            delay(150L)
            runCatching {
                PlaylistSyncWorker.schedulePeriodic(this@PampaTvApplication)
            }
            runCatching {
                val quickUpdate = repository.checkForAppUpdate()
                if (quickUpdate != null) {
                    _mandatoryUpdate.value = quickUpdate
                }
            }
            triggerPlaylistSync(isInitial = true)
        }
    }

    private fun buildFastInitialProfile(): HardwareProfile {
        val am = getSystemService(Context.ACTIVITY_SERVICE) as? ActivityManager
        val memInfo = ActivityManager.MemoryInfo()
        am?.getMemoryInfo(memInfo)
        val totalRamMb = (memInfo.totalMem / (1024L * 1024L)).coerceAtLeast(512L)
        val isLowRam = (am?.isLowRamDevice == true) || totalRamMb <= 2200L
        val pm = packageManager
        val isTv = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK) ||
            pm.hasSystemFeature(PackageManager.FEATURE_TELEVISION)
        val hasTouch = pm.hasSystemFeature(PackageManager.FEATURE_TOUCHSCREEN)
        val abis = Build.SUPPORTED_ABIS.toList()
        return HardwareProfile(
            primaryAbi = abis.firstOrNull() ?: "arm64-v8a",
            supportedAbis = abis,
            totalRamMb = totalRamMb,
            isLowRamDevice = isLowRam,
            isTelevision = isTv,
            hasTouchscreen = hasTouch,
            maxResolution = "Full HD 1080p",
            openGlVersion = "3.0",
            hardwareCodecs = listOf("H.264", "AAC"),
            recommendedBufferPreset = "BALANCED",
            recommendedDecoder = "HARDWARE"
        )
    }

    fun triggerPlaylistSync(isInitial: Boolean = false) {
        if (_isSyncing.value) return
        _isSyncing.value = true
        _syncStatusMessage.value = "Sincronizando lista desde Google Drive..."
        appScope.launch {
            try {
                val result = repository.syncDefaultRemoteListsWithReport()
                val report = result.getOrNull()
                if (report?.appUpdate != null) {
                    _mandatoryUpdate.value = report.appUpdate
                }
                _syncStatusMessage.value = when {
                    report != null && report.loadedCount > 0 -> {
                        val names = report.loadedNames.joinToString(", ")
                        "Actualizada ($names) · ${report.totalChannels} canales"
                    }
                    report != null && !report.lastErrorReason.isNullOrBlank() -> {
                        "No se pudo cargar la lista: ${report.lastErrorReason}"
                    }
                    else -> "No se pudo cargar la lista de Google Drive. Verificá que el acceso sea público."
                }
            } finally {
                _isSyncing.value = false
                if (isInitial) _initialSyncDone.value = true
            }
        }
    }
}
