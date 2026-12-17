package com.mdmesh.core.device

import android.app.ActivityManager
import android.content.Context
import android.content.Intent
import android.content.pm.ApplicationInfo
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.Drawable
import android.os.Build
import android.util.Base64
import com.mdmesh.proto.AgentTask
import com.mdmesh.proto.AppIcon
import com.mdmesh.proto.AppInfo
import com.mdmesh.proto.HomeState
import java.io.ByteArrayOutputStream

/**
 * Enumerates installed packages for the console's kiosk app picker. As Device Owner the agent holds
 * `QUERY_ALL_PACKAGES`, so this sees every package including `com.android.*` system binaries.
 *
 * Split into a cheap [scan] (metadata only) and an on-demand, batched [icons] render, so the picker
 * list appears fast and icons are pulled (and client-cached) lazily.
 */
class AppInventoryCollector(private val context: Context) {

    /**
     * The launchable apps ([all] false, the kiosk picker's list), or every package on the device ([all] true: also
     * the ones without a launcher entry, disabled, or not installed for this user, with [AppInfo.enabled] and
     * [AppInfo.installed]), by label.
     */
    @Suppress("DEPRECATION") // PackageInfoFlags overloads are API 33+; we support minSdk 24
    fun scan(all: Boolean = false): List<AppInfo> {
        val pm = context.packageManager
        // Resolve all launchable packages in ONE query instead of getLaunchIntentForPackage per app
        // (that did an intent resolution each — ~hundreds of IPC round-trips, tens of seconds).
        val launchable: Set<String> = runCatching {
            pm.queryIntentActivities(
                Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER),
                0,
            ).mapNotNull { it.activityInfo?.packageName }.toSet()
        }.getOrDefault(emptySet())
        // Only launchable apps are useful for kiosk, so without [all] everything else is skipped — the ~hundreds of
        // non-launchable system packages are never labelled, which keeps the result small and the scan fast.
        val packages = if (all) {
            pm.getInstalledPackages(
                PackageManager.MATCH_UNINSTALLED_PACKAGES or PackageManager.MATCH_DISABLED_COMPONENTS,
            )
        } else {
            pm.getInstalledPackages(0)
        }
        return packages.asSequence()
            .filter { all || it.packageName in launchable }
            .mapNotNull { pi ->
                runCatching { info(pm, pi, launcher = pi.packageName in launchable, full = all) }.getOrNull()
            }
            .sortedBy { it.label.lowercase() }
            .toList()
    }

    private fun info(pm: PackageManager, pi: PackageInfo, launcher: Boolean, full: Boolean): AppInfo {
        val ai = pi.applicationInfo
        val system = ai != null &&
            ((ai.flags and ApplicationInfo.FLAG_SYSTEM) != 0 ||
                (ai.flags and ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0)
        @Suppress("DEPRECATION")
        val code = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pi.longVersionCode else pi.versionCode.toLong()
        return AppInfo(
            pkg = pi.packageName,
            label = ai?.let { runCatching { pm.getApplicationLabel(it).toString() }.getOrNull() } ?: pi.packageName,
            system = system,
            launchable = launcher,
            versionName = pi.versionName,
            versionCode = code,
            enabled = if (full) ai?.enabled else null,
            installed = if (full) ai?.let { a -> (a.flags and ApplicationInfo.FLAG_INSTALLED) != 0 } else null,
        )
    }

    /** What HOME opens and the agent's own tasks (the only ones Android shows an app). */
    fun homeState(): HomeState {
        val pm = context.packageManager
        val home = runCatching {
            val home = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_HOME)
            pm.resolveActivity(home, PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
                ?.let { "${it.packageName}/${it.name}" }
        }.getOrNull()
        val tasks = runCatching {
            context.getSystemService(ActivityManager::class.java).appTasks.mapNotNull { task ->
                runCatching {
                    val t = task.taskInfo
                    @Suppress("DEPRECATION")
                    AgentTask(
                        id = t.persistentId,
                        base = t.baseActivity?.className,
                        top = t.topActivity?.className,
                        activities = t.numActivities,
                        flags = t.baseIntent?.flags?.let { Integer.toHexString(it) },
                    )
                }.getOrNull()
            }
        }.getOrDefault(emptyList())
        return HomeState(resolvedHome = home, agentTasks = tasks, removedTasks = AgentTasks.removed(context))
    }

    /** Render the requested packages' launcher icons as base64 PNGs (missing/failed ones omitted). */
    fun icons(packages: List<String>): List<AppIcon> {
        val pm = context.packageManager
        return packages.distinct().mapNotNull { pkg ->
            runCatching { AppIcon(pkg, encodePng(pm.getApplicationIcon(pkg))) }.getOrNull()
        }
    }

    private fun encodePng(drawable: Drawable, size: Int = ICON_PX): String {
        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        try {
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, size, size)
            drawable.draw(canvas)
            val out = ByteArrayOutputStream()
            bmp.compress(Bitmap.CompressFormat.PNG, 100, out)
            return Base64.encodeToString(out.toByteArray(), Base64.NO_WRAP)
        } finally {
            bmp.recycle()
        }
    }

    private companion object {
        const val ICON_PX = 96
    }
}
