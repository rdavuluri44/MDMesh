package com.mdmesh.policy.homescreen

import android.content.Context

/** The one-page home's background colour: the configuration's Background colour once set, else [DEFAULT_BACKGROUND]. */
object HomeLook {
    /** A neutral dark grey, #2E2E2E. */
    const val DEFAULT_BACKGROUND = 0xFF2E2E2E.toInt()

    private const val PREFS = "one_page_home"
    private const val KEY_BACKGROUND = "background"

    fun background(context: Context): Int =
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).getInt(KEY_BACKGROUND, DEFAULT_BACKGROUND)

    fun setBackground(context: Context, argb: Int) {
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit().putInt(KEY_BACKGROUND, argb).apply()
    }
}
