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
    @Suppress("DEPRECATION")
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_MY_PACKAGE_REPLACED) return
        val pm = context.packageManager
        val pkg = context.packageName
        val installer = if (Build.VERSION.SDK_INT >= 30) pm.getInstallSourceInfo(pkg).installingPackageName
            else pm.getInstallerPackageName(pkg)
        val age = System.currentTimeMillis() - pm.getPackageInfo(pkg, 0).lastUpdateTime
        if (!AfterUpdate.canReturn(installer == pkg,
                context.getSystemService(PowerManager::class.java)?.isInteractive == true,
                context.getSystemService(KeyguardManager::class.java)?.isKeyguardLocked != false, age)) return
        if (!InstalledNotes.pending(context)) return
        try {
            context.startActivity(Intent(context, MainActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        } catch (_: SecurityException) {
            // Leave the notes pending for the next user launch.
        }
    }
}
