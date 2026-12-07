package com.zulfiqaresports.app.sync.worker

import com.zulfiqaresports.app.sync.data.SyncRepository

/** Configure once from Application.onCreate() using real Room/API dependencies. */
object SyncRuntime {
    @Volatile var repository: SyncRepository? = null
}
