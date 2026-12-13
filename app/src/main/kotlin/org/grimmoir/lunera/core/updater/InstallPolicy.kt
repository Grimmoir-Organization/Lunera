package org.grimmoir.lunera.core.updater

internal object InstallPolicy {
    fun canOpen(requested: String?, offered: String?, job: String?, ready: String?,
                resumed: Boolean, awaitingPermission: Boolean): Boolean =
        resumed && !awaitingPermission && !requested.isNullOrBlank() && requested == offered &&
            !job.isNullOrBlank() && job == ready

    fun matchesVersion(tag: String, versionName: String?): Boolean =
        !versionName.isNullOrBlank() && tag.removePrefix("v") == versionName
}
