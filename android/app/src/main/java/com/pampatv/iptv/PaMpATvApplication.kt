package com.pampatv.iptv

import android.app.Application
import com.pampatv.iptv.data.AppDatabase
import com.pampatv.iptv.epg.EpgSyncWorker
import com.pampatv.iptv.util.HardwareCompatibility

class PaMpATvApplication : Application() {
    lateinit var database: AppDatabase
        private set

    lateinit var deviceProfile: HardwareCompatibility.DeviceProfile
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        deviceProfile = HardwareCompatibility.detect(this)
        EpgSyncWorker.schedulePeriodic(this, intervalHours = 6L)
    }
}
