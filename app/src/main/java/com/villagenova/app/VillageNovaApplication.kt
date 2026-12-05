package com.villagenova.app

import android.app.Application
import com.villagenova.app.data.repository.AppContainer

/**
 * Custom [Application] entry point holding the shared [AppContainer].
 */
class VillageNovaApplication : Application() {
    lateinit var appContainer: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        appContainer = AppContainer(this)
    }
}
