package com.jskaleel.epub.feature.reader

import android.app.NotificationManager
import android.app.NotificationManager.Policy
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.os.Build
import android.provider.Settings
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.edit
import androidx.lifecycle.compose.LifecycleStartEffect
import timber.log.Timber

/**
 * Keeps Do Not Disturb on while the Reader is started and [enabled]; turns it back off when the reader goes to the
 * background, closes, or the setting is switched off. Returning from the access screen turns it on at once.
 */
@Composable
internal fun DistractionFreeEffect(enabled: Boolean) {
    val context = LocalContext.current
    val dnd = remember(context) { DoNotDisturb(context) }
    LifecycleStartEffect(dnd, enabled) {
        if (enabled) dnd.engage() else dnd.release()
        onStopOrDispose { dnd.release() }
    }
}

/**
 * Distraction-free reading: silences notifications with the system's Do Not Disturb (priority only) while the
 * Reader is on screen. Calls (from anyone, plus repeat callers), alarms and media still come through, so read
 * aloud keeps playing.
 *
 * The reader only touches DND when the user had it off. It remembers that it turned DND on (and the policy it
 * replaced) in its own preferences, so [release] can put things back even after the process was killed, and it
 * leaves DND alone if the user changed it in the meantime.
 *
 * From Android 15 the system gives the reader its own DND rule ("FTE Books" in Settings → Modes) instead of
 * changing the global one; the calls here work the same on every version.
 */
internal class DoNotDisturb(context: Context) {
    private val appContext = context.applicationContext
    private val manager = appContext.getSystemService(NotificationManager::class.java)
    private val prefs: SharedPreferences = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    /** False on devices without DND access settings (some low-RAM / Go devices). */
    val isSupported: Boolean
        get() = manager != null && settingsIntent().resolveActivity(appContext.packageManager) != null

    /** True once the user allowed the app to change Do Not Disturb. */
    val hasAccess: Boolean get() = manager?.isNotificationPolicyAccessGranted == true

    /** Turns DND on for reading. No-op without access, or when DND is already on. */
    fun engage() {
        val nm = manager ?: return
        if (!hasAccess || prefs.getBoolean(KEY_ENGAGED, false)) return
        if (nm.currentInterruptionFilter != NotificationManager.INTERRUPTION_FILTER_ALL) return
        runCatching {
            val previous = nm.notificationPolicy
            prefs.edit(commit = true) {
                putBoolean(KEY_ENGAGED, true)
                putInt(KEY_CATEGORIES, previous.priorityCategories)
                putInt(KEY_CALL_SENDERS, previous.priorityCallSenders)
                putInt(KEY_MESSAGE_SENDERS, previous.priorityMessageSenders)
                putInt(KEY_VISUAL_EFFECTS, previous.suppressedVisualEffects)
            }
            nm.notificationPolicy = readingPolicy()
            nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_PRIORITY)
        }.onFailure {
            // SecurityException if access was revoked between the check and the call.
            Timber.w(it, "Could not turn on Do Not Disturb")
            prefs.edit(commit = true) { clear() }
        }
    }

    /** Undoes [engage]. Safe to call when it never ran, and after a process restart. */
    fun release() {
        val nm = manager ?: return
        if (!prefs.getBoolean(KEY_ENGAGED, false)) return
        if (hasAccess) {
            runCatching {
                nm.notificationPolicy = Policy(
                    prefs.getInt(KEY_CATEGORIES, 0),
                    prefs.getInt(KEY_CALL_SENDERS, Policy.PRIORITY_SENDERS_ANY),
                    prefs.getInt(KEY_MESSAGE_SENDERS, Policy.PRIORITY_SENDERS_ANY),
                    prefs.getInt(KEY_VISUAL_EFFECTS, 0),
                )
                // Only switch DND off if it is still the priority mode the reader set, not one the user picked.
                if (nm.currentInterruptionFilter == NotificationManager.INTERRUPTION_FILTER_PRIORITY) {
                    nm.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
                }
            }.onFailure { Timber.w(it, "Could not restore Do Not Disturb") }
        }
        prefs.edit(commit = true) { clear() }
    }

    /** Opens the system screen where the user allows DND access. Returns false if there is none. */
    fun requestAccess(context: Context): Boolean = try {
        context.startActivity(settingsIntent())
        true
    } catch (e: ActivityNotFoundException) {
        Timber.w(e, "No Do Not Disturb access settings on this device")
        false
    }

    private fun settingsIntent() = Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)

    private companion object {
        const val PREFS_NAME = "epub_reader_dnd"
        const val KEY_ENGAGED = "engaged"
        const val KEY_CATEGORIES = "categories"
        const val KEY_CALL_SENDERS = "call_senders"
        const val KEY_MESSAGE_SENDERS = "message_senders"
        const val KEY_VISUAL_EFFECTS = "visual_effects"

        /** Calls from anyone, repeat callers, alarms and media; silenced notifications don't pop up or light up. */
        @Suppress("DEPRECATION") // SUPPRESSED_EFFECT_SCREEN_ON is the only option before Android 9.
        fun readingPolicy(): Policy {
            var categories = Policy.PRIORITY_CATEGORY_CALLS or Policy.PRIORITY_CATEGORY_REPEAT_CALLERS
            var hidden = Policy.SUPPRESSED_EFFECT_SCREEN_ON
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                categories = categories or Policy.PRIORITY_CATEGORY_ALARMS or Policy.PRIORITY_CATEGORY_MEDIA
                hidden = Policy.SUPPRESSED_EFFECT_PEEK or Policy.SUPPRESSED_EFFECT_LIGHTS or
                    Policy.SUPPRESSED_EFFECT_FULL_SCREEN_INTENT or Policy.SUPPRESSED_EFFECT_AMBIENT
            }
            return Policy(categories, Policy.PRIORITY_SENDERS_ANY, Policy.PRIORITY_SENDERS_ANY, hidden)
        }
    }
}
