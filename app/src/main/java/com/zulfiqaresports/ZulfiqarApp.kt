package com.zulfiqaresports

import android.app.Application
import com.zulfiqaresports.data.ZfqRepository

class ZulfiqarApp : Application() {
    lateinit var repository: ZfqRepository
        private set

    override fun onCreate() {
        super.onCreate()
        repository = ZfqRepository(this)
    }
}
