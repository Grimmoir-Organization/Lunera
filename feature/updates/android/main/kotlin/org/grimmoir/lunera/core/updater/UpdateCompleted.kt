package org.grimmoir.lunera.core.updater

import android.app.KeyguardManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.PowerManager
import org.grimmoir.lunera.BuildConfig
import org.grimmoir.lunera.MainActivity

internal object InstalledNotes {
    private fun prefs(context: Context) = context.getSharedPreferences("installed_notes", Context.MODE_PRIVATE)

    @Suppress("DEPRECATION")
    fun pending(context: Context): Boolean {
        val info = context.packageManager.getPackageInfo(context.packageName, 0)
        return AfterUpdate.shouldShow(info.firstInstallTime, info.lastUpdateTime,
            BuildConfig.VERSION_CODE, prefs(context).getInt("seen", 0))
    }

    fun acknowledge(context: Context) {
        prefs(context).edit().putInt("seen", BuildConfig.VERSION_CODE).apply()
    }
}

/** Android may decline background activity starts. Opening the library later uses the same gate. */
class UpdateCompleted : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action == Intent.ACTION_MY_PACKAGE_REPLACED) {
            UpdateReminders.afterUpgrade(context)
            afterInstall(context, this, sessionSucceeded = false)
        }
    }

    companion object {
        private const val RETURN_ID = 21102
        private var opened = false
        private var attempted = false

        fun onOpened(context: Context) {
            opened = true
            androidx.core.app.NotificationManagerCompat.from(context).cancel(RETURN_ID)
        }

        @Suppress("DEPRECATION")
        fun afterInstall(context: Context, receiver: BroadcastReceiver, sessionSucceeded: Boolean) {
            // The private session callback and the replacement broadcast can arrive in either order.
            if (opened || attempted || !InstalledNotes.pending(context)) return
            val pm = context.packageManager
            val pkg = context.packageName
            val self = sessionSucceeded || runCatching {
                if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName == pkg
                else pm.getInstallerPackageName(pkg) == pkg
            }.getOrDefault(false)
            val age = System.currentTimeMillis() - pm.getPackageInfo(pkg, 0).lastUpdateTime
            if (!self || age !in 0L..60_000L) return
            attempted = true
            val launch = Intent(context, MainActivity::class.java)
                .putExtra(MainActivity.EXTRA_PLAY_INTRO, true)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            if (AfterUpdate.canReturn(self,
                    context.getSystemService(PowerManager::class.java)?.isInteractive == true,
                    context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false, age)) {
                runCatching { context.startActivity(launch) }
            }
            // A blocked background start can return normally. Check for an actual resume.
            val result = receiver.goAsync()
            val app = context.applicationContext
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try {
                    if (!opened && InstalledNotes.pending(app) && getUpdateNotificationsSetting(app)) {
                        org.grimmoir.lunera.core.UpdateNotificationHelper.showOpenAfterUpdate(app, launch, RETURN_ID)
                    }
                } finally {
                    result?.finish()
                }
            }, 3000L)
        }
    }
}
