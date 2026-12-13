package org.grimmoir.lunera.core.updater

import android.app.Activity
import android.content.Intent
import android.os.Bundle
import kotlinx.coroutines.flow.MutableStateFlow
import org.grimmoir.lunera.MainActivity

// Only a deliberate tap may arm installation. MainActivity's public intents never do.
internal object InstallRequest {
    val version = MutableStateFlow<String?>(null)
}

/** Private destination for the immutable Update notification action. */
class UpdateActionActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            InstallRequest.version.value = intent.getStringExtra("version")
            startActivity(Intent(this, MainActivity::class.java).setAction(UpdateReminders.OPEN)
                .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP))
        }
        finish()
    }
}
