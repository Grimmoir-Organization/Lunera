package org.grimmoir.lunera.core.updater

/** An absent or unrelated release cannot establish the installed build's channel. */
object InstalledRelease {
    fun cacheKey(version: String) = "installed_preview_$version"

    fun matches(version: String, tag: String, draft: Boolean): Boolean =
        !draft && version.isNotBlank() &&
            tag.removePrefix("Create-").removePrefix("v") == version

    fun title(version: String, preview: Boolean?): String =
        if (preview == null) "Lunera $version" else "Lunera $version · ${ReminderPolicy.label(preview)}"
}
