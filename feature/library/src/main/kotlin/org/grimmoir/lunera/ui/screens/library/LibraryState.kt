package org.grimmoir.lunera.ui.screens.library

enum class LibraryState { Loading, Ready, Empty, Filtered, Failed }

fun libraryState(total: Int, visible: Int, initialScan: Boolean?): LibraryState = when {
    visible > 0 -> LibraryState.Ready
    initialScan == null -> LibraryState.Loading
    !initialScan -> LibraryState.Failed
    total == 0 -> LibraryState.Empty
    else -> LibraryState.Filtered
}
