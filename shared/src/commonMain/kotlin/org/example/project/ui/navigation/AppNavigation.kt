package org.example.project.ui.navigation

import kotlinx.coroutines.flow.StateFlow

interface AppNavigation {
    val backStack: StateFlow<List<Route>>

    fun navigate(route: Route)

    fun back()
}
