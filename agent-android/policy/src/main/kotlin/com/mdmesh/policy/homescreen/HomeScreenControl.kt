package com.mdmesh.policy.homescreen

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.PackageManager
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wifi.DpmHandle

/**
 * The agent's own home screen (`homeScreen` section of config.apply), Device Owner only. [ONE_PAGE]: every app the
 * person can use on one scrolling page, made the persistent preferred HOME, so the phone's own launcher can't be
 * chosen. No kiosk: apps open normally. Not with the kiosk, which has its own HOME claim.
 */
interface HomeScreenControl {
    /**
     * Makes the [layout] home the persistent HOME and reads back that HOME resolves to it. [rows] is the Home layout,
     * bottom row first (HomeRows); empty = every app alphabetical from the top. [hiddenFromHome]: apps the page leaves
     * out, which stay installed and usable.
     */
    fun set(
        layout: String,
        rows: List<List<String>> = emptyList(),
        hiddenFromHome: List<String> = emptyList(),
    ): PolicyOutcome

    /** Gives HOME back to the phone's own launcher. */
    fun clear(): PolicyOutcome

    companion object {
        const val ONE_PAGE = "onePage"
    }
}

/**
 * [HomeScreenControl] on the device. [home] is the agent's one-page HOME alias (disabled in the manifest, so the
 * phone never offers it unasked); [kioskHome] the kiosk's, whose claim this never clears. Android has no call to drop
 * one persistent preferred activity, only all of a package's, so [clear] leaves them alone while the kiosk holds HOME.
 */
class DpmHomeScreenControl(
    private val handle: DpmHandle,
    private val context: Context,
    private val isDeviceOwner: () -> Boolean,
    private val home: ComponentName,
    private val kioskHome: ComponentName,
) : HomeScreenControl {

    override fun set(layout: String, rows: List<List<String>>, hiddenFromHome: List<String>): PolicyOutcome = when {
        layout != HomeScreenControl.ONE_PAGE || !isDeviceOwner() -> PolicyOutcome.Unsupported
        enabled(kioskHome) -> PolicyOutcome.Deferred("Home screen: kiosk mode has the home screen")
        else -> runCatching {
            HomeLook.setRows(context, rows)
            HomeLook.setHidden(context, hiddenFromHome)
            claim()
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "claiming HOME failed") }
    }

    private fun claim(): PolicyOutcome {
        setEnabled(home, true)
        if (resolvedHome() != home) handle.dpm.addPersistentPreferredActivity(handle.admin, homeFilter(), home)
        val now = resolvedHome()
        return if (now == home) {
            PolicyOutcome.Applied
        } else {
            PolicyOutcome.Failed("Home screen: Android still opens ${now?.flattenToShortString() ?: "nothing"}")
        }
    }

    override fun clear(): PolicyOutcome {
        if (!isDeviceOwner()) return PolicyOutcome.Unsupported
        return runCatching {
            if (!enabled(kioskHome)) {
                handle.dpm.clearPackagePersistentPreferredActivities(handle.admin, home.packageName)
            }
            setEnabled(home, false)
            HomeLook.setRows(context, emptyList())
            HomeLook.setHidden(context, emptyList())
            PolicyOutcome.Applied
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "clearing the home screen failed") }
    }

    private fun resolvedHome(): ComponentName? {
        val intent = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
        val info = context.packageManager.resolveActivity(intent, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
        return info?.let { ComponentName(it.packageName, it.name) }
    }

    private fun enabled(component: ComponentName): Boolean = runCatching {
        context.packageManager.getComponentEnabledSetting(component) == PackageManager.COMPONENT_ENABLED_STATE_ENABLED
    }.getOrDefault(false)

    /** Only a change: each write announces a HOME change (#344). */
    private fun setEnabled(component: ComponentName, on: Boolean) {
        val state = if (on) {
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED
        } else {
            PackageManager.COMPONENT_ENABLED_STATE_DISABLED
        }
        val pm = context.packageManager
        if (pm.getComponentEnabledSetting(component) != state) {
            pm.setComponentEnabledSetting(component, state, PackageManager.DONT_KILL_APP)
        }
    }

    private fun homeFilter() = IntentFilter(Intent.ACTION_MAIN).apply {
        addCategory(Intent.CATEGORY_HOME)
        addCategory(Intent.CATEGORY_DEFAULT)
    }
}
