package com.jskaleel.epub.feature.reader

import android.app.NotificationManager
import android.app.NotificationManager.Policy
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class DoNotDisturbTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private val manager = context.getSystemService(NotificationManager::class.java)
    private val userPolicy = Policy(Policy.PRIORITY_CATEGORY_MESSAGES, 0, Policy.PRIORITY_SENDERS_STARRED, 0)

    @Before
    fun setUp() {
        shadowOf(manager).setNotificationPolicyAccessGranted(true)
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALL)
        manager.notificationPolicy = userPolicy
    }

    @Test
    fun `engage turns on priority mode that lets calls through`() {
        DoNotDisturb(context).engage()

        assertEquals(NotificationManager.INTERRUPTION_FILTER_PRIORITY, manager.currentInterruptionFilter)
        val policy = manager.notificationPolicy
        assertTrue(policy.priorityCategories and Policy.PRIORITY_CATEGORY_CALLS != 0)
        assertTrue(policy.priorityCategories and Policy.PRIORITY_CATEGORY_REPEAT_CALLERS != 0)
        assertEquals(Policy.PRIORITY_SENDERS_ANY, policy.priorityCallSenders)
    }

    @Test
    fun `release restores the user's filter and policy, even from a new instance`() {
        DoNotDisturb(context).engage()
        DoNotDisturb(context).release() // as after a process restart

        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
        assertEquals(userPolicy.priorityCategories, manager.notificationPolicy.priorityCategories)
        assertEquals(userPolicy.priorityMessageSenders, manager.notificationPolicy.priorityMessageSenders)
    }

    @Test
    fun `leaves dnd alone when the user already had it on`() {
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_NONE)
        val dnd = DoNotDisturb(context)

        dnd.engage()
        dnd.release()

        assertEquals(NotificationManager.INTERRUPTION_FILTER_NONE, manager.currentInterruptionFilter)
        assertEquals(userPolicy.priorityCategories, manager.notificationPolicy.priorityCategories)
    }

    @Test
    fun `does not switch off a mode the user picked while reading`() {
        val dnd = DoNotDisturb(context)
        dnd.engage()
        manager.setInterruptionFilter(NotificationManager.INTERRUPTION_FILTER_ALARMS)

        dnd.release()

        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALARMS, manager.currentInterruptionFilter)
    }

    @Test
    fun `does nothing without access`() {
        shadowOf(manager).setNotificationPolicyAccessGranted(false)
        DoNotDisturb(context).engage()

        assertEquals(NotificationManager.INTERRUPTION_FILTER_ALL, manager.currentInterruptionFilter)
    }
}
