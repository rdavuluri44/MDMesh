package com.mdmesh.agent

import androidx.core.view.WindowCompat
import com.mdmesh.policy.homescreen.HomeLook
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/**
 * The one-page home has no band of another colour at the top or bottom: on Android 13 (opaque bars) the status and
 * navigation bars take the page's colour, with light icons on the dark grey, and the page is drawn edge to edge.
 */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class OnePageHomeBarsTest {

    @Test
    @Suppress("DEPRECATION")
    fun `status and navigation bars take the page colour`() {
        val activity = Robolectric.buildActivity(OnePageHomeActivity::class.java).setup().get()
        val window = activity.window
        assertEquals(HomeLook.DEFAULT_BACKGROUND, window.statusBarColor)
        assertEquals(HomeLook.DEFAULT_BACKGROUND, window.navigationBarColor)
        assertFalse(window.isNavigationBarContrastEnforced)
        val bars = WindowCompat.getInsetsController(window, window.decorView)
        assertFalse(bars.isAppearanceLightStatusBars)
        assertFalse(bars.isAppearanceLightNavigationBars)
    }
}
