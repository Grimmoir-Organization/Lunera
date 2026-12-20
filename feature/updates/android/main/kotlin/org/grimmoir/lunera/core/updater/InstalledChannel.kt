package org.grimmoir.lunera.core.updater

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.grimmoir.lunera.BuildConfig
import org.json.JSONArray

/** Shared by the foreground and worker checks. Unknown is distinct from stable. */
internal object InstalledChannel {
    private val version = BuildConfig.VERSION_NAME
    private val key = InstalledRelease.cacheKey(version)
    private val preview = MutableStateFlow<Boolean?>(null)
    private fun prefs(context: Context) =
        context.getSharedPreferences("lunera_update_checks", Context.MODE_PRIVATE)

    @Synchronized
    fun observe(context: Context): kotlinx.coroutines.flow.StateFlow<Boolean?> {
        if (preview.value == null) {
            val saved = prefs(context)
            if (saved.contains(key)) preview.value = saved.getBoolean(key, false)
        }
        return preview.asStateFlow()
    }

    // Inspect the installed tag before filtering offers by the user's preview preference.
    // A failed check or a tag outside GitHub's first page leaves the last known status intact.
    @Synchronized
    fun refresh(context: Context, releases: JSONArray) {
        for (i in 0 until releases.length()) {
            val release = releases.optJSONObject(i) ?: continue
            if (!InstalledRelease.matches(version, release.optString("tag_name"), release.optBoolean("draft"))) continue
            val flag = release.opt("prerelease") as? Boolean ?: continue
            if (preview.value != flag) {
                prefs(context).edit().putBoolean(key, flag).apply()
                preview.value = flag
            }
            return
        }
    }
}
