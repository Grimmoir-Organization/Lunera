package org.grimmoir.lunera.ui.screens.search

private val searchSeparators = Regex("[^\\p{L}\\p{M}\\p{N}]+")

internal fun localSongSearchTerms(text: String): List<String> {
    val query = text.trim()
    if (query.isEmpty()) return emptyList()
    return query.split(searchSeparators).filter(String::isNotEmpty).ifEmpty { listOf(query) }
}

internal fun matchesLocalSongSearch(
    terms: List<String>,
    title: String,
    artists: Iterable<String>,
    album: String?,
): Boolean = terms.all { term ->
    title.contains(term, ignoreCase = true) ||
        artists.any { it.contains(term, ignoreCase = true) } ||
        album?.contains(term, ignoreCase = true) == true
}

internal inline fun <T> filterLocalSongs(
    songs: List<T>, terms: List<String>, matches: (T, List<String>) -> Boolean,
): List<T> = if (terms.isEmpty()) songs else songs.filter { matches(it, terms) }
