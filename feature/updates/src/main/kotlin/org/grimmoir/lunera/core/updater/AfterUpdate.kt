package org.grimmoir.lunera.core.updater

object AfterUpdate {
    fun shouldShow(firstInstall: Long, updated: Long, build: Int, seen: Int) =
        firstInstall > 0 && updated > firstInstall && build > seen

    fun canReturn(selfInstalled: Boolean, interactive: Boolean, locked: Boolean, age: Long) =
        selfInstalled && interactive && !locked && age in 0L..60_000L
}
