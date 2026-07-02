package com.jskaleel.reader.di

import com.jskaleel.reader.data.navigator.AndroidTtsControllerFactory
import com.jskaleel.reader.domain.navigator.TtsControllerFactory
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class TtsModule {

    @Binds
    @Singleton
    abstract fun bindTtsControllerFactory(
        impl: AndroidTtsControllerFactory,
    ): TtsControllerFactory
}
