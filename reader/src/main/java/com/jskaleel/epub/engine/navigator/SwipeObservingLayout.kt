package com.jskaleel.epub.engine.navigator

import android.annotation.SuppressLint
import android.content.Context
import android.view.MotionEvent
import android.view.ViewConfiguration
import android.widget.FrameLayout

/**
 * Hosts the navigator and reports when the user starts swiping a page, so the reader can hide its bars. Readium
 * turns pages from its own touch handling and doesn't report swipes; this only watches the events and passes them
 * all on.
 */
@SuppressLint("ViewConstructor")
internal class SwipeObservingLayout(context: Context, private val onSwipe: () -> Unit) : FrameLayout(context) {
    private val detector = ViewConfiguration.get(context).let { config ->
        SwipeDetector(config.scaledTouchSlop.toFloat(), ViewConfiguration.getLongPressTimeout().toLong())
    }

    override fun dispatchTouchEvent(event: MotionEvent): Boolean {
        when (event.actionMasked) {
            MotionEvent.ACTION_DOWN -> detector.onDown(event.x, event.y, event.eventTime)
            MotionEvent.ACTION_MOVE -> if (detector.onMove(event.x, event.y, event.eventTime)) onSwipe()
            MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL, MotionEvent.ACTION_POINTER_DOWN -> detector.onUp()
        }
        return super.dispatchTouchEvent(event)
    }
}
