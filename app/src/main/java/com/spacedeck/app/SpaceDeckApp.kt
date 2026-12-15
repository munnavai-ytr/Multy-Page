package com.spacedeck.app

import android.app.Application
import android.os.StrictMode
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class SpaceDeckApp : Application() {

    override fun onCreate() {
        if (BuildConfig.DEBUG) {
            StrictMode.setThreadPolicy(
                StrictMode.ThreadPolicy.Builder()
                    .detectDiskReads()
                    .detectDiskWrites()
                    .detectNetwork()
                    .penaltyLog()
                    .build()
            )
            StrictMode.setVmPolicy(
                StrictMode.VmPolicy.Builder()
                    .detectLeakedClosableObjects()
                    .detectLeakedSqlLiteObjects()
                    .penaltyLog()
                    .build()
            )
        }
        super.onCreate()
    }

    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        trimListeners.forEach { it(level) }
    }

    companion object {
        /** App-level onTrimMemory -> SessionManager, without leaking either side. */
        private val trimListeners = mutableListOf<(Int) -> Unit>()

        fun registerTrimListener(listener: (Int) -> Unit) {
            trimListeners.add(listener)
        }

        fun unregisterTrimListener(listener: (Int) -> Unit) {
            trimListeners.remove(listener)
        }
    }
}
