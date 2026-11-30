package com.jskaleel.epub.engine.navigator

import androidx.fragment.app.Fragment
import androidx.fragment.app.FragmentFactory
import org.readium.r2.navigator.epub.EpubNavigatorFragment

/**
 * Installed on the reader activity's FragmentManager before `super.onCreate`. Readium's navigator fragment needs
 * the open publication to be constructed, so [delegate] is set once a book is open. Until then — e.g. when Android
 * restores fragments after process death — Readium's dummy factory is used and the stale fragment is removed.
 */
internal class ReaderFragmentFactory : FragmentFactory() {
    var delegate: FragmentFactory? = null

    private val dummy: FragmentFactory = EpubNavigatorFragment.createDummyFactory()

    override fun instantiate(classLoader: ClassLoader, className: String): Fragment =
        if (className == EpubNavigatorFragment::class.java.name) {
            (delegate ?: dummy).instantiate(classLoader, className)
        } else {
            super.instantiate(classLoader, className)
        }
}
