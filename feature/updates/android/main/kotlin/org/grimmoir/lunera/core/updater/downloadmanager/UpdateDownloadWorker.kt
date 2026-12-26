package org.grimmoir.lunera.core.updater.downloadmanager

import org.grimmoir.lunera.BuildConfig
import android.content.Context
import android.os.Environment
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import org.grimmoir.lunera.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.util.zip.ZipInputStream

class UpdateDownloadWorker(private val context: Context, workerParams: WorkerParameters) :
    CoroutineWorker(context, workerParams) {

    override suspend fun doWork(): Result = withContext(Dispatchers.IO) {
        val apkUrl = inputData.getString("apk_url") ?: return@withContext Result.failure()
        val version = inputData.getString("version") ?: "unknown"
        val fileSize = inputData.getString("file_size") ?: ""

        DownloadNotificationManager.initialize(applicationContext)
        DownloadNotificationManager.showDownloadStarting(version, fileSize)

        try {
            require(apkUrl.startsWith("https://github.com/${BuildConfig.RELEASE_REPOSITORY}/releases/download/") && apkUrl.endsWith(".apk"))
            val downloadDir = File(
                context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS),
                "lunera_updates"
            )
            if (!downloadDir.exists()) {
                downloadDir.mkdirs()
            }

            val downloadFile = File(downloadDir, "$id.part.apk")

            val patched = try {
                var last = -1
                tryPatch(context, apkUrl, version, downloadFile) { progress ->
                    if (isStopped) throw kotlinx.coroutines.CancellationException()
                    if (progress / 5 != last) {
                        last = progress / 5
                        setProgressAsync(workDataOf("progress" to progress / 100f))
                        DownloadNotificationManager.updateDownloadProgress(progress, version)
                    }
                }
            } catch (cancelled: kotlinx.coroutines.CancellationException) {
                throw cancelled
            } catch (_: Exception) {
                false
            }
            if (!patched) {
                downloadFile.delete()
                val url = URL(apkUrl)
                require(url.protocol.equals("https", ignoreCase = true)) { "APK URL must be https" }
                val connection = url.openConnection() as HttpURLConnection
                connection.requestMethod = "GET"
                connection.connectTimeout = 15000
                connection.readTimeout = 15000
                connection.connect()

                if (connection.responseCode != HttpURLConnection.HTTP_OK) {
                    DownloadNotificationManager.showDownloadFailed(
                        version,
                        context.getString(R.string.server_error, connection.responseCode)
                    )
                    return@withContext Result.failure()
                }

                val fileLength = connection.contentLength
                connection.inputStream.use { inputStream ->
                    FileOutputStream(downloadFile).use { outputStream ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var totalBytesRead: Long = 0
                        var reported = 0
                        var lastPosted = android.os.SystemClock.elapsedRealtime()

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            if (isStopped) {
                                if (downloadFile.exists()) {
                                    downloadFile.delete()
                                }
                                return@withContext Result.retry()
                            }

                            outputStream.write(buffer, 0, bytesRead)
                            totalBytesRead += bytesRead

                            if (fileLength > 0) {
                                val progress = (totalBytesRead.toFloat() / fileLength.toFloat() * 100).toInt()
                                if (progress == reported) continue
                                reported = progress
                                val now = android.os.SystemClock.elapsedRealtime()
                                if (progress < 100 && now - lastPosted >= 1000L) {
                                    DownloadNotificationManager.updateDownloadProgress(progress, version)
                                    lastPosted = now
                                }
                                setProgress(workDataOf("progress" to progress.toFloat() / 100f))
                            }
                        }
                        outputStream.flush()
                    }
                }
                connection.disconnect()

            }

            val valid = validUpdate(context, downloadFile, version, inputData.getInt("target_code", 0))
            if (!valid) {
                downloadFile.delete()
                error("Build or signature mismatch. Download rejected.")
            }
            val finalFile = File(downloadDir, "$id.apk")
            check(downloadFile.renameTo(finalFile))
            DownloadNotificationManager.showDownloadComplete(version, finalFile.absolutePath)

            Result.success(workDataOf("version" to version, "file_path" to finalFile.absolutePath, "installed" to org.grimmoir.lunera.BuildConfig.VERSION_NAME))
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            DownloadNotificationManager.showDownloadFailed(
                version,
                e.message ?: context.getString(R.string.download_failed)
            )
            Result.failure()
        } finally {
            if (isStopped) DownloadNotificationManager.cancelNotification()
            File(context.getExternalFilesDir(Environment.DIRECTORY_DOWNLOADS), "lunera_updates/$id.part.apk").delete()
        }
    }
}

@Suppress("DEPRECATION")
internal fun validUpdate(context: Context, file: File, version: String, expectedCode: Int = 0): Boolean = runCatching {
    val pm = context.packageManager
    val flags = android.content.pm.PackageManager.GET_SIGNATURES
    val installed = pm.getPackageInfo(context.packageName, flags)
    val incoming = requireNotNull(pm.getPackageArchiveInfo(file.path, flags))
    val signers = requireNotNull(installed.signatures)
    incoming.packageName == installed.packageName && incoming.versionCode > installed.versionCode &&
        (expectedCode == 0 || incoming.versionCode == expectedCode) &&
        org.grimmoir.lunera.core.updater.InstallPolicy.matchesVersion(version, incoming.versionName) &&
        signers.isNotEmpty() && signers.toSet() == incoming.signatures?.toSet()
}.getOrDefault(false)
