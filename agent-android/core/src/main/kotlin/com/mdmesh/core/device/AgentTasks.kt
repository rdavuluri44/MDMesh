package com.mdmesh.core.device

import android.app.ActivityManager
import android.content.Context
import android.util.Log

/**
 * Keeps the agent's own tasks out of Recents where they would only show a blank card: a task with no activity left,
 * or one rooted at a screen that never draws for the person (set-up and the launch entry). The one-page home's task
 * is marked out of Recents too (a task made before the manifest said so keeps its old setting). Android lets an app
 * change only its own tasks. What it removed last is kept for the full app scan ([removed]).
 */
object AgentTasks {
    private const val TAG = "AgentTasks"
    private const val PREFS = "agent_tasks"
    private const val KEY_REMOVED = "removed"

    /** The tidy rule, pure: whether a task with root [base] and [activities] activities only shows a blank card. */
    fun blank(base: String?, activities: Int, blankRoots: Set<String>): Boolean = activities == 0 || base in blankRoots

    /** Tidies the agent's tasks; [home] is the one-page home's class, [blankRoots] the roots that never draw. */
    fun tidy(context: Context, home: String, blankRoots: Set<String>) {
        val removed = mutableListOf<String>()
        runCatching {
            context.getSystemService(ActivityManager::class.java).appTasks.forEach { task ->
                runCatching {
                    val info = task.taskInfo
                    @Suppress("DEPRECATION")
                    val count = info.numActivities
                    val base = info.baseActivity?.className ?: info.baseIntent?.component?.className
                    when {
                        base == home -> task.setExcludeFromRecents(true)
                        blank(base, count, blankRoots) -> {
                            task.finishAndRemoveTask()
                            removed += "${base ?: "?"}:$count"
                        }
                    }
                }.onFailure { Log.w(TAG, "task not tidied", it) }
            }
        }.onFailure { Log.w(TAG, "tasks not read", it) }
        if (removed.isNotEmpty()) {
            val stamp = System.currentTimeMillis()
            prefs(context).edit().putString(KEY_REMOVED, "$stamp " + removed.joinToString(" ")).apply()
        }
    }

    /** The last tidy that removed a task: its time (ms) and each task as `root:activities`; empty when none did. */
    fun removed(context: Context): List<String> =
        prefs(context).getString(KEY_REMOVED, null)?.split(' ')?.filter(String::isNotBlank).orEmpty()

    private fun prefs(context: Context) = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
}
