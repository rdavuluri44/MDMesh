package com.mdmesh.agent

import android.app.ActivityManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.SharedPreferences
import android.graphics.drawable.ColorDrawable
import android.os.Bundle
import android.view.View
import android.view.Gravity
import android.view.ViewGroup
import android.widget.LinearLayout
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
import com.mdmesh.agent.provisioning.AdminPolicyComplianceActivity
import com.mdmesh.agent.provisioning.GetProvisioningModeActivity
import com.mdmesh.agent.ui.SystemBars
import com.mdmesh.core.device.AgentTasks
import com.mdmesh.policy.homescreen.HomeLook
import com.mdmesh.policy.homescreen.HomeRows
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.Collator

/**
 * The one-page home (configuration "Home screen: One page"): every app the person can use, icon and name, on one
 * scrolling page, on the configuration's background colour. Without a Home layout the apps go in alphabetical order
 * from the top; with one, in its rows from the bottom of the screen up (HomeRows), the apps it doesn't name after them
 * in alphabetical order. Nothing else: no search, widgets, folders or texts of its own. Not a kiosk: a tap opens the
 * app normally, and Back, Home and Recents work as usual. Apps hidden by the configuration are not launchable, so they
 * are not shown.
 */
class OnePageHomeActivity : ComponentActivity() {

    private lateinit var loader: KioskAppLoader
    private lateinit var views: KioskViews
    private lateinit var grid: AppGridLayout
    private lateinit var page: ScrollView
    private lateinit var rowsView: LinearLayout
    private var pageColour = 0
    private var shownApps: List<KioskApp> = emptyList()
    private var columns = 0
    private var iconPx = 0
    private var load: Job? = null

    private val packagesChanged = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) = reload()
    }

    /** The configuration changed the Home layout or the colour while the page is open. */
    private val lookChanged = SharedPreferences.OnSharedPreferenceChangeListener { _, _ ->
        if (HomeLook.background(this) != pageColour) build()
        reload()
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
        HomeLook.prefs(this).registerOnSharedPreferenceChangeListener(lookChanged)
        reload()
        AgentTasks.tidy(this, OnePageHomeActivity::class.java.name, BLANK_ROOTS)
    }

    override fun onStop() {
        HomeLook.prefs(this).unregisterOnSharedPreferenceChangeListener(lookChanged)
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
        grid = rowGrid().apply { setPadding(paddingLeft, views.dp(TOP_DP), paddingRight, views.dp(BOTTOM_DP)) }
        // The Home layout's rows, at the bottom of the page (fillViewport: the column is at least the screen's height).
        rowsView = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            gravity = Gravity.BOTTOM
            setPadding(0, views.dp(TOP_DP), 0, views.dp(BOTTOM_DP))
            visibility = View.GONE
            // A width change (rotation, split screen) can change how many apps fit in a row.
            addOnLayoutChangeListener { v, left, _, right, _, oldLeft, _, oldRight, _ ->
                val resized = right - left != oldRight - oldLeft && v.width > 0
                val changed = resized && columnsFor(v.width, side, slot) != columns
                if (changed && HomeLook.rows(this@OnePageHomeActivity).isNotEmpty()) show(shownApps)
            }
        }
        val content = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(grid, LinearLayout.LayoutParams(MATCH, WRAP))
            addView(rowsView, LinearLayout.LayoutParams(MATCH, 0, 1f))
        }
        page = ScrollView(this).apply {
            layoutParams = ViewGroup.LayoutParams(MATCH, MATCH)
            setBackgroundColor(pageColour)
            overScrollMode = View.OVER_SCROLL_NEVER
            isFillViewport = true
            addView(content, ViewGroup.LayoutParams(MATCH, MATCH))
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

    /** One grid: the whole page without a Home layout, or one row of it. */
    private fun rowGrid() = AppGridLayout(this).apply {
        slotPx = slot
        setPadding(side, 0, side, 0)
    }

    /** A grid's side padding and narrowest column. */
    private val side: Int get() = views.gutter - views.dp(CELL_INSET_DP)
    private val slot: Int get() = views.dp(GridColumns.slotDp(ICON.dp, resources.configuration.fontScale))

    private fun show(apps: List<KioskApp>) {
        shownApps = apps
        val layout = HomeLook.rows(this)
        if (layout.isEmpty()) {
            rowsView.removeAllViews()
            rowsView.visibility = View.GONE
            grid.visibility = View.VISIBLE
            fill(grid, apps)
            return
        }
        grid.visibility = View.GONE
        rowsView.visibility = View.VISIBLE
        fill(grid, emptyList())
        val width = rowsView.width.takeIf { it > 0 } ?: resources.displayMetrics.widthPixels
        columns = columnsFor(width, side, slot)
        val byPackage = apps.associateBy { it.packageName }
        val rows = HomeRows.arrange(apps.map { it.packageName }, layout, columns)
        rowsView.removeAllViews()
        // Top row first on screen: the layout's first row is the bottom one.
        rows.asReversed().forEach { row ->
            val rowView = rowGrid().also { fill(it, row.mapNotNull(byPackage::get)) }
            rowsView.addView(rowView, LinearLayout.LayoutParams(MATCH, WRAP))
        }
        page.post { page.fullScroll(View.FOCUS_DOWN) }
    }

    private fun fill(target: AppGridLayout, apps: List<KioskApp>) {
        target.submit(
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
            shown(packages, packageName, HomeLook.hidden(this))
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
         * the person uses; its status screen stays reachable from Settings and from the phone's own launcher. Nor the
         * configuration's Hidden from home apps ([hidden]), which stay installed and usable from elsewhere.
         */
        internal fun shown(launchable: List<String>, agent: String, hidden: Set<String> = emptySet()): List<String> =
            launchable.filter { it != agent && it !in hidden }.distinct()

        /** The agent's screens that never draw for the person: a task rooted at one is only a blank card in Recents. */
        internal val BLANK_ROOTS = setOf(
            GetProvisioningModeActivity::class.java.name,
            AdminPolicyComplianceActivity::class.java.name,
            LaunchActivity::class.java.name,
        )

        /** As many columns as one row's grid fits in [width], with [side] padding each side and [slot]-wide columns. */
        internal fun columnsFor(width: Int, side: Int, slot: Int): Int = GridColumns.fit(width - 2 * side, slot)

        private val ICON = IconSize.SMALL
        private const val MATCH = ViewGroup.LayoutParams.MATCH_PARENT
        private const val WRAP = ViewGroup.LayoutParams.WRAP_CONTENT
        private const val CELL_INSET_DP = 8
        private const val TOP_DP = 24
        private const val BOTTOM_DP = 24
    }
}
