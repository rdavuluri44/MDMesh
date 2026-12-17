package com.mdmesh.policy.homescreen

import android.content.Context
import android.content.SharedPreferences

/**
 * The one-page home's look: its background colour (the configuration's Background colour once set, else
 * [DEFAULT_BACKGROUND]), its Home layout (rows of package names, bottom row first; empty = alphabetical from the
 * top) and the apps it leaves out (Hidden from home). The page listens to [prefs] and redraws when either changes.
 */
object HomeLook {
    /** A neutral dark grey, #2E2E2E. */
    const val DEFAULT_BACKGROUND = 0xFF2E2E2E.toInt()

    private const val PREFS = "one_page_home"
    private const val KEY_BACKGROUND = "background"
    private const val KEY_ROWS = "rows"
    private const val KEY_HIDDEN = "hidden"

    fun prefs(context: Context): SharedPreferences = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    fun background(context: Context): Int = prefs(context).getInt(KEY_BACKGROUND, DEFAULT_BACKGROUND)

    fun setBackground(context: Context, argb: Int) {
        prefs(context).edit().putInt(KEY_BACKGROUND, argb).apply()
    }

    /** The Home layout's rows, bottom row first; empty when not set. */
    fun rows(context: Context): List<List<String>> = decodeRows(prefs(context).getString(KEY_ROWS, null))

    /** Keeps [rows] (bottom row first) for the page; written only when changed, so the page doesn't redraw for it. */
    fun setRows(context: Context, rows: List<List<String>>) {
        val value = encodeRows(rows)
        if (prefs(context).getString(KEY_ROWS, "") != value) prefs(context).edit().putString(KEY_ROWS, value).apply()
    }

    /** The apps the page leaves out; they stay installed and usable. */
    fun hidden(context: Context): Set<String> = decodeRows(prefs(context).getString(KEY_HIDDEN, null)).flatten().toSet()

    fun setHidden(context: Context, packages: List<String>) {
        val value = encodeRows(listOf(packages.sorted()))
        if (prefs(context).getString(KEY_HIDDEN, "") != value) {
            prefs(context).edit().putString(KEY_HIDDEN, value).apply()
        }
    }

    /** Package names hold neither `,` nor `;`, so rows are kept as `a,b;c`. */
    fun encodeRows(rows: List<List<String>>): String =
        rows.map { row -> row.filter(String::isNotBlank) }.filter(List<String>::isNotEmpty)
            .joinToString(";") { it.joinToString(",") }

    fun decodeRows(value: String?): List<List<String>> =
        value.orEmpty().split(';')
            .map { row -> row.split(',').filter(String::isNotBlank) }
            .filter(List<String>::isNotEmpty)
}
