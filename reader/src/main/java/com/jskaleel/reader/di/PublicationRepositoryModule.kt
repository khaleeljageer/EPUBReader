package com.jskaleel.reader.di

import com.jskaleel.reader.data.engine.PublicationRepositoryImpl
import com.jskaleel.reader.domain.repository.PublicationRepository
import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
abstract class PublicationRepositoryModule {

    @Binds
    @Singleton
    abstract fun bindPublicationRepository(
        impl: PublicationRepositoryImpl,
    ): PublicationRepository
}
