package org.grimmoir.lunera.core.updater

import android.content.Context
import android.os.Environment
import android.text.format.Formatter
import androidx.work.WorkManager
import java.io.File
import java.util.UUID
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Run off the main thread, including when Android starts the process after replacement. */
internal object UpdateStorage {
    private val installer = Regex("""([0-9a-f]{8}-(?:[0-9a-f]{4}-){3}[0-9a-f]{12})(\.part)?\.apk""")
    private const val DAY = 86_400_000L

    private fun directory(context: Context): File? =
        context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS)?.canonicalFile?.resolve("lunera_updates")
            ?.takeIf { it.isDirectory && it.canonicalFile == it.absoluteFile }

    @Synchronized
    @Suppress("DEPRECATION")
    fun clean(context: Context) {
        runCatching {
            val files = directory(context)?.listFiles() ?: return
            val pm = context.packageManager
            val installed = pm.getPackageInfo(context.packageName, 0)
            val now = System.currentTimeMillis()
            var freed = 0L
            for (file in files) {
                val match = installer.matchEntire(file.name) ?: continue
                runCatching candidate@{
                    if (!file.isFile || file.canonicalFile != file.absoluteFile) return@candidate
                    val length = file.length()
                    val modified = file.lastModified()
                    val obsolete = if (match.groups[2] != null) {
                        // A paused or retrying worker still owns its partial download.
                        if (modified <= 0 || now - modified < DAY) return@candidate
                        val id = UUID.fromString(match.groupValues[1])
                        val work = WorkManager.getInstance(context).getWorkInfoById(id).get(5, TimeUnit.SECONDS)
                        work == null || work.state.isFinished
                    } else {
                        // Keep newer builds, even when their displayed version is identical.
                        val apk = pm.getPackageArchiveInfo(file.path, 0) ?: return@candidate
                        apk.packageName == installed.packageName &&
                            androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(apk) in
                            1L..androidx.core.content.pm.PackageInfoCompat.getLongVersionCode(installed)
                    }
                    if (obsolete && file.length() == length && file.lastModified() == modified && file.delete()) {
                        freed += length
                    }
                }
            }
            if (freed > 0L) context.getSharedPreferences("update_storage", Context.MODE_PRIVATE)
                .edit().putLong("last_freed", freed).apply()
        }
    }

    private fun bytes(root: File?): Long {
        if (root == null || !root.exists()) return 0L
        return root.canonicalFile.walkTopDown().onEnter { it.canonicalFile == it.absoluteFile }
            .filter { it.isFile }.sumOf { it.length() }
    }

    suspend fun summary(context: Context): List<Pair<String, String>> = withContext(Dispatchers.IO) {
        clean(context)
        fun size(root: File?) = runCatching { Formatter.formatFileSize(context, bytes(root)) }.getOrDefault("Unavailable")
        val freed = context.getSharedPreferences("update_storage", Context.MODE_PRIVATE).getLong("last_freed", 0L)
        listOf(
            "Update files" to runCatching { size(directory(context)) }.getOrDefault("Unavailable"),
            "Artwork cache" to size(context.filesDir.resolve("coil")),
            "Databases" to size(context.getDatabasePath("library").parentFile),
            "Temporary cache" to size(context.cacheDir),
            "Last cleanup freed" to Formatter.formatFileSize(context, freed)
        )
    }
}
