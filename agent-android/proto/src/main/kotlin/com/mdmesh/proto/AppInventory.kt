package com.mdmesh.proto

import kotlinx.serialization.Serializable

/**
 * One installed package as reported by the `apps.scan` command. Icons are NOT included here — they
 * are fetched separately and in batches via `apps.icons` (see [AppIconsResult]) so the initial
 * scan stays small.
 *
 * @property pkg the package name (e.g. `com.android.settings`).
 * @property label the user-visible application label.
 * @property system true for a system app (`FLAG_SYSTEM` / `FLAG_UPDATED_SYSTEM_APP`).
 * @property launchable true if the package has a launcher entry point (`getLaunchIntentForPackage`).
 * @property versionName human version string, when available.
 * @property versionCode monotonic version code, when available.
 * @property enabled whether the package is enabled; only in a full scan ([AppScanRequest.all]).
 * @property installed whether the package is installed for this user (a hidden or uninstalled-for-user system
 *   package is not); only in a full scan.
 */
@Serializable
data class AppInfo(
    val pkg: String,
    val label: String,
    val system: Boolean = false,
    val launchable: Boolean = false,
    val versionName: String? = null,
    val versionCode: Long? = null,
    val enabled: Boolean? = null,
    val installed: Boolean? = null,
)

/**
 * Payload of `apps.scan`. No payload, or [all] false: the launchable apps, as the kiosk picker needs. [all] true: every
 * package on the device, launchable or not, with [AppInfo.enabled] and [AppInfo.installed], and the [HomeState].
 */
@Serializable
data class AppScanRequest(
    val all: Boolean = false,
)

/**
 * What HOME and the agent's own tasks are, for finding what Recents shows. [resolvedHome] is the activity HOME opens
 * (`package/class`); [agentTasks] the agent's own tasks (Android shows an app only its own); [removedTasks] the last
 * tasks the agent took out of Recents as blank cards: the time (ms), then each as `root:activities`.
 */
@Serializable
data class HomeState(
    val resolvedHome: String? = null,
    val agentTasks: List<AgentTask> = emptyList(),
    val removedTasks: List<String> = emptyList(),
)

/** One of the agent's tasks: its root and top activity, how many activities, and its base intent's flags (hex). */
@Serializable
data class AgentTask(
    val id: Int? = null,
    val base: String? = null,
    val top: String? = null,
    val activities: Int? = null,
    val flags: String? = null,
)

/** Result payload of `apps.scan` (carried as JSON in the command-result `detail`). */
@Serializable
data class AppScanResult(
    val apps: List<AppInfo> = emptyList(),
    /** Only in a full scan ([AppScanRequest.all]). */
    val home: HomeState? = null,
)

/** Payload of the `apps.icons` command: the packages whose icons the console wants rendered. */
@Serializable
data class AppIconsRequest(
    val packages: List<String> = emptyList(),
)

/** A single rendered icon: a base64-encoded PNG for [pkg]. */
@Serializable
data class AppIcon(
    val pkg: String,
    val pngBase64: String,
)

/** Result payload of `apps.icons` (carried as JSON in the command-result `detail`). */
@Serializable
data class AppIconsResult(
    val icons: List<AppIcon> = emptyList(),
)
