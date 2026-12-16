package com.mdmesh.policy.systemupdate

import android.app.admin.SystemUpdatePolicy
import android.os.Build
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wifi.DpmHandle

/**
 * The OS update policy (`DevicePolicyManager.setSystemUpdatePolicy`, Device Owner, API 23+): how the device installs
 * system updates. Only a configuration sets it (the `systemUpdate` section of config.apply); no command does.
 */
interface SystemUpdateControl {
    /**
     * Sets [policy] ([AUTOMATIC], [WINDOWED] with [windowStart] and [windowEnd] in minutes after local midnight, or
     * [POSTPONE]) and reads it back. A policy this agent doesn't know, or a window out of range, is unsupported.
     */
    fun set(policy: String, windowStart: Int?, windowEnd: Int?): PolicyOutcome

    /** Clears the policy: the device installs updates as it would unmanaged. */
    fun clear(): PolicyOutcome

    companion object {
        const val AUTOMATIC = "automatic"
        const val WINDOWED = "windowed"
        const val POSTPONE = "postpone"
        const val LAST_MINUTE = 1439

        /** Whether [policy] with this window is one Android accepts. Pure, for the JVM tests. */
        fun isValid(policy: String, windowStart: Int?, windowEnd: Int?): Boolean = when (policy) {
            AUTOMATIC, POSTPONE -> true
            WINDOWED -> windowStart != null && windowEnd != null && windowStart != windowEnd &&
                windowStart in 0..LAST_MINUTE && windowEnd in 0..LAST_MINUTE
            else -> false
        }
    }
}

/**
 * [SystemUpdateControl] on the device's [DevicePolicyManager][android.app.admin.DevicePolicyManager]. Device Owner is
 * checked at each call: it turns true partway through QR provisioning, after this object may have been built.
 */
class DpmSystemUpdateControl(
    private val handle: DpmHandle,
    private val isDeviceOwner: () -> Boolean,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) : SystemUpdateControl {

    override fun set(policy: String, windowStart: Int?, windowEnd: Int?): PolicyOutcome {
        val usable = sdkInt >= Build.VERSION_CODES.M && SystemUpdateControl.isValid(policy, windowStart, windowEnd)
        if (!usable || !isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            val wanted = when (policy) {
                SystemUpdateControl.AUTOMATIC -> SystemUpdatePolicy.createAutomaticInstallPolicy()
                SystemUpdateControl.POSTPONE -> SystemUpdatePolicy.createPostponeInstallPolicy()
                else -> SystemUpdatePolicy.createWindowedInstallPolicy(windowStart!!, windowEnd!!)
            }
            handle.dpm.setSystemUpdatePolicy(handle.admin, wanted)
            val now = handle.dpm.systemUpdatePolicy
            val same = now != null && now.policyType == wanted.policyType &&
                (wanted.policyType != SystemUpdatePolicy.TYPE_INSTALL_WINDOWED ||
                    (now.installWindowStart == windowStart && now.installWindowEnd == windowEnd))
            if (same) PolicyOutcome.Applied else PolicyOutcome.Deferred("System updates: Android didn't record $policy")
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setSystemUpdatePolicy failed") }
    }

    override fun clear(): PolicyOutcome {
        if (sdkInt < Build.VERSION_CODES.M || !isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            handle.dpm.setSystemUpdatePolicy(handle.admin, null)
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "clearing the system update policy failed") }
    }
}
