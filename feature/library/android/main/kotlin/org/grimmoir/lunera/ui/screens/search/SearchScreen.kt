package org.grimmoir.lunera.ui.screens.search

import androidx.compose.runtime.Composable
import androidx.navigation.NavController
import org.grimmoir.lunera.ui.screens.library.LocalSongsScreen

/** Legacy launcher shortcut shares the library and never creates a search queue. */
@Composable
fun SearchScreen(navController: NavController) = LocalSongsScreen(navController, openFind = true)
