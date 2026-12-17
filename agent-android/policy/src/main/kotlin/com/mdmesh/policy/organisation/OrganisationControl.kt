package com.mdmesh.policy.organisation

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wifi.DpmHandle

/**
 * The organisation's name (`organisation` section of config.apply), Device Owner only: setOrganizationName. Android
 * writes its own sentences with it, such as the lock screen's "This device belongs to <name>" and the managed-device
 * info in Settings; it has no call that changes those sentences, only the name in them.
 */
interface OrganisationControl {
    /** Sets [name] and reads it back. */
    fun set(name: String): PolicyOutcome

    /** Clears the name, so Android says "your organisation" again. */
    fun clear(): PolicyOutcome
}

/** [OrganisationControl] on the device's DevicePolicyManager. */
class DpmOrganisationControl(
    private val handle: DpmHandle,
    private val isDeviceOwner: () -> Boolean,
) : OrganisationControl {

    override fun set(name: String): PolicyOutcome {
        if (!isDeviceOwner() || name.isBlank()) return PolicyOutcome.Unsupported
        return runCatching {
            if (current() != name) handle.dpm.setOrganizationName(handle.admin, name)
            if (current() == name) {
                PolicyOutcome.Applied
            } else {
                PolicyOutcome.Failed("Organisation name: Android kept another name")
            }
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setOrganizationName failed") }
    }

    override fun clear(): PolicyOutcome {
        if (!isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            if (current() != null) handle.dpm.setOrganizationName(handle.admin, null)
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "clearing the organisation name failed") }
    }

    private fun current(): String? =
        handle.dpm.getOrganizationName(handle.admin)?.toString()?.takeIf { it.isNotEmpty() }
}
