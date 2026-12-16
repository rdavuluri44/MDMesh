package com.mdmesh.core.config

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.systemupdate.SystemUpdateControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigSystemUpdate

/**
 * The OS update policy (`systemUpdate`). Absent = not managed: a policy an earlier document set is cleared, so the
 * device installs updates as it would unmanaged. Without a [control] (no Device Owner wiring) it is unsupported.
 */
class SystemUpdateSection(private val control: SystemUpdateControl?) : ValueSection<ConfigSystemUpdate>(NAME) {
    override fun desired(doc: ConfigApplyPayload): ConfigSystemUpdate? = doc.systemUpdate

    override fun set(value: ConfigSystemUpdate): PolicyOutcome =
        control?.set(value.policy, value.windowStart, value.windowEnd) ?: PolicyOutcome.Unsupported

    override fun release(): PolicyOutcome? = control?.clear()

    companion object {
        const val NAME = "systemUpdate"
    }
}
