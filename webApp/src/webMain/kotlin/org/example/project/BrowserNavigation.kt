package org.example.project

import kotlin.js.toJsString
import kotlinx.browser.window
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.example.project.ui.navigation.AppNavigation
import org.example.project.ui.navigation.Route

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
internal class BrowserNavigation : AppNavigation {
    private var entry = readEntry()
    private val currentStack = MutableStateFlow(entry.routes)
    override val backStack = currentStack.asStateFlow()

    init {
        window.addEventListener("popstate", { restoreEntry() })
        window.addEventListener("hashchange", { restoreEntry() })
    }

    override fun navigate(route: Route) {
        if (route == entry.routes.last()) return

        val routes = when (route) {
            Route.List -> listOf(Route.List)
            Route.Favorites -> listOf(Route.List, Route.Favorites)
            is Route.Detail -> {
                val previousIndex = entry.routes.indexOf(route)
                if (previousIndex < 0) entry.routes + route else entry.routes.take(previousIndex + 1)
            }
        }
        val next = HistoryEntry(routes, pushedByApp = true)
        window.history.pushState(next.encode().toJsString(), "", route.toHash())
        show(next)
    }

    override fun back() {
        if (entry.routes.size == 1) return
        if (entry.pushedByApp) {
            window.history.back()
        } else {
            val previous = HistoryEntry(entry.routes.dropLast(1), pushedByApp = false)
            window.history.replaceState(previous.encode().toJsString(), "", previous.routes.last().toHash())
            show(previous)
        }
    }

    private fun restoreEntry() = show(readEntry())

    private fun show(next: HistoryEntry) {
        entry = next
        currentStack.value = next.routes
    }

    private fun readEntry(): HistoryEntry {
        val route = parseHash(window.location.hash) ?: Route.List
        val saved = parseHistoryEntry(window.history.state?.toString())
        if (saved != null && saved.routes.last() == route) return saved

        val routes = if (route == Route.List) listOf(Route.List) else listOf(Route.List, route)
        val initial = HistoryEntry(routes, pushedByApp = false)
        window.history.replaceState(initial.encode().toJsString(), "", route.toHash())
        return initial
    }
}

private data class HistoryEntry(val routes: List<Route>, val pushedByApp: Boolean) {
    fun encode(): String {
        val origin = if (pushedByApp) "pushed" else "initial"
        return "$HISTORY_PREFIX|$origin|${routes.joinToString("|", transform = Route::toHash)}"
    }
}

private fun parseHistoryEntry(state: String?): HistoryEntry? {
    val parts = state?.split('|') ?: return null
    if (parts.size < 3 || parts[0] != HISTORY_PREFIX) return null

    val pushedByApp = when (parts[1]) {
        "pushed" -> true
        "initial" -> false
        else -> return null
    }
    val routes = parts.drop(2).map { parseHash(it) ?: return null }
    if (routes.first() != Route.List) return null
    return HistoryEntry(routes, pushedByApp)
}

private fun Route.toHash(): String = when (this) {
    Route.List -> "#/catalog"
    Route.Favorites -> "#/favorites"
    is Route.Detail -> "#/molecule/$id"
}

private fun parseHash(hash: String): Route? = when (hash) {
    "#/catalog" -> Route.List
    "#/favorites" -> Route.Favorites
    else -> {
        val id = hash.removePrefix("#/molecule/")
        if (hash == id || !chemblId.matches(id)) null else Route.Detail(id.uppercase())
    }
}

private const val HISTORY_PREFIX = "molecule-catalog-v1"
private val chemblId = Regex("CHEMBL[0-9]+", RegexOption.IGNORE_CASE)
