package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.homescreen.HomeScreenControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigHomeScreen
import com.mdmesh.proto.ConfigOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class HomeScreenSectionTest {
    private class FakeControl : HomeScreenControl {
        var home: String? = null
        var rows: List<List<String>> = emptyList()
        var hidden: List<String> = emptyList()
        var clears = 0
        override fun set(layout: String, rows: List<List<String>>, hiddenFromHome: List<String>): PolicyOutcome {
            if (layout != HomeScreenControl.ONE_PAGE) return PolicyOutcome.Unsupported
            home = layout
            this.rows = rows
            hidden = hiddenFromHome
            return PolicyOutcome.Applied
        }
        override fun clear(): PolicyOutcome = PolicyOutcome.Applied.also { home = null; clears++ }
    }

    private val control = FakeControl()
    private val store = InMemoryConfigStateStore()
    private val applier = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(HomeScreenSection(control)))

    @Test fun `one page is set and reported applied`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "h1", homeScreen = ConfigHomeScreen("onePage")))
        assertEquals(mapOf("homeScreen" to ConfigOutcome.APPLIED), r.outcomes)
        assertEquals("onePage", control.home)
    }

    @Test fun `the Home layout's rows go to the home, and a changed layout is set again`() = runTest {
        val rows = listOf(listOf("com.a", "com.b"), listOf("com.c"))
        val doc = ConfigHomeScreen("onePage", rows = rows)
        val r = applier.apply(ConfigApplyPayload(revision = "l1", homeScreen = doc))
        assertEquals(ConfigOutcome.APPLIED, r.outcomes["homeScreen"])
        assertEquals(rows, control.rows)
        applier.apply(ConfigApplyPayload(revision = "l2", homeScreen = ConfigHomeScreen("onePage")))
        assertEquals(emptyList<List<String>>(), control.rows)
        assertEquals(0, control.clears)
    }

    @Test fun `the apps hidden from home go to the home only`() = runTest {
        val doc = ConfigHomeScreen("onePage", hiddenFromHome = listOf("com.android.settings"))
        val r = applier.apply(ConfigApplyPayload(revision = "x1", homeScreen = doc))
        assertEquals(mapOf("homeScreen" to ConfigOutcome.APPLIED), r.outcomes)
        assertEquals(listOf("com.android.settings"), control.hidden)
    }

    @Test fun `a layout this agent doesn't know is unsupported`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "h2", homeScreen = ConfigHomeScreen("grid")))
        assertEquals(ConfigOutcome.UNSUPPORTED, r.outcomes["homeScreen"])
        assertNull(control.home)
    }

    @Test fun `not managed after one page gives HOME back, once`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "s1", homeScreen = ConfigHomeScreen("onePage")))
        val r = applier.apply(ConfigApplyPayload(revision = "s2"))
        assertFalse(r.outcomes.containsKey("homeScreen"))
        assertNull(control.home)
        assertEquals(1, control.clears)
        applier.apply(ConfigApplyPayload(revision = "s3"))
        assertEquals(1, control.clears)
    }

    @Test fun `never set, nothing is cleared`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "n1"))
        assertEquals(0, control.clears)
    }

    @Test fun `without a Device Owner control the section is unsupported`() = runTest {
        val bare = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(HomeScreenSection(null)))
        val r = bare.apply(ConfigApplyPayload(revision = "u", homeScreen = ConfigHomeScreen("onePage")))
        assertTrue(r.outcomes.getValue("homeScreen") == ConfigOutcome.UNSUPPORTED)
    }
}
