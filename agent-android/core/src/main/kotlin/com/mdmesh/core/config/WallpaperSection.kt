package com.mdmesh.core.config

import com.mdmesh.policy.PolicyOutcome
import com.mdmesh.policy.wallpaper.WallpaperControl
import com.mdmesh.proto.ConfigApplyPayload

/**
 * A solid wallpaper colour (`wallpaper`), one outcome key per screen: `wallpaper.home` and `wallpaper.lock`. Absent
 * = not managed: the wallpaper stays as it is, nothing is lifted.
 */
class WallpaperSection(private val control: WallpaperControl?) : KeyedSection<String>(NAME) {
    override fun entries(doc: ConfigApplyPayload): Map<String, String>? = doc.wallpaper?.let { w ->
        SCREENS.associate { "$NAME.$it" to w.color }
    }

    override fun set(key: String, entry: String): String {
        val argb = WallpaperControl.parse(entry) ?: return toOutcome(PolicyOutcome.Unsupported)
        return toOutcome(control?.set(key.removePrefix("$NAME."), argb) ?: PolicyOutcome.Unsupported)
    }

    override fun release(key: String, entry: String?): String? = null

    companion object {
        const val NAME = "wallpaper"
        private val SCREENS = listOf(WallpaperControl.HOME, WallpaperControl.LOCK)
    }
}
