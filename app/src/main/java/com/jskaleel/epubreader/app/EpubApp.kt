package com.jskaleel.epubreader.app

import android.app.Application
import dagger.hilt.android.HiltAndroidApp

/**
 * Created by Khaleel Jageer on 27/11/22.
 */
@HiltAndroidApp
class EpubApp : Application() {
    override fun onCreate() {
        super.onCreate()

    }
}