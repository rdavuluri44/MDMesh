package com.mdmesh.policy.wallpaper

import android.app.WallpaperManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.homescreen.HomeLook

/**
 * A solid-colour wallpaper (`wallpaper` section of config.apply) on the [HOME] or the [LOCK] screen, one at a time so
 * each is reported on its own: some makers refuse the lock screen to apps. Needs SET_WALLPAPER, not a Device Owner.
 */
interface WallpaperControl {
    fun set(screen: String, argb: Int): PolicyOutcome

    companion object {
        const val HOME = "home"
        const val LOCK = "lock"
        private val RGB = Regex("#[0-9A-Fa-f]{6}")
        private const val OPAQUE = 0xFF000000.toInt()

        /** `#RRGGBB` as an opaque ARGB colour, or null for anything else. */
        fun parse(color: String): Int? = if (RGB.matches(color)) color.substring(1).toInt(HEX) or OPAQUE else null

        private const val HEX = 16
    }
}

/**
 * [WallpaperControl] through WallpaperManager.setBitmap with a small bitmap of the colour (Android scales it). The
 * home screen's colour is also kept for the one-page home ([HomeLook]), even where the wallpaper is refused. A colour
 * already set, whose wallpaper id hasn't changed since, isn't written again: each write redraws the screen.
 */
class AndroidWallpaperControl(private val context: Context) : WallpaperControl {

    override fun set(screen: String, argb: Int): PolicyOutcome {
        val flag = when (screen) {
            WallpaperControl.HOME -> WallpaperManager.FLAG_SYSTEM
            WallpaperControl.LOCK -> WallpaperManager.FLAG_LOCK
            else -> return PolicyOutcome.Unsupported
        }
        if (screen == WallpaperControl.HOME) HomeLook.setBackground(context, argb)
        return runCatching {
            val wm = WallpaperManager.getInstance(context)
            when {
                !wm.isWallpaperSupported -> PolicyOutcome.Unsupported
                Build.VERSION.SDK_INT >= Build.VERSION_CODES.N && !wm.isSetWallpaperAllowed ->
                    PolicyOutcome.Failed("Wallpaper: Android doesn't allow setting it")
                done(wm, screen, flag, argb) -> PolicyOutcome.Applied
                else -> write(wm, screen, flag, argb)
            }
        }.getOrElse { PolicyOutcome.Failed(it.message ?: "setBitmap failed") }
    }

    private fun write(wm: WallpaperManager, screen: String, flag: Int, argb: Int): PolicyOutcome {
        val bitmap = Bitmap.createBitmap(SIDE, SIDE, Bitmap.Config.ARGB_8888).apply { eraseColor(argb) }
        val id = try {
            wm.setBitmap(bitmap, null, true, flag)
        } finally {
            bitmap.recycle()
        }
        return when {
            id <= 0 -> PolicyOutcome.Failed("Wallpaper: Android didn't set the $screen screen")
            wm.getWallpaperId(flag) != id -> PolicyOutcome.Failed("Wallpaper: the $screen screen kept another one")
            else -> {
                prefs().edit().putString(screen, "$argb/$id").apply()
                PolicyOutcome.Applied
            }
        }
    }

    private fun done(wm: WallpaperManager, screen: String, flag: Int, argb: Int): Boolean {
        val (colour, id) = prefs().getString(screen, null)?.split('/')?.takeIf { it.size == 2 } ?: return false
        return colour == argb.toString() && id.toIntOrNull()?.let { it > 0 && it == wm.getWallpaperId(flag) } == true
    }

    private fun prefs() = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)

    private companion object {
        const val PREFS = "wallpaper_colour"
        const val SIDE = 64
    }
}
