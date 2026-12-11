package com.sajeev.launcher

import android.app.Application

class LauncherApp : Application() {
    override fun onCreate() {
        super.onCreate()
        P.init(this)
        Repo.init(this)
    }
}
