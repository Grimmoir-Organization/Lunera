package org.grimmoir.lunera.core.updater

object ReminderPolicy {
    const val CHECK_MINUTES = 15L
    const val BACKGROUND = "scheduled-release-check"
    const val RETRIES = 4
    // GitHub exposes the title and body in its release feed, without downloading the APK.
    private val titleCode = Regex("""\((?:[Bb]uild\s+)?([1-9]\d*)\)\s*$""")
    private val bodyCode = Regex("""(?im)^Build[ ]+\*\*([1-9]\d*)\*\*(?:\s|$)""")
    fun buildNumber(title: String, body: String): Int =
        (titleCode.find(title) ?: bodyCode.find(body))?.groupValues?.get(1)?.toIntOrNull() ?: 0

    fun newer(tag: String, code: Int, installed: String, installedCode: Int): Boolean {
        if (code > 0 && code <= installedCode) return false
        return isNewerVersion(tag, installed) ||
            (tag.removePrefix("v") == installed && code > installedCode)
    }

    fun key(tag: String, code: Int) = if (code > 0) "$tag#$code" else tag
    fun labelWithBuild(tag: String, code: Int) = if (code > 0) "$tag · Build $code" else tag

    const val DAY = 86_400_000L
    fun label(preview: Boolean) = if (preview) "Pre-release" else "Stable release"
    fun eligible(tag: String, preview: Boolean, previews: Boolean, snoozed: String?, until: Long, now: Long) =
        (!preview || previews) && (snoozed != tag || now >= until)
}
