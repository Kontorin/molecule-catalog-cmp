package org.example.project.ui.catalog

import org.example.project.domain.catalog.Molecule

data class CatalogState(
    val query: String = "",
    val content: CatalogContent = CatalogContent.Loading,
)

sealed interface CatalogContent {
    data object Loading : CatalogContent
    data object Failed : CatalogContent

    data class Results(
        val molecules: List<Molecule>,
        val totalCount: Int,
        val nextOffset: Int?,
        val append: AppendState = AppendState.Idle,
        val fromCache: Boolean = false,
    ) : CatalogContent
}

enum class AppendState { Idle, Loading, Failed }
