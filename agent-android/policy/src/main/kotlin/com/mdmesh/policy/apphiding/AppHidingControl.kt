package com.mdmesh.policy.apphiding

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.provider.Settings
import android.telecom.TelecomManager
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wifi.DpmHandle

/**
 * Hides apps from the person (`DevicePolicyManager.setApplicationHidden`, Device Owner): a hidden app stays installed
 * with its data but can't be seen, opened or updated until shown again. For the `hiddenApps` section.
 */
interface AppHidingControl {
    fun hide(pkg: String): PolicyOutcome
    fun show(pkg: String): PolicyOutcome

    companion object {
        /** The Play Store, hidden by the configuration's "Play Store: Hide". */
        const val PLAY_STORE = "com.android.vending"
        private val PACKAGE = Regex("[A-Za-z][A-Za-z0-9_]*(\\.[A-Za-z][A-Za-z0-9_]*)+")
        private const val MAX_PACKAGE_LENGTH = 255
        fun isPackageName(pkg: String) = pkg.length <= MAX_PACKAGE_LENGTH && PACKAGE.matches(pkg)
    }
}

/**
 * [AppHidingControl] on the device. Never hides an app the device needs: this agent, Settings, and the launcher,
 * phone app and keyboard in use ([essential]); those are deferred, not failed, so the rest of the document applies.
 */
class DpmAppHidingControl(
    private val handle: DpmHandle,
    private val context: Context,
    private val isDeviceOwner: () -> Boolean,
) : AppHidingControl {

    override fun hide(pkg: String): PolicyOutcome = when {
        !isDeviceOwner() || !AppHidingControl.isPackageName(pkg) -> PolicyOutcome.Unsupported
        else -> runCatching {
            when {
                pkg in essential() -> PolicyOutcome.Deferred("$pkg is needed by the device: not hidden")
                !installed(pkg) -> PolicyOutcome.Deferred("$pkg is not installed")
                else -> {
                    handle.dpm.setApplicationHidden(handle.admin, pkg, true)
                    if (handle.dpm.isApplicationHidden(handle.admin, pkg)) PolicyOutcome.Applied
                    else PolicyOutcome.Deferred("Android refused to hide $pkg")
                }
            }
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setApplicationHidden($pkg) failed") }
    }

    override fun show(pkg: String): PolicyOutcome {
        if (!isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            handle.dpm.setApplicationHidden(handle.admin, pkg, false)
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setApplicationHidden($pkg, false) failed") }
    }

    /** Hidden apps count as installed (MATCH_UNINSTALLED_PACKAGES): a re-apply must not report them missing. */
    private fun installed(pkg: String): Boolean = runCatching {
        context.packageManager.getPackageInfo(pkg, PackageManager.MATCH_UNINSTALLED_PACKAGES); true
    }.getOrDefault(false)

    private fun essential(): Set<String> {
        val pm = context.packageManager
        val home = pm.resolveActivity(Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME), 0)
            ?.activityInfo?.packageName
        val dialer = runCatching { context.getSystemService(TelecomManager::class.java)?.defaultDialerPackage }
            .getOrNull()
        val keyboard = runCatching {
            Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
                ?.substringBefore('/')
        }.getOrNull()
        val settings = pm.resolveActivity(Intent(Settings.ACTION_SETTINGS), 0)?.activityInfo?.packageName
        return setOfNotNull(context.packageName, home, dialer, keyboard, settings, "com.android.settings")
    }
}
