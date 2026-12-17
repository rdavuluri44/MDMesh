package com.mdmesh.agent

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.ViewGroup
import android.widget.ScrollView
import androidx.activity.ComponentActivity
import androidx.activity.addCallback
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.mdmesh.agent.ui.AppGridLayout
import com.mdmesh.agent.ui.GridColumns
import com.mdmesh.agent.ui.IconSize
import com.mdmesh.agent.ui.KioskApp
import com.mdmesh.agent.ui.KioskAppLoader
import com.mdmesh.agent.ui.KioskPalette
import com.mdmesh.agent.ui.KioskViews
import com.mdmesh.agent.ui.SystemBars
import com.mdmesh.policy.homescreen.HomeLook
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

/**
 * The one-page home (configuration "Home screen: One page"): every app the person can use, icon and name, in
 * alphabetical order, on one scrolling page, on the configuration's background colour. Nothing else: no search,
 * widgets, folders or texts of its own. Not a kiosk: a tap opens the app normally, and Back, Home and Recents work as
 * usual. Apps hidden by the configuration are not launchable, so they are not shown.
 */
class OnePageHomeActivity : ComponentActivity() {

    private lateinit var loader: KioskAppLoader
    private lateinit var views: KioskViews
    private lateinit var grid: AppGridLayout
    private var pageColour = 0
    private var iconPx = 0
    private var load: Job? = null

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reload()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        loader = KioskAppLoader(this)
        // HOME has nowhere to go back to.
        onBackPressedDispatcher.addCallback(this) {}
        build()
    }

    override fun onStart() {
        super.onStart()
        if (HomeLook.background(this) != pageColour) build()
        val filter = IntentFilter().apply {
            addAction(Intent.ACTION_PACKAGE_ADDED)
            addAction(Intent.ACTION_PACKAGE_REMOVED)
            addAction(Intent.ACTION_PACKAGE_CHANGED)
            addDataScheme("package")
        }
        ContextCompat.registerReceiver(this, packagesChanged, filter, ContextCompat.RECEIVER_NOT_EXPORTED)
        reload()
    }

    override fun onStop() {
        runCatching { unregisterReceiver(packagesChanged) }
        load?.cancel()
        super.onStop()
    }

    private fun build() {
        pageColour = HomeLook.background(this)
        views = KioskViews(this, KioskPalette.of(pageColour, null))
        iconPx = views.dp(ICON.dp)
        window.setBackgroundDrawable(ColorDrawable(pageColour))
        // The task's colour too, so any snapshot or placeholder Android draws for it while switching apps is the page's
        // colour, not white.
        @Suppress("DEPRECATION")
        setTaskDescription(ActivityManager.TaskDescription(null, null, pageColour))
        grid = AppGridLayout(this).apply {
            slotPx = views.dp(GridColumns.slotDp(ICON.dp, resources.configuration.fontScale))
            val side = views.gutter - views.dp(CELL_INSET_DP)
            setPadding(side, views.dp(TOP_DP), side, views.dp(BOTTOM_DP))
        }
        val page = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH, MATCH)
            setBackgroundColor(pageColour)
            overScrollMode = View.OVER_SCROLL_NEVER
            addView(grid)
        }
        setContentView(page)
        SystemBars.edgeToEdge(this, page, pageColour)
    }

    private fun reload() {
        load?.cancel()
        load = lifecycleScope.launch {
            val packages = withContext(Dispatchers.IO) { launchable() }
            val collator = Collator.getInstance()
            val apps = loader.load(packages).sortedWith { a, b -> collator.compare(a.label, b.label) }
            show(apps)
        }
    }

    private fun show(apps: List<KioskApp>) {
        grid.submit(
            apps,
            key = { it.packageName },
            create = { app -> views.appCell(iconPx).apply { setOnClickListener { open(app.packageName) } } },
            bind = views::bindAppCell,
        )
    }

    /** Every package with a launcher entry the person can open (hidden apps have none), except this agent. */
    private fun launchable(): List<String> {
        val launcher = Intent(Intent.ACTION_MAIN).addCategory(Intent.CATEGORY_LAUNCHER)
        return runCatching {
            val packages = packageManager.queryIntentActivities(launcher, 0).mapNotNull { it.activityInfo?.packageName }
            shown(packages, packageName)
        }.getOrDefault(emptyList())
    }

    private fun open(pkg: String) {
        runCatching {
            packageManager.getLaunchIntentForPackage(pkg)
                ?.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED)
                ?.let(::startActivity)
        }
    }

    internal companion object {
        /**
         * The packages the page shows: each launchable package once, without the agent itself. MDMesh is not an app
         * the person uses; its status screen stays reachable from Settings and from the phone's own launcher.
         */
        internal fun shown(launchable: List<String>, agent: String): List<String> =
            launchable.filter { it != agent }.distinct()

        private val ICON = IconSize.SMALL
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val CELL_INSET_DP = 8
        private const val TOP_DP = 24
        private const val BOTTOM_DP = 24
    }
}
