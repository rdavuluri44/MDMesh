package com.mdmesh.core.config

import com.mdmesh.core.store.InMemoryConfigStateStore
import com.mdmesh.core.testing.fixedToggles
import com.mdmesh.core.testing.noKiosk
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.organisation.OrganisationControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigOrganisation
import com.mdmesh.proto.ConfigOutcome
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class OrganisationSectionTest {
    private class FakeControl : OrganisationControl {
        var name: String? = null
        var clears = 0
        override fun set(name: String): PolicyOutcome = PolicyOutcome.Applied.also { this.name = name }
        override fun clear(): PolicyOutcome = PolicyOutcome.Applied.also { name = null; clears++ }
    }

    private val control = FakeControl()
    private val applier =
        ConfigApplier(fixedToggles(), noKiosk(), InMemoryConfigStateStore(), listOf(OrganisationSection(control)))

    @Test fun `the name is set and reported applied`() = runTest {
        val r = applier.apply(ConfigApplyPayload(revision = "o1", organisation = ConfigOrganisation("Unformat")))
        assertEquals(mapOf("organisation" to ConfigOutcome.APPLIED), r.outcomes)
        assertEquals("Unformat", control.name)
    }

    @Test fun `a new name replaces the old one`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "o1", organisation = ConfigOrganisation("Old")))
        applier.apply(ConfigApplyPayload(revision = "o2", organisation = ConfigOrganisation("Unformat")))
        assertEquals("Unformat", control.name)
        assertEquals(0, control.clears)
    }

    @Test fun `not managed after a name clears it, once`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "o1", organisation = ConfigOrganisation("Unformat")))
        val r = applier.apply(ConfigApplyPayload(revision = "o2"))
        assertFalse(r.outcomes.containsKey("organisation"))
        assertNull(control.name)
        applier.apply(ConfigApplyPayload(revision = "o3"))
        assertEquals(1, control.clears)
    }

    @Test fun `never set, nothing is cleared`() = runTest {
        applier.apply(ConfigApplyPayload(revision = "n1"))
        assertEquals(0, control.clears)
    }

    @Test fun `without a Device Owner control the section is unsupported`() = runTest {
        val bare =
            ConfigApplier(fixedToggles(), noKiosk(), InMemoryConfigStateStore(), listOf(OrganisationSection(null)))
        val r = bare.apply(ConfigApplyPayload(revision = "u", organisation = ConfigOrganisation("Unformat")))
        assertEquals(ConfigOutcome.UNSUPPORTED, r.outcomes["organisation"])
    }
}
