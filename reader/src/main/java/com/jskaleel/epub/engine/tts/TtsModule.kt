package com.jskaleel.epub.engine.tts

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TtsModule {
    @Binds
    abstract fun bindReadAloud(impl: TtsController): ReadAloud

    @Binds
    abstract fun bindVoiceCatalog(impl: AndroidVoiceCatalog): VoiceCatalog
}
