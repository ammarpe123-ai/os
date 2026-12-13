package com.path.player.app

import android.app.Application

/**
 * Process-scoped composition root.
 *
 * The task dispatcher is intentionally shared across activities and services;
 * do not construct another dispatcher for each screen or configuration change.
 */
class OsApplication : Application() {
    val container: OsAppContainer by lazy(LazyThreadSafetyMode.SYNCHRONIZED) {
        OsAppContainer(applicationContext)
    }
}
