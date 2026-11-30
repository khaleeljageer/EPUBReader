package com.jskaleel.epub.data

/** Wall-clock time in epoch milliseconds; injected so tests can control it. */
internal fun interface Clock {
    fun now(): Long

    companion object {
        val System: Clock = Clock { java.lang.System.currentTimeMillis() }
    }
}
