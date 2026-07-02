package com.example.sampleepub

import android.app.Application
import com.jskaleel.reader.api.EpubReaderEntryPoint
import com.jskaleel.reader.store.InMemoryReaderStore

class SampleApplication: Application() {

    override fun onCreate() {
        super.onCreate()
        EpubReaderEntryPoint.storeProvider = { InMemoryReaderStore() }  // or your Room impl
    }
}