package org.example.project.ui.catalog

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.entries_in_catalog
import kotlinproject.shared.generated.resources.library_title
import kotlinproject.shared.generated.resources.next_page_load_failed
import kotlinproject.shared.generated.resources.nothing_found
import kotlinproject.shared.generated.resources.scroll_to_top
import kotlinx.coroutines.launch
import kotlinproject.shared.generated.resources.search_by_name
import kotlinx.coroutines.flow.first
import org.example.project.domain.catalog.Molecule
import org.example.project.ui.CachedDataLabel
import org.example.project.ui.LoadError
import org.example.project.ui.LoadingStatus
import org.jetbrains.compose.resources.StringResource
import org.example.project.ui.appStringResource as stringResource

private const val HEADER_ITEMS = 2
private const val PREFETCH_DISTANCE = 3

@Composable
fun CatalogScreen(
    state: CatalogState,
    onQueryChange: (String) -> Unit,
    onLoadNextPage: (CatalogContent.Results) -> Unit,
    onRetry: () -> Unit,
    onMoleculeClick: (String) -> Unit,
    favoriteIds: Set<String>,
    selectedId: String?,
    onToggleFavorite: (Molecule) -> Unit,
    loadError: StringResource,
) {
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()
    val showScrollToTop by remember {
        derivedStateOf { listState.firstVisibleItemIndex > 0 }
    }
    val query = state.query.trim()
    var displayedQuery by rememberSaveable { mutableStateOf(query) }
    LaunchedEffect(query) {
        if (displayedQuery != query) {
            listState.scrollToItem(0)
            displayedQuery = query
        }
    }

    val content = state.content
    if (content is CatalogContent.Results && content.nextOffset != null && content.append == AppendState.Idle) {
        LaunchedEffect(content) {
            snapshotFlow {
                val layout = listState.layoutInfo
                val lastVisible = layout.visibleItemsInfo.lastOrNull()?.index ?: return@snapshotFlow false
                layout.totalItemsCount == content.molecules.size + HEADER_ITEMS &&
                    lastVisible >= layout.totalItemsCount - 1 - PREFETCH_DISTANCE
            }.first { it }
            onLoadNextPage(content)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 88.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                OutlinedTextField(
                    value = state.query,
                    onValueChange = onQueryChange,
                    label = { Text(stringResource(Res.string.search_by_name)) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            item {
                Column(modifier = Modifier.padding(bottom = 8.dp)) {
                    Text(
                        text = stringResource(Res.string.library_title),
                        style = MaterialTheme.typography.headlineSmall,
                    )
                    if (content is CatalogContent.Results) {
                        Text(
                            text = "${content.totalCount} ${stringResource(Res.string.entries_in_catalog)}",
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        if (content.fromCache) CachedDataLabel()
                    }
                }
            }

            when (content) {
                CatalogContent.Loading -> item { LoadingStatus() }
                CatalogContent.Failed -> item { LoadError(loadError, onRetry) }
                is CatalogContent.Results -> {
                    if (content.molecules.isEmpty() && content.nextOffset == null) {
                        item {
                            Text(
                                text = stringResource(Res.string.nothing_found),
                                style = MaterialTheme.typography.titleMedium,
                            )
                        }
                    }
                    items(items = content.molecules, key = { it.chemblId }) { molecule ->
                        MoleculeListCard(
                            molecule = molecule,
                            selected = molecule.chemblId == selectedId,
                            favorite = molecule.chemblId in favoriteIds,
                            onClick = { onMoleculeClick(molecule.chemblId) },
                            onToggleFavorite = { onToggleFavorite(molecule) },
                        )
                    }
                    when (content.append) {
                        AppendState.Idle -> Unit
                        AppendState.Loading -> item { LoadingStatus() }
                        AppendState.Failed -> item { LoadError(Res.string.next_page_load_failed, onRetry) }
                    }
                }
            }
        }

        if (showScrollToTop) {
            ExtendedFloatingActionButton(
                onClick = { scope.launch { listState.animateScrollToItem(0) } },
                modifier = Modifier.align(Alignment.BottomEnd).padding(16.dp),
                icon = { Icon(Icons.Filled.KeyboardArrowUp, contentDescription = null) },
                text = { Text(stringResource(Res.string.scroll_to_top)) },
            )
        }
    }
}
