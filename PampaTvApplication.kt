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
import com.pampatv.player.data.remote.DeviceHeartbeatReporter
import com.pampatv.player.data.repository.IptvRepository
import com.pampatv.player.data.security.AdminAuthManager
import com.pampatv.player.work.PlaylistSyncWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class PampaTvApplication : Application() {
    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _updateCheckDone = MutableStateFlow(false)
    val updateCheckDone: StateFlow<Boolean> = _updateCheckDone.asStateFlow()

    private val _startupProgress = MutableStateFlow(0.14f)
    val startupProgress: StateFlow<Float> = _startupProgress.asStateFlow()

    private val _initialSyncDone = MutableStateFlow(false)
    val initialSyncDone: StateFlow<Boolean> = _initialSyncDone.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>("Cargando aplicación...")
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
        hardwareProfile = buildFastInitialProfile()
        database = PampaDatabase.getInstance(this)
        repository = IptvRepository(this, database, hardwareProfile)
        adminAuthManager = AdminAuthManager()

        // Escaneo paralelo de hardware y programación de WorkManager sin frenar el arranque
        appScope.launch {
            runCatching {
                DeviceHeartbeatReporter.reportAsync(this@PampaTvApplication, force = true)
            }
            runCatching {
                hardwareProfile = DeviceHardwareProfiler.detect(this@PampaTvApplication)
            }
            runCatching {
                PlaylistSyncWorker.schedulePeriodic(this@PampaTvApplication)
            }
        }

        // Comprobación inmediata de actualización y sincronización única desde Google Drive
        appScope.launch {
            _startupProgress.value = 0.34f
            _syncStatusMessage.value = "Comprobando actualización APK..."
            val snapshot = runCatching { repository.fetchDriveFolderSnapshot() }.getOrNull()
            if (snapshot?.appUpdate != null) {
                _mandatoryUpdate.value = snapshot.appUpdate
                _startupProgress.value = 1.0f
                _updateCheckDone.value = true
                _initialSyncDone.value = true
                return@launch
            }
            _startupProgress.value = 0.62f
            _updateCheckDone.value = true
            triggerPlaylistSync(isInitial = true, preFetchedSnapshot = snapshot)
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

    fun triggerPlaylistSync(
        isInitial: Boolean = false,
        preFetchedSnapshot: IptvRepository.DriveFolderSnapshot? = null
    ) {
        if (_isSyncing.value) return
        _isSyncing.value = true
        if (isInitial && _startupProgress.value < 0.62f) {
            _startupProgress.value = 0.62f
        }
        _syncStatusMessage.value = "Sincronizando listas de Google Drive..."
        appScope.launch {
            try {
                if (isInitial) _startupProgress.value = 0.78f
                val result = repository.syncDefaultRemoteListsWithReport(preFetchedSnapshot = preFetchedSnapshot)
                if (isInitial) _startupProgress.value = 0.94f
                val report = result.getOrNull()
                if (report?.appUpdate != null) {
                    _mandatoryUpdate.value = report.appUpdate
                }
                _syncStatusMessage.value = when {
                    report != null && report.loadedCount > 0 -> {
                        val names = report.loadedNames.joinToString(", ")
                        "Actualizada ($names) · ${report.totalChannels} canales"
                    }
                    report != null && report.folderScanSucceeded && report.loadedCount == 0 -> {
                        "No hay listas activas en la carpeta de Google Drive."
                    }
                    report != null && !report.lastErrorReason.isNullOrBlank() -> {
                        "No se pudo cargar la lista: ${report.lastErrorReason}"
                    }
                    else -> "No se pudo cargar la lista de Google Drive. Verificá que el acceso sea público."
                }
                if (isInitial) _startupProgress.value = 1.0f
            } finally {
                _isSyncing.value = false
                if (isInitial) {
                    _startupProgress.value = 1.0f
                    _initialSyncDone.value = true
                }
            }
        }
    }
}
