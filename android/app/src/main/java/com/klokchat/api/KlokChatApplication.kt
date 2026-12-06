package com.klokchat.api

import android.app.Application
import com.klokchat.api.di.AppContainer

class KlokChatApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(applicationContext)
    }
}
