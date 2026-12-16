package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.screenlock.ScreenLockControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOutcome
import com.mdmesh.proto.ConfigScreenLock
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ScreenLockSectionTest {
    private class FakeControl : ScreenLockControl {
        var required: String? = null
        var personHasLock = true
        override fun set(requirement: String): PolicyOutcome {
            if (ScreenLockControl.rule(requirement) == null) return PolicyOutcome.Unsupported
            required = requirement
            return if (personHasLock) PolicyOutcome.Applied else PolicyOutcome.Deferred("waiting for the person")
        }
        override fun clear(): PolicyOutcome = PolicyOutcome.Applied.also { required = null }
    }

    private val control = FakeControl()
    private val store = InMemoryConfigStateStore()
    private val applier = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(ScreenLockSection(control)))

    @Test fun `requires a 6-digit PIN or a password and reports it applied`() = runTest {
        for ((i, req) in listOf("pin6", "password").withIndex()) {
            val r = applier.apply(ConfigApplyPayload(revision = "l$i", screenLock = ConfigScreenLock(req)))
            assertEquals(mapOf("screenLock" to ConfigOutcome.APPLIED), r.outcomes)
            assertEquals(req, control.required)
        }
    }

    @Test fun `a lock the person hasn't set yet is deferred, and the document is still saved`() = runTest {
        control.personHasLock = false
        val r = applier.apply(ConfigApplyPayload(revision = "d", screenLock = ConfigScreenLock("pin6")))
        assertTrue(r.outcomes.getValue("screenLock").startsWith("deferred"))
        assertEquals("d", store.revision())
    }

    @Test fun `an unknown requirement is unsupported`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "u", screenLock = ConfigScreenLock("face")))
        assertEquals(ConfigOutcome.UNSUPPORTED, r.outcomes["screenLock"])
        assertNull(control.required)
    }

    @Test fun `Not managed lifts a requirement an earlier document set`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "s1", screenLock = ConfigScreenLock("password")))
        val r = applier.apply(ConfigApplyPayload(revision = "s2"))
        assertNull(control.required)
        assertFalse(r.outcomes.containsKey("screenLock"))
    }

    @Test fun `the rules are a 6-digit numeric-complex PIN and an 8-character alphanumeric password`() {
        assertEquals(6, ScreenLockControl.rule("pin6")?.second)
        assertEquals(8, ScreenLockControl.rule("password")?.second)
        assertNull(ScreenLockControl.rule("none"))
    }
}
