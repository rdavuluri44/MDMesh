package com.mdmesh.policy.organisation

import android.content.SharedPreferences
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

/**
 * [OrganisationControl] on the device's DevicePolicyManager. Android reads the name back only to a managed profile's
 * owner (getOrganizationName refuses a Device Owner: "Calling user is not authorized"; getDeviceOwnerOrganizationName
 * is a system API), so a setOrganizationName without an error counts as applied. The name last written is kept in
 * [prefs], so an unchanged name is not written again at every apply.
 */
class DpmOrganisationControl(
    private val handle: DpmHandle,
    private val isDeviceOwner: () -> Boolean,
    private val prefs: SharedPreferences,
) : OrganisationControl {

    override fun set(name: String): PolicyOutcome {
        if (!isDeviceOwner() || name.isBlank()) return PolicyOutcome.Unsupported
        return runCatching {
            if (prefs.getString(KEY, null) != name) {
                handle.dpm.setOrganizationName(handle.admin, name)
                prefs.edit().putString(KEY, name).apply()
            }
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setOrganizationName failed") }
    }

    override fun clear(): PolicyOutcome {
        if (!isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            handle.dpm.setOrganizationName(handle.admin, null)
            prefs.edit().remove(KEY).apply()
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "clearing the organisation name failed") }
    }

    companion object {
        const val PREFS = "organisation_name"
        private const val KEY = "written"
    }
}
