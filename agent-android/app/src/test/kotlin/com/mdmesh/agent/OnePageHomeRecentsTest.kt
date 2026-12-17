package com.mdmesh.agent

import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.graphics.drawable.ColorDrawable
import androidx.test.core.app.ApplicationProvider
import com.mdmesh.policy.homescreen.HomeLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * Switching apps shows nothing white for the one-page home: its theme starts dark (starting window), it is not in
 * Recents, its window is the page's colour; and the agent itself is not one of the apps on the page.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OnePageHomeRecentsTest {

    private val context = ApplicationProvider.getApplicationContext<android.content.Context>()

    private fun info(): ActivityInfo = context.packageManager.getActivityInfo(
        android.content.ComponentName(context, OnePageHomeActivity::class.java),
        PackageManager.GET_META_DATA,
    )

    @Test fun `the home is not in Recents and starts dark`() {
        val info = info()
        assertTrue(info.flags and ActivityInfo.FLAG_EXCLUDE_FROM_RECENTS != 0)
        assertEquals(R.style.Theme_MdmAgent_OnePageHome, info.theme)
        val activity = Robolectric.buildActivity(OnePageHomeActivity::class.java).setup().get()
        val a = activity.theme.obtainStyledAttributes(intArrayOf(android.R.attr.windowBackground))
        assertEquals(HomeLook.DEFAULT_BACKGROUND, a.getColor(0, 0))
        a.recycle()
        assertEquals(HomeLook.DEFAULT_BACKGROUND, (activity.window.decorView.background as ColorDrawable).color)
    }

    @Test fun `the agent is not listed among the apps`() {
        val agent = context.packageName
        val shown = OnePageHomeActivity.shown(listOf("b.app", agent, "a.app", "b.app"), agent)
        assertEquals(listOf("b.app", "a.app"), shown)
    }

    @Test fun `apps hidden from home are not listed, the others are`() {
        val shown = OnePageHomeActivity.shown(
            listOf("com.android.settings", "com.samsung.android.dialer", "com.samsung.android.app.contacts"),
            context.packageName,
            setOf("com.android.settings", "com.samsung.android.app.contacts"),
        )
        assertEquals(listOf("com.samsung.android.dialer"), shown)
    }
}
