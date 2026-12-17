package com.mdmesh.core.config

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.homescreen.HomeScreenControl
import com.mdmesh.proto.ConfigApplyPayload
import com.mdmesh.proto.ConfigHomeScreen

/**
 * The agent's own home screen (`homeScreen`). Absent = not managed: a home an earlier document set gives HOME back to
 * the phone's own launcher.
 */
class HomeScreenSection(private val control: HomeScreenControl?) : ValueSection<ConfigHomeScreen>(NAME) {
    override fun desired(doc: ConfigApplyPayload): ConfigHomeScreen? = doc.homeScreen

    override fun set(value: ConfigHomeScreen): PolicyOutcome =
        control?.set(value.layout, value.rows, value.hiddenFromHome) ?: PolicyOutcome.Unsupported

    override fun release(): PolicyOutcome? = control?.clear()

    companion object {
        const val NAME = "homeScreen"
    }
}
