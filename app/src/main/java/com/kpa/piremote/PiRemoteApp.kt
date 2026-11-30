package com.kpa.piremote

import android.app.Application
import com.kpa.piremote.config.AppConfigRepository

class PiRemoteApp : Application() {

    lateinit var configRepo: AppConfigRepository
        private set

    override fun onCreate() {
        super.onCreate()
        configRepo = AppConfigRepository(this)
    }
}
