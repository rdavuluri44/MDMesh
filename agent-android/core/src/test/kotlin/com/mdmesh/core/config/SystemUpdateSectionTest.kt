package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.systemupdate.SystemUpdateControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOutcome
import com.mdmesh.proto.ConfigSystemUpdate
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SystemUpdateSectionTest {
    private class FakeControl : SystemUpdateControl {
        var policy: Triple<String, Int?, Int?>? = null
        var refuse = false
        override fun set(policy: String, windowStart: Int?, windowEnd: Int?): PolicyOutcome = when {
            refuse -> PolicyOutcome.Failed("dpm said no")
            !SystemUpdateControl.isValid(policy, windowStart, windowEnd) -> PolicyOutcome.Unsupported
            else -> PolicyOutcome.Applied.also { this.policy = Triple(policy, windowStart, windowEnd) }
        }
        override fun clear(): PolicyOutcome = PolicyOutcome.Applied.also { policy = null }
    }

    private val control = FakeControl()
    private val store = InMemoryConfigStateStore()
    private val applier = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(SystemUpdateSection(control)))
    private val windowed = ConfigSystemUpdate("windowed", 22 * 60, 4 * 60)

    @Test fun `sets each policy and reports it applied`() = runTest {
        for ((i, section) in listOf(ConfigSystemUpdate("automatic"), windowed, ConfigSystemUpdate("postpone"))
            .withIndex()) {
            val r = applier.apply(ConfigApplyPayload(revision = "u$i", systemUpdate = section))
            assertEquals(mapOf("systemUpdate" to ConfigOutcome.APPLIED), r.outcomes)
            assertEquals(section.policy, control.policy?.first)
        }
        assertEquals("u2", store.revision())
    }

    @Test fun `a window that crosses midnight is kept as sent`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "w", systemUpdate = windowed))
        assertEquals(Triple("windowed", 1320, 240), control.policy)
    }

    @Test fun `an unknown policy or a bad window is unsupported and does not block the document`() = runTest {
        for ((i, bad) in listOf(ConfigSystemUpdate("never"), ConfigSystemUpdate("windowed", 60, 60),
            ConfigSystemUpdate("windowed", 0, 1440), ConfigSystemUpdate("windowed")).withIndex()) {
            val r = applier.apply(ConfigApplyPayload(revision = "b$i", systemUpdate = bad))
            assertEquals("$bad", ConfigOutcome.UNSUPPORTED, r.outcomes["systemUpdate"])
            assertEquals("b$i", store.revision())
        }
    }

    @Test fun `a refusal fails, so the document is not saved`() = runTest {
        control.refuse = true
        val r = applier.apply(ConfigApplyPayload(revision = "f", systemUpdate = windowed))
        assertTrue(ConfigOutcome.isFailed(r.outcomes.getValue("systemUpdate")))
        assertFalse(store.revision() == "f")
    }

    @Test fun `a document without the section clears the policy an earlier one set, and only then`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "s1", systemUpdate = ConfigSystemUpdate("automatic")))
        val r = applier.apply(ConfigApplyPayload(revision = "s2"))
        assertEquals(null, control.policy)
        assertFalse("a clear that worked is not reported", r.outcomes.containsKey("systemUpdate"))

        control.policy = Triple("automatic", null, null) // set by someone else: not ours to clear
        applier.apply(ConfigApplyPayload(revision = "s3"))
        assertEquals("automatic", control.policy?.first)
    }

    @Test fun `without a control it is unsupported`() = runTest {
        val r = ConfigApplier(fixedToggles(), noKiosk(), store, listOf(SystemUpdateSection(null)))
            .apply(ConfigApplyPayload(revision = "n", systemUpdate = windowed))
        assertEquals(ConfigOutcome.UNSUPPORTED, r.outcomes["systemUpdate"])
    }
}
