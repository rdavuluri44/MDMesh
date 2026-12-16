package com.mdmesh.policy.screenlock

import android.app.admin.DevicePolicyManager
import android.os.Build
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wifi.DpmHandle

/**
 * The screen lock the device must have (`screenLock` section of config.apply), Device Owner only.
 * [PIN6]: a PIN of at least 6 digits without repeats or sequences; [PASSWORD]: at least 8 characters with letters and
 * digits. Set with `setPasswordQuality` and `setPasswordMinimumLength`, which a Device Owner may still use on
 * Android 12+ (password complexity can't say "6 digits": MEDIUM allows 4, HIGH asks for 8).
 */
interface ScreenLockControl {
    /** Sets [requirement] and reads it back; deferred while the person's current lock doesn't meet it yet. */
    fun set(requirement: String): PolicyOutcome

    /** Lifts the requirement; the lock the person has stays. */
    fun clear(): PolicyOutcome

    companion object {
        const val PIN6 = "pin6"
        const val PASSWORD = "password"
        const val PIN_LENGTH = 6
        const val PASSWORD_LENGTH = 8

        /** The (quality, minimum length) for [requirement], or null for one this agent doesn't know. */
        fun rule(requirement: String): Pair<Int, Int>? = when (requirement) {
            PIN6 -> DevicePolicyManager.PASSWORD_QUALITY_NUMERIC_COMPLEX to PIN_LENGTH
            PASSWORD -> DevicePolicyManager.PASSWORD_QUALITY_ALPHANUMERIC to PASSWORD_LENGTH
            else -> null
        }
    }
}

/**
 * [ScreenLockControl] on the device's DevicePolicyManager. [prompt] asks the person to set a lock that meets the
 * requirement (a notification opening ACTION_SET_NEW_PASSWORD): Android doesn't ask by itself.
 */
class DpmScreenLockControl(
    private val handle: DpmHandle,
    private val isDeviceOwner: () -> Boolean,
    private val prompt: (String) -> Unit,
    private val sdkInt: Int = Build.VERSION.SDK_INT,
) : ScreenLockControl {

    @Suppress("DEPRECATION") // quality and length: the only way to require exactly 6 digits, still allowed to a DO
    override fun set(requirement: String): PolicyOutcome {
        val rule = ScreenLockControl.rule(requirement)
        if (rule == null || !isDeviceOwner()) return PolicyOutcome.Unsupported
        val (quality, length) = rule
        return runCatching {
            val dpm = handle.dpm
            if (sdkInt >= Build.VERSION_CODES.S &&
                dpm.requiredPasswordComplexity != DevicePolicyManager.PASSWORD_COMPLEXITY_NONE
            ) {
                dpm.requiredPasswordComplexity = DevicePolicyManager.PASSWORD_COMPLEXITY_NONE // can't hold both
            }
            dpm.setPasswordQuality(handle.admin, quality)
            dpm.setPasswordMinimumLength(handle.admin, length)
            val recorded = dpm.getPasswordQuality(handle.admin) == quality &&
                dpm.getPasswordMinimumLength(handle.admin) == length
            when {
                !recorded -> PolicyOutcome.Deferred("Screen lock: Android didn't record $requirement")
                dpm.isActivePasswordSufficient -> PolicyOutcome.Applied
                else -> {
                    prompt(requirement)
                    PolicyOutcome.Deferred("Screen lock: waiting for the person to set a $requirement lock")
                }
            }
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setPasswordQuality failed") }
    }

    @Suppress("DEPRECATION")
    override fun clear(): PolicyOutcome {
        if (!isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            handle.dpm.setPasswordMinimumLength(handle.admin, 0)
            handle.dpm.setPasswordQuality(handle.admin, DevicePolicyManager.PASSWORD_QUALITY_UNSPECIFIED)
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "clearing the screen lock requirement failed") }
    }
}
