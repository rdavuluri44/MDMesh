package com.mdmesh.core.config

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.screenlock.ScreenLockControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigScreenLock

/**
 * The screen lock the device must have (`screenLock`). Absent = not managed: a requirement an earlier document set is
 * lifted (the person's lock stays). While the current lock doesn't meet it, deferred: the document is still saved.
 */
class ScreenLockSection(private val control: ScreenLockControl?) : ValueSection<ConfigScreenLock>(NAME) {
    override fun desired(doc: ConfigApplyPayload): ConfigScreenLock? = doc.screenLock

    override fun set(value: ConfigScreenLock): PolicyOutcome = control?.set(value.require) ?: PolicyOutcome.Unsupported

    override fun release(): PolicyOutcome? = control?.clear()

    companion object {
        const val NAME = "screenLock"
    }
}
