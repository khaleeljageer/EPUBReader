package com.jskaleel.epub.baselineprofile

import androidx.benchmark.macro.junit4.BaselineProfileRule
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

private const val PACKAGE = "com.example.sampleepub"
private const val TIMEOUT_MS = 10_000L
private const val MAX_BACK_PRESSES = 3
private const val READER_TOP_BAR_ITEM = "Appearance settings"

/** A bundled sample book that is always in the sample app (see MainActivity.SAMPLE_BOOKS). */
private const val SAMPLE_BOOK = "november_2026"

/**
 * The reader's critical paths: open a book, turn pages, and open Appearance, Contents and Search. The generated
 * profile is filtered to `com.jskaleel.epub.**` and shipped inside the `:reader` library.
 */
@RunWith(AndroidJUnit4::class)
class ReaderBaselineProfile {
    @get:Rule
    val rule = BaselineProfileRule()

    @Test
    fun generate() = rule.collect(packageName = PACKAGE, includeInStartupProfile = false) {
        pressHome()
        startActivityAndWait()
        device.openBook()
        device.turnPages(6)
        device.openAndClose("Appearance settings") {
            device.findObject(By.desc("Increase font size"))?.click()
            device.waitForIdle()
            device.findObject(By.desc("Decrease font size"))?.click()
        }
        device.openAndClose("Table of contents") {
            device.findObject(By.textStartsWith("Bookmarks"))?.click()
            device.waitForIdle()
            device.findObject(By.text("Contents"))?.click()
        }
        device.openAndClose("Search in book") {
            device.findObject(By.focused(true))?.text = "the"
            device.wait(Until.hasObject(By.textContains("result")), TIMEOUT_MS)
        }
        device.turnPages(4)
        device.pressBack()
    }
}

private fun UiDevice.openBook() {
    val book = checkNotNull(wait(Until.findObject(By.text(SAMPLE_BOOK)), TIMEOUT_MS)) { "Sample book not found" }
    book.click()
    checkNotNull(wait(Until.findObject(By.desc("Table of contents")), TIMEOUT_MS)) { "Reader didn't open" }
    // Let Readium lay out the first page.
    waitForIdle()
    Thread.sleep(1_500)
}

private fun UiDevice.turnPages(count: Int) {
    repeat(count) {
        swipe(displayWidth * 8 / 10, displayHeight / 2, displayWidth * 2 / 10, displayHeight / 2, 12)
        waitForIdle()
        Thread.sleep(400)
    }
}

/** Shows the reader bars if they're hidden, opens [description], runs [block] and goes back to the reader. */
private fun UiDevice.openAndClose(description: String, block: () -> Unit) {
    if (!hasObject(By.desc(description))) {
        click(displayWidth / 2, displayHeight / 2)
        wait(Until.hasObject(By.desc(description)), TIMEOUT_MS)
    }
    findObject(By.desc(description))?.click()
    waitForIdle()
    Thread.sleep(800)
    block()
    waitForIdle()
    // Back closes the keyboard first on Search; stop as soon as the reader's top bar is back.
    repeat(MAX_BACK_PRESSES) {
        if (hasObject(By.desc(READER_TOP_BAR_ITEM))) return
        pressBack()
        wait(Until.hasObject(By.desc(READER_TOP_BAR_ITEM)), 1_500)
    }
}
