/*
 * DI qualifiers. Dispatchers are injected rather than referenced statically so that
 * every use case and repository can be driven by a test dispatcher in unit tests
 * (Dependency Inversion applied to threading).
 */
package com.jskaleel.reader.di

import javax.inject.Qualifier

@Retention(AnnotationRetention.BINARY)
@Qualifier
annotation class IoDispatcher

@Retention(AnnotationRetention.BINARY)
@Qualifier
annotation class DefaultDispatcher

@Retention(AnnotationRetention.BINARY)
@Qualifier
annotation class MainDispatcher

/** Directory the reader may copy source EPUBs into (e.g. asset:// -> cache) before opening. */
@Retention(AnnotationRetention.BINARY)
@Qualifier
annotation class ReaderCacheDir
