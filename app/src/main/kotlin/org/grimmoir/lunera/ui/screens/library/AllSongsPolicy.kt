package org.grimmoir.lunera.ui.screens.library

/** Paths include the storage volume. Only All Songs consumes this projection. */
internal object AllSongsPolicy {
    fun <T> filter(sorted: List<T>, folders: Map<String, List<String>>, excluded: Set<String>, id: (T) -> String): List<T> {
        if (excluded.isEmpty()) return sorted
        // Do not briefly expose excluded tracks before the index has been restored.
        val allowed = hashSetOf<String>()
        folders.forEach { (key, ids) -> if (key !in excluded) allowed.addAll(ids) }
        return sorted.filter { id(it) in allowed }
    }

    fun sameQueue(ids: List<String>, count: Int, queuedId: (Int) -> String): Boolean =
        ids.size == count && ids.indices.all { ids[it] == queuedId(it) }
}
