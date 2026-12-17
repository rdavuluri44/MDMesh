package com.mdmesh.core.device

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AgentTasksTest {
    private val roots =
        setOf("com.mdmesh.agent.LaunchActivity", "com.mdmesh.agent.provisioning.AdminPolicyComplianceActivity")

    @Test fun `a task with no activity left is a blank card`() {
        assertTrue(AgentTasks.blank("com.mdmesh.agent.StatusActivity", 0, roots))
        assertTrue(AgentTasks.blank(null, 0, roots))
    }

    @Test fun `a task rooted at a screen that never draws is a blank card`() {
        assertTrue(AgentTasks.blank("com.mdmesh.agent.provisioning.AdminPolicyComplianceActivity", 1, roots))
    }

    @Test fun `a live screen the person sees stays`() {
        assertFalse(AgentTasks.blank("com.mdmesh.agent.StatusActivity", 1, roots))
    }
}
