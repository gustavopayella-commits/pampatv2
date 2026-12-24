package com.pampatv.player

import android.app.Application
import com.pampatv.player.data.hardware.DeviceHardwareProfiler
import com.pampatv.player.data.hardware.HardwareProfile
import com.pampatv.player.data.local.PampaDatabase
import com.pampatv.player.data.repository.IptvRepository
import com.pampatv.player.data.security.AdminAuthManager
import com.pampatv.player.work.PlaylistSyncWorker

class PampaTvApplication : Application() {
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
    }
}
