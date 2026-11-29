package com.jskaleel.epub.engine

import com.jskaleel.epub.EpubLibrary
import dagger.Binds
import dagger.Module
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent

@Module
@InstallIn(SingletonComponent::class)
internal abstract class LibraryModule {
    @Binds
    abstract fun bindEpubLibrary(impl: DefaultEpubLibrary): EpubLibrary
}

/** Lets [com.jskaleel.epub.EpubReader.library] reach the library outside injected classes. */
@EntryPoint
@InstallIn(SingletonComponent::class)
internal interface LibraryEntryPoint {
    fun epubLibrary(): EpubLibrary
}
