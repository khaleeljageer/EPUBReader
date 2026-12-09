package com.jskaleel.epub.engine.tts

import com.jskaleel.epub.EpubListeningCatalog
import dagger.Binds
import dagger.BindsOptionalOf
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class TtsModule {
    @Binds
    abstract fun bindReadAloud(impl: TtsController): ReadAloud

    @Binds
    abstract fun bindVoiceCatalog(impl: AndroidVoiceCatalog): VoiceCatalog

    /** The host app's books for cars; optional (see [EpubListeningCatalog]). */
    @BindsOptionalOf
    abstract fun optionalListeningCatalog(): EpubListeningCatalog
}

/** Lets [com.jskaleel.epub.EpubReader.listen] reach the starter outside injected classes. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface ListenEntryPoint {
    fun listenStarter(): ListenStarter
}
