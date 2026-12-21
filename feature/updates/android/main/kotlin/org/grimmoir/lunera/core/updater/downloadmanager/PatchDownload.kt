package org.grimmoir.lunera.core.updater.downloadmanager

import android.content.Context
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.core.updater.ApkPatch
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Only a smaller companion asset in the same GitHub release can be selected. */
internal fun rememberPatch(context: Context, assets: JSONArray, apkIndex: Int, tag: String): Long? {
    val apk = assets.getJSONObject(apkIndex)
    val size = apk.optLong("size")
    val digest = apk.optString("digest").removePrefix("sha256:")
    val url = apk.optString("browser_download_url")
    val name = "Lunera-${BuildConfig.VERSION_NAME}-to-${tag.removePrefix("v")}.lpatch"
    val patch = (0 until assets.length()).mapNotNull { assets.optJSONObject(it) }
        .firstOrNull { it.optString("name") == name && it.optLong("size") in 1L until size }
    val prefs = context.getSharedPreferences("update_patch", 0)
    val editor = prefs.edit().clear()
    val expected = url.substringBeforeLast('/') + "/" + name
    val compatible = patch?.takeIf { it.optString("browser_download_url") == expected &&
        digest.matches(Regex("[a-f0-9]{64}")) }
    if (compatible != null) {
        editor.putString("apk", url).putString("patch", expected)
            .putString("digest", digest).putLong("size", size)
    }
    editor.apply()
    return compatible?.optLong("size")
}

internal fun tryPatch(context: Context, url: String, version: String, file: File,
                      progress: (Int) -> Unit): Boolean {
    val meta = context.getSharedPreferences("update_patch", 0).all
    if (meta["apk"] != url) return false
    val patch = meta["patch"] as? String ?: return false
    val size = meta["size"] as? Long ?: return false
    val digest = meta["digest"] as? String ?: return false
    val expected = url.substringBeforeLast('/') + "/Lunera-${BuildConfig.VERSION_NAME}-to-${version.removePrefix("v")}.lpatch"
    if (patch != expected) return false
    val connection = URL(patch).openConnection() as HttpURLConnection
    try {
        connection.connectTimeout = 15000
        connection.readTimeout = 20000
        connection.setRequestProperty("Accept-Encoding", "identity")
        check(connection.responseCode == 200 && connection.url.protocol == "https")
        connection.inputStream.use { stream ->
            ApkPatch.apply(File(context.applicationInfo.sourceDir), stream, file, size, digest) {
                progress((it * 100 / size).toInt())
            }
        }
        return validUpdate(context, file, version)
    } finally {
        connection.disconnect()
    }
}
