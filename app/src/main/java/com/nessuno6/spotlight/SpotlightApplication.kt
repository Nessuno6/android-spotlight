package com.nessuno6.spotlight

import android.app.Application
import com.nessuno6.spotlight.update.UpdateCheckWorker

class SpotlightApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        UpdateCheckWorker.schedulePeriodicCheck(this)
    }
}
