package com.medai.assist

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

@HiltAndroidApp
class MedAIApplication : Application() {
    override fun onCreate() {
        super.onCreate()
    }
}
