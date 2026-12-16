package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.apphiding.AppHidingControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigHiddenApps
import com.mdmesh.proto.ConfigOutcome
import com.mdmesh.proto.KioskApplyPayload
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HiddenAppsSectionTest {
    private class FakeHiding(val hidden: MutableSet<String> = mutableSetOf()) : AppHidingControl {
        val installed = mutableSetOf(PLAY, STORE, "org.example.game")
        override fun hide(pkg: String): PolicyOutcome =
            if (pkg !in installed) PolicyOutcome.Deferred("$pkg is not installed")
            else PolicyOutcome.Applied.also { hidden += pkg }
        override fun show(pkg: String): PolicyOutcome = PolicyOutcome.Applied.also { hidden -= pkg }
    }

    private val hiding = FakeHiding()
    private val store = InMemoryConfigStateStore()
    private val applier = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(HiddenAppsSection(store, hiding)))
    private fun doc(rev: String, vararg pkgs: String) =
        ConfigApplyPayload(revision = rev, hiddenApps = ConfigHiddenApps(pkgs.toList()))

    @Test fun `hides each app, reports each, and records what it hid`() = runTest {
        val r = applier.apply(doc("h1", PLAY, STORE))
        val applied = mapOf("hiddenApps.$PLAY" to ConfigOutcome.APPLIED, "hiddenApps.$STORE" to ConfigOutcome.APPLIED)
        assertEquals(applied, r.outcomes)
        assertEquals(setOf(PLAY, STORE), hiding.hidden)
        assertEquals(setOf(PLAY, STORE), store.hiddenByConfig)
    }

    @Test fun `an app no longer listed is shown again, others stay hidden`() = runTest {
        applier.apply(doc("h1", PLAY, STORE))
        applier.apply(doc("h2", PLAY))
        assertEquals(setOf(PLAY), hiding.hidden)
        assertEquals(setOf(PLAY), store.hiddenByConfig)
    }

    @Test fun `Not managed shows again only what this section hid`() = runTest {
        hiding.hidden += "com.oem.setup" // hidden by the enrollment QR
        applier.apply(doc("h1", PLAY))
        applier.apply(ConfigApplyPayload(revision = "h2"))
        assertEquals(setOf("com.oem.setup"), hiding.hidden)
        assertTrue(store.hiddenByConfig.isEmpty())
    }

    @Test fun `the record outlives the documents, so a later document still shows the app again`() = runTest {
        applier.apply(doc("h1", PLAY))
        store.clear(); store.delivered = null // documents gone, the record stays
        applier.apply(doc("h2"))
        assertFalse(PLAY in hiding.hidden)
    }

    @Test fun `an app that isn't installed is deferred and does not block the document`() = runTest {
        val r = applier.apply(doc("h1", "org.example.missing"))
        assertTrue(r.outcomes.getValue("hiddenApps.org.example.missing").startsWith("deferred"))
        assertEquals("h1", store.revision())
    }

    @Test fun `an app in the configuration's kiosk is never hidden`() = runTest {
        val kiosk = KioskApplyPayload(allowedPackages = listOf("org.example.game"))
        val section = HiddenAppsSection(store, hiding)
        val hidden = ConfigHiddenApps(listOf("org.example.game", PLAY))
        val d = ConfigApplyPayload(revision = "k", kiosk = kiosk, hiddenApps = hidden)
        assertEquals(setOf("hiddenApps.$PLAY"), section.entries(d)!!.keys)
    }

    @Test fun `package names are checked before any hide`() {
        assertTrue(AppHidingControl.isPackageName(PLAY))
        assertFalse(AppHidingControl.isPackageName("vending"))
        assertFalse(AppHidingControl.isPackageName("com.x;rm"))
    }

    private companion object {
        const val PLAY = AppHidingControl.PLAY_STORE
        const val STORE = "com.sec.android.app.samsungapps"
    }
}
