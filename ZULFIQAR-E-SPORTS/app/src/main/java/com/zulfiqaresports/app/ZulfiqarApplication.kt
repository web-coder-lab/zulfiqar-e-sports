package com.zulfiqaresports.app

import android.app.Application

class ZulfiqarApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppRuntime.configureSync(this)
    }
}
