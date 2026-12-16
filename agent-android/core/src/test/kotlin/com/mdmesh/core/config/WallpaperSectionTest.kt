package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wallpaper.WallpaperControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOutcome
import com.mdmesh.proto.ConfigWallpaper
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WallpaperSectionTest {
    private class FakeControl : WallpaperControl {
        val set = mutableMapOf<String, Int>()
        var lockRefused = false
        override fun set(screen: String, argb: Int): PolicyOutcome {
            if (screen == WallpaperControl.LOCK && lockRefused) return PolicyOutcome.Failed("refused")
            set[screen] = argb
            return PolicyOutcome.Applied
        }
    }

    private val control = FakeControl()
    private val store = InMemoryConfigStateStore()
    private val applier = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(WallpaperSection(control)))

    @Test fun `sets the home and the lock screen and reports each`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "w1", wallpaper = ConfigWallpaper("#2E2E2E")))
        assertEquals(
            mapOf("wallpaper.home" to ConfigOutcome.APPLIED, "wallpaper.lock" to ConfigOutcome.APPLIED),
            r.outcomes,
        )
        assertEquals(0xFF2E2E2E.toInt(), control.set["home"])
        assertEquals(0xFF2E2E2E.toInt(), control.set["lock"])
    }

    @Test fun `a refused lock screen is reported on its own`() = runTest {
        control.lockRefused = true
        val r = applier.apply(ConfigApplyPayload(revision = "w2", wallpaper = ConfigWallpaper("#2E2E2E")))
        assertEquals(ConfigOutcome.APPLIED, r.outcomes["wallpaper.home"])
        assertTrue(r.outcomes.getValue("wallpaper.lock").startsWith("failed"))
    }

    @Test fun `not a colour is unsupported, nothing set`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "w3", wallpaper = ConfigWallpaper("grey")))
        assertEquals(ConfigOutcome.UNSUPPORTED, r.outcomes["wallpaper.home"])
        assertTrue(control.set.isEmpty())
    }

    @Test fun `not managed leaves the wallpaper as it is`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "s1", wallpaper = ConfigWallpaper("#112233")))
        control.set.clear()
        val r = applier.apply(ConfigApplyPayload(revision = "s2"))
        assertTrue(r.outcomes.keys.none { it.startsWith("wallpaper") })
        assertTrue(control.set.isEmpty())
    }

    @Test fun `parses only #RRGGBB, as an opaque colour`() {
        assertEquals(0xFF2E2E2E.toInt(), WallpaperControl.parse("#2e2e2e"))
        assertNull(WallpaperControl.parse("#2E2E2E2E"))
        assertNull(WallpaperControl.parse("2E2E2E"))
    }
}
