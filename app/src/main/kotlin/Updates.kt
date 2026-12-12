package org.grimmoir.lunera

import android.content.Context
import java.net.URL
import javax.net.ssl.HttpsURLConnection
import org.json.JSONObject
import kotlinx.coroutines.*

const val RELEASES="https://github.com/Grimmoir-Organization/Lunera/releases/latest"

// No periodic service or telemetry. Only check on foreground entry, at most once a day.
suspend fun checkRelease(context:Context,manual:Boolean=false):String? = withContext(Dispatchers.IO){
    val prefs=context.getSharedPreferences("updates",0)
    val now=System.currentTimeMillis()
    if(!manual && now-prefs.getLong("checked",0) in 0L until 86400000L)
        return@withContext prefs.getString("tag",null)?.takeIf { newerVersion(it,BuildConfig.VERSION_CODE) }
    val conn=URL("https://api.github.com/repos/Grimmoir-Organization/Lunera/releases/latest").openConnection() as HttpsURLConnection
    try {
        conn.connectTimeout=5000
        conn.readTimeout=5000
        conn.instanceFollowRedirects=false
        conn.setRequestProperty("User-Agent","Lunera/"+BuildConfig.VERSION_NAME)
        val json=JSONObject(conn.inputStream.bufferedReader().use { it.readText() })
        val tag=json.getString("tag_name").takeIf { !json.optBoolean("prerelease") && !json.optBoolean("draft") && newerVersion(it,BuildConfig.VERSION_CODE) }
        prefs.edit().putString("tag",tag).putLong("checked",now).apply()
        tag
    } finally { conn.disconnect() }
}
