package org.example.project.ui.catalog

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.project.domain.MoleculeRepository
import org.example.project.ui.loadResult

class CatalogViewModel internal constructor(
    private val repository: MoleculeRepository,
    private val newPageMerger: () -> CatalogPageMerger,
) : ViewModel() {
    constructor(repository: MoleculeRepository) : this(repository, ::createCatalogPageMerger)

    private val mutableState = MutableStateFlow(CatalogState())
    val state = mutableState.asStateFlow()

    private var request: Job? = null
    private var pageMerger: CatalogPageMerger? = null

    init {
        loadFirstPage(state.value.query)
    }

    fun onQueryChange(query: String) {
        val current = state.value
        if (query.trim() == current.query.trim()) {
            mutableState.value = current.copy(query = query)
        } else {
            loadFirstPage(query, debounce = true)
        }
    }

    fun onLoadNextPage(expected: CatalogContent.Results) {
        if (state.value.content === expected && expected.append == AppendState.Idle) {
            loadNextPage(expected)
        }
    }

    fun onRetry() {
        val current = state.value
        when (val content = current.content) {
            CatalogContent.Failed -> loadFirstPage(current.query)
            is CatalogContent.Results -> if (content.append == AppendState.Failed) loadNextPage(content)
            CatalogContent.Loading -> Unit
        }
    }

    private fun loadFirstPage(query: String, debounce: Boolean = false) {
        request?.cancel()
        pageMerger?.close()
        val merger = newPageMerger()
        pageMerger = merger
        mutableState.value = CatalogState(query)
        request = viewModelScope.launch {
            if (debounce) delay(SEARCH_DELAY_MS)
            val result = loadResult { loadPage(query.trim(), 0, merger) }
            show(result.getOrElse { CatalogContent.Failed })
        }
    }

    private fun loadNextPage(current: CatalogContent.Results) {
        val offset = current.nextOffset ?: return
        val query = state.value.query.trim()
        val merger = checkNotNull(pageMerger)
        show(current.copy(append = AppendState.Loading))
        request = viewModelScope.launch {
            val result = loadResult { loadPage(query, offset, merger, current.fromCache) }
            show(result.getOrElse { current.copy(append = AppendState.Failed) })
        }
    }

    private suspend fun loadPage(
        query: String,
        offset: Int,
        merger: CatalogPageMerger,
        hasCachedPages: Boolean = false,
    ): CatalogContent {
        val page = repository.getMolecules(query = query, offset = offset)
        return CatalogContent.Results(
            molecules = merger.append(page.items),
            totalCount = page.totalCount,
            nextOffset = page.nextOffset,
            fromCache = hasCachedPages || page.fromCache,
        )
    }

    override fun onCleared() {
        pageMerger?.close()
    }

    private fun show(content: CatalogContent) {
        mutableState.value = state.value.copy(content = content)
    }

    private companion object {
        const val SEARCH_DELAY_MS = 300L
    }
}
