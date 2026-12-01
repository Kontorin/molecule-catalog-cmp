package org.example.project.ui.catalog

import kotlinx.collections.immutable.persistentHashSetOf
import kotlinx.collections.immutable.persistentListOf
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.example.project.domain.catalog.Molecule

internal interface CatalogPageMerger : AutoCloseable {
    suspend fun append(items: List<Molecule>): List<Molecule>
}

internal expect fun createCatalogPageMerger(): CatalogPageMerger

internal class BackgroundCatalogPageMerger(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) : CatalogPageMerger {
    private var seenIds = persistentHashSetOf<String>()
    private var molecules = persistentListOf<Molecule>()

    override suspend fun append(items: List<Molecule>): List<Molecule> = withContext(dispatcher) {
        val ids = seenIds.builder()
        val newItems = items.filter { ids.add(it.chemblId) }
        molecules = molecules.addingAll(newItems)
        seenIds = ids.build()
        molecules
    }

    override fun close() = Unit
}
