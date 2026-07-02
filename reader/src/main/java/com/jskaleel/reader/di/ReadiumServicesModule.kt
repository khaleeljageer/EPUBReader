package com.jskaleel.reader.di

import android.content.Context
import com.jskaleel.reader.data.engine.ReadiumServices
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object ReadiumServicesModule {

    @Provides
    @Singleton
    fun provideReadiumServices(@ApplicationContext context: Context): ReadiumServices =
        ReadiumServices(context)
}
