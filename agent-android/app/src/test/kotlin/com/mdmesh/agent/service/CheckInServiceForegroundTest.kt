package com.mdmesh.agent.service

import android.app.ForegroundServiceStartNotAllowedException
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/** When Android refuses the foreground, the service stops itself and isn't restarted; the agent's process goes on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34])
class CheckInServiceForegroundTest {
    private val intent = Intent(ApplicationProvider.getApplicationContext(), CheckInService::class.java)
    private val service = Robolectric.buildService(CheckInService::class.java, intent).create().get()

    @Test fun `a background start Android refuses stops the service`() {
        shadowOf(service).setThrowInStartForeground(ForegroundServiceStartNotAllowedException("not allowed"))
        assertEquals(Service.START_NOT_STICKY, service.onStartCommand(intent, 0, 1))
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test fun `a missing foreground-service permission stops the service`() {
        shadowOf(service).setThrowInStartForeground(SecurityException("FOREGROUND_SERVICE_SPECIAL_USE"))
        assertEquals(Service.START_NOT_STICKY, service.onStartCommand(intent, 0, 1))
        assertTrue(shadowOf(service).isStoppedBySelf)
    }

    @Test fun `an allowed start runs in the foreground as before`() {
        assertEquals(Service.START_STICKY, service.onStartCommand(intent, 0, 1))
        assertFalse(shadowOf(service).isStoppedBySelf)
        assertNotNull(shadowOf(service).lastForegroundNotification)
    }

    @Test fun `the foreground notification is as quiet as Android allows`() {
        val manager = service.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannel(NotificationChannel("mdm_checkin", "old", NotificationManager.IMPORTANCE_LOW))
        service.onStartCommand(intent, 0, 1)
        assertNull(manager.getNotificationChannel("mdm_checkin"))
        val channel = manager.getNotificationChannel("mdm_checkin_quiet")
        assertEquals(NotificationManager.IMPORTANCE_MIN, channel.importance)
        assertFalse(channel.canShowBadge())
        assertEquals(Notification.VISIBILITY_SECRET, channel.lockscreenVisibility)
        val n = shadowOf(service).lastForegroundNotification
        assertEquals("mdm_checkin_quiet", n.channelId)
        assertEquals(Notification.VISIBILITY_SECRET, n.visibility)
        @Suppress("DEPRECATION")
        assertEquals(Notification.PRIORITY_MIN, n.priority)
        assertFalse(n.extras.getBoolean(Notification.EXTRA_SHOW_WHEN, true))
    }
}
