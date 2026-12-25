package com.pampatv.player

import android.app.Application
import com.pampatv.player.data.hardware.DeviceHardwareProfiler
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.local.PampaDatabase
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

    private val _initialSyncDone = MutableStateFlow(false)
    val initialSyncDone: StateFlow<Boolean> = _initialSyncDone.asStateFlow()

    private val _isSyncing = MutableStateFlow(false)
    val isSyncing: StateFlow<Boolean> = _isSyncing.asStateFlow()

    private val _syncStatusMessage = MutableStateFlow<String?>(null)
    val syncStatusMessage: StateFlow<String?> = _syncStatusMessage.asStateFlow()

    lateinit var database: PampaDatabase
        private set
    lateinit var repository: IptvRepository
        private set
    lateinit var hardwareProfile: HardwareProfile
        private set
    lateinit var adminAuthManager: AdminAuthManager
        private set

    override fun onCreate() {
        super.onCreate()
        hardwareProfile = DeviceHardwareProfiler.detect(this)
        database = PampaDatabase.getInstance(this)
        repository = IptvRepository(this, database, hardwareProfile)
        adminAuthManager = AdminAuthManager()
        PlaylistSyncWorker.schedulePeriodic(this)
        triggerPlaylistSync(isInitial = true)
    }

    fun triggerPlaylistSync(isInitial: Boolean = false) {
        if (_isSyncing.value) return
        _isSyncing.value = true
        _syncStatusMessage.value = "Sincronizando lista desde Google Drive..."
        appScope.launch {
            try {
                val result = repository.syncDefaultRemoteListsWithReport()
                val report = result.getOrNull()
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
