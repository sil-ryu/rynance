package com.rynance.app

import android.app.Application
import com.rynance.app.work.Notifications
import com.rynance.app.work.SyncScheduler

class RynanceApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.createChannel(this)
        SyncScheduler.schedulePeriodic(this)
    }
}
