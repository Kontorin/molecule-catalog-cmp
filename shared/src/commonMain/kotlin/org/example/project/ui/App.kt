package org.example.project.ui

import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.List
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.PlainTooltip
import androidx.compose.material3.TooltipBox
import androidx.compose.material3.TooltipDefaults
import androidx.compose.material3.TooltipAnchorPosition
import androidx.compose.material3.rememberTooltipState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.LocalViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.rememberViewModelStoreOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.ui.NavDisplay
import androidx.savedstate.serialization.SavedStateConfiguration
import kotlinx.serialization.modules.SerializersModule
import kotlinx.serialization.modules.polymorphic
import kotlinx.serialization.modules.subclass
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.catalog_load_failed
import kotlinproject.shared.generated.resources.catalog_title
import kotlinproject.shared.generated.resources.chembl_not_configured
import kotlinproject.shared.generated.resources.favorite_star
import kotlinproject.shared.generated.resources.favorites
import kotlinproject.shared.generated.resources.open_catalog
import kotlinproject.shared.generated.resources.switch_to_dark_theme
import kotlinproject.shared.generated.resources.switch_to_light_theme
import kotlinproject.shared.generated.resources.theme_moon
import kotlinproject.shared.generated.resources.theme_sun
import org.jetbrains.compose.resources.painterResource
import kotlinproject.shared.generated.resources.switch_language
import org.example.project.data.store.AppPreferences
import org.example.project.data.store.KeyValueStore
import org.example.project.data.store.createKeyValueStore
import org.example.project.ui.catalog.CatalogScreen
import org.example.project.ui.catalog.CatalogViewModel
import org.example.project.ui.detail.MoleculeDetailScreen
import org.example.project.ui.detail.MoleculeDetailViewModel
import org.example.project.ui.favorites.FavoritesScreen
import org.example.project.ui.navigation.AppNavigation
import org.example.project.ui.navigation.CatalogSceneStrategy
import org.example.project.ui.navigation.Route
import org.example.project.ui.navigation.moleculeListPaneMetadata
import org.example.project.ui.appStringResource as stringResource

@Composable
fun App(
    language: String = "",
    onLanguageChange: ((String) -> Unit)? = null,
    store: KeyValueStore = remember { createKeyValueStore() },
    navigation: AppNavigation? = null,
) {
    val rootOwner = LocalViewModelStoreOwner.current ?: rememberViewModelStoreOwner(parent = null)
    val connection = viewModel<ChemblConnectionViewModel>(viewModelStoreOwner = rootOwner) {
        ChemblConnectionViewModel(store = store)
    }
    val repository = checkNotNull(connection.repository)
    val favorites = checkNotNull(connection.favorites)
    val favoriteMolecules by favorites.molecules.collectAsStateWithLifecycle()
    val favoriteIds = remember(favoriteMolecules) { favoriteMolecules.mapTo(mutableSetOf()) { it.chemblId } }
    val preferences = remember(store) { AppPreferences(store) }
    var darkTheme by remember(preferences) { mutableStateOf(preferences.darkTheme) }

    val nativeBackStack = rememberNavBackStack(remember { navigationConfiguration() }, Route.List)
    val webBackStack = navigation?.backStack?.collectAsStateWithLifecycle()?.value
    val backStack: List<NavKey> = webBackStack ?: nativeBackStack
    val inFavorites = backStack.lastOrNull { it !is Route.Detail } == Route.Favorites
    val selectedId = (backStack.lastOrNull() as? Route.Detail)?.id

    fun navigate(route: Route) {
        if (navigation != null) {
            navigation.navigate(route)
            return
        }
        val existing = nativeBackStack.indexOf(route)
        when {
            existing >= 0 -> repeat(nativeBackStack.lastIndex - existing) { nativeBackStack.removeLastOrNull() }
            route == Route.Favorites -> {
                repeat(nativeBackStack.lastIndex) { nativeBackStack.removeLastOrNull() }
                nativeBackStack.add(route)
            }
            else -> nativeBackStack.add(route)
        }
    }

    fun back() {
        if (navigation != null) {
            navigation.back()
        } else if (nativeBackStack.size > 1) {
            nativeBackStack.removeLastOrNull()
        }
    }

    CompositionLocalProvider(LocalAppLanguage provides language, LocalViewModelStoreOwner provides rootOwner) {
        MoleculeCatalogTheme(darkTheme = darkTheme) {
            Scaffold(
                modifier = Modifier.fillMaxSize(),
                topBar = {
                    CatalogAppBar(
                        inFavorites = inFavorites,
                        darkTheme = darkTheme,
                        onChangeSection = { navigate(if (inFavorites) Route.List else Route.Favorites) },
                        onToggleTheme = {
                            darkTheme = !darkTheme
                            preferences.saveDarkTheme(darkTheme)
                        },
                        onToggleLanguage = onLanguageChange?.let { change ->
                            { change(if (language == "en") "ru" else "en") }
                        },
                    )
                },
            ) { contentPadding ->
                BoxWithConstraints(Modifier.fillMaxSize().padding(contentPadding)) {
                    val wide = maxWidth >= 840.dp
                    val scenes = remember(wide) { if (wide) listOf(CatalogSceneStrategy) else emptyList() }
                    NavDisplay(
                        backStack = backStack,
                        entryDecorators = listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator(),
                        ),
                        sceneStrategies = scenes,
                        modifier = Modifier.fillMaxSize(),
                        onBack = ::back,
                        transitionSpec = {
                            (slideInHorizontally { width -> width / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { width -> -width / 8 } + fadeOut())
                        },
                        popTransitionSpec = {
                            (slideInHorizontally { width -> -width / 4 } + fadeIn()) togetherWith
                                (slideOutHorizontally { width -> width / 8 } + fadeOut())
                        },
                        entryProvider = entryProvider {
                            entry<Route.List>(metadata = moleculeListPaneMetadata) {
                                val catalogViewModel = viewModel { CatalogViewModel(repository) }
                                val state by catalogViewModel.state.collectAsStateWithLifecycle()
                                CatalogScreen(
                                    state = state,
                                    onQueryChange = catalogViewModel::onQueryChange,
                                    onLoadNextPage = catalogViewModel::onLoadNextPage,
                                    onRetry = catalogViewModel::onRetry,
                                    onMoleculeClick = { id -> navigate(Route.Detail(id)) },
                                    favoriteIds = favoriteIds,
                                    selectedId = selectedId,
                                    onToggleFavorite = favorites::toggle,
                                    loadError = if (connection.isConfigured) Res.string.catalog_load_failed
                                    else Res.string.chembl_not_configured,
                                )
                            }
                            entry<Route.Favorites>(metadata = moleculeListPaneMetadata) {
                                FavoritesScreen(
                                    molecules = favoriteMolecules,
                                    selectedId = selectedId,
                                    onMoleculeClick = { id -> navigate(Route.Detail(id)) },
                                    onToggleFavorite = favorites::toggle,
                                )
                            }
                            entry<Route.Detail> { route ->
                                val detailViewModel = viewModel {
                                    MoleculeDetailViewModel(repository, route.id)
                                }
                                val state by detailViewModel.state.collectAsStateWithLifecycle()
                                MoleculeDetailScreen(
                                    state = state,
                                    onRetry = detailViewModel::onRetry,
                                    onMoleculeClick = { id -> navigate(Route.Detail(id)) },
                                    onBack = ::back,
                                    favorite = route.id in favoriteIds,
                                    onToggleFavorite = favorites::toggle,
                                )
                            }
                        },
                    )
                }
            }
        }
    }
}

private fun navigationConfiguration() = SavedStateConfiguration {
    serializersModule = SerializersModule {
        polymorphic(NavKey::class) {
            subclass(Route.List::class, Route.List.serializer())
            subclass(Route.Favorites::class, Route.Favorites.serializer())
            subclass(Route.Detail::class, Route.Detail.serializer())
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CatalogAppBar(
    inFavorites: Boolean,
    darkTheme: Boolean,
    onChangeSection: () -> Unit,
    onToggleTheme: () -> Unit,
    onToggleLanguage: (() -> Unit)?,
) {
    val sectionAction = stringResource(if (inFavorites) Res.string.open_catalog else Res.string.favorites)
    val themeAction = stringResource(
        if (darkTheme) Res.string.switch_to_light_theme else Res.string.switch_to_dark_theme,
    )
    TopAppBar(
        title = {
            Text(
                text = stringResource(if (inFavorites) Res.string.favorites else Res.string.catalog_title),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        },
        actions = {
            ToolbarAction(sectionAction, onChangeSection) {
                if (inFavorites) {
                    Icon(Icons.AutoMirrored.Filled.List, contentDescription = sectionAction)
                } else {
                    Icon(painterResource(Res.drawable.favorite_star), contentDescription = sectionAction)
                }
            }
            if (onToggleLanguage != null) {
                TextButton(onClick = onToggleLanguage) { Text(stringResource(Res.string.switch_language)) }
            }
            ToolbarAction(themeAction, onToggleTheme) {
                Icon(
                    painterResource(if (darkTheme) Res.drawable.theme_sun else Res.drawable.theme_moon),
                    contentDescription = themeAction,
                )
            }
        },
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ToolbarAction(label: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    TooltipBox(
        positionProvider = TooltipDefaults.rememberTooltipPositionProvider(TooltipAnchorPosition.Below),
        tooltip = { PlainTooltip { Text(label) } },
        state = rememberTooltipState(),
    ) {
        IconButton(onClick = onClick, content = icon)
    }
}
