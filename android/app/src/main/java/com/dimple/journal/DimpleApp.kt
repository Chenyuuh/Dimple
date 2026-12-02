package com.dimple.journal

import android.app.Application
import com.dimple.journal.work.Notifications

class DimpleApp : Application() {

    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        Notifications.ensureChannel(this)
    }
}
