package com.mdmesh.policy.homescreen

/**
 * Where the one-page home puts each app when the configuration has a Home layout: rows anchored to the bottom of the
 * screen. Pure, so it is unit-tested on the JVM.
 */
object HomeRows {
    /**
     * The rows to show, bottom row first, each at most [columns] apps, left to right.
     *
     * [layout]'s rows come first, in order, with only the apps on the page ([apps]) and each app once; a row longer
     * than [columns] goes on in the row above. Then every app [layout] doesn't name, in [apps]' order (alphabetical):
     * first in the free places of the last layout row, then in new rows above it.
     */
    fun arrange(apps: List<String>, layout: List<List<String>>, columns: Int): List<List<String>> {
        val width = columns.coerceAtLeast(1)
        val shown = apps.toSet()
        val placed = mutableSetOf<String>()
        val rows = mutableListOf<MutableList<String>>()
        layout.forEach { row ->
            val present = row.filter { it in shown && placed.add(it) }
            present.chunked(width).forEach { rows += it.toMutableList() }
        }
        apps.distinct().filter { it !in placed }.forEach { app ->
            val last = rows.lastOrNull()
            if (last != null && last.size < width) last += app else rows += mutableListOf(app)
        }
        return rows
    }
}
