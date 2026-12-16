package org.grimmoir.lunera.core.updater

import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.withContext

/** Only the verified foreground Update flow can create a session. */
internal object SessionInstaller {
    val confirmation = MutableStateFlow<Intent?>(null)
    val error = MutableStateFlow<String?>(null)
    suspend fun install(context: Context, file: File) {
        val installer = context.packageManager.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(context.packageName)
            setSize(file.length())
            if (Build.VERSION.SDK_INT >= 31) {
                setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
            }
        }
        val id = installer.createSession(params)
        try {
            installer.openSession(id).use { session ->
                withContext(Dispatchers.IO) {
                    file.inputStream().use { source ->
                        session.openWrite("base.apk", 0, file.length()).use { output ->
                            source.copyTo(output, 65536)
                            session.fsync(output)
                        }
                    }
                }
                // Android supplies the result extras. Keep this mutable callback explicit and private.
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
                val result = PendingIntent.getBroadcast(context, id,
                    Intent(context, InstallResult::class.java).setAction("lunera.install.$id"), flags)
                session.commit(result.intentSender)
            }
        } catch (failure: Exception) {
            runCatching { installer.abandonSession(id) }
            throw failure
        }
    }
}

class InstallResult : BroadcastReceiver() {
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        val id = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        if (id < 0 || intent.action != "lunera.install.$id") return
        when (intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)) {
            PackageInstaller.STATUS_PENDING_USER_ACTION -> {
                val prompt = intent.getParcelableExtra<Intent>(Intent.EXTRA_INTENT)
                if (prompt != null) SessionInstaller.confirmation.value = prompt
                else SessionInstaller.error.value = "Open Software Update to retry installation."
            }
            PackageInstaller.STATUS_SUCCESS -> {
                SessionInstaller.confirmation.value = null
                UpdateCompleted.afterInstall(context, this, sessionSucceeded = true)
            }
            else -> {
                SessionInstaller.confirmation.value = null
                SessionInstaller.error.value = "Installation didn’t finish. Tap Install to retry."
            }
        }
    }
}
