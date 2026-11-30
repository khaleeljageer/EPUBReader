package com.jskaleel.epub.session

import dagger.Binds
import dagger.Module
import dagger.hilt.InstallIn
import dagger.hilt.android.components.ActivityRetainedComponent

@Module
@InstallIn(ActivityRetainedComponent::class)
internal abstract class SessionModule {
    @Binds
    abstract fun bindReaderSession(impl: DefaultReaderSession): ReaderSession
}
