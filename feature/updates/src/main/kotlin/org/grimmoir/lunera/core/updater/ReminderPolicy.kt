package org.grimmoir.lunera.core.updater

object ReminderPolicy {
    const val CHECK_MINUTES = 15L
    const val DAY = 86_400_000L
    fun label(preview: Boolean) = if (preview) "Pre-release" else "Stable release"
    fun eligible(tag: String, preview: Boolean, previews: Boolean, snoozed: String?, until: Long, now: Long) =
        (!preview || previews) && (snoozed != tag || now >= until)
}
