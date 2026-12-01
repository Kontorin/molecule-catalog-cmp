package org.example.project.ui.catalog

import kotlinx.collections.immutable.PersistentList
import kotlinx.collections.immutable.persistentListOf
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.example.project.data.chembl.createChemblWorker
import org.example.project.data.chembl.request
import org.example.project.domain.catalog.Molecule

internal actual fun createCatalogPageMerger(): CatalogPageMerger = BrowserCatalogPageMerger()

private class BrowserCatalogPageMerger : CatalogPageMerger {
    private val worker = lazy(::createChemblWorker)
    private var rows = CatalogRows()
    private var closed = false

    override suspend fun append(items: List<Molecule>): List<Molecule> {
        check(!closed)
        val reply = worker.value.request('a', Json.encodeToString(items.map(Molecule::chemblId)))
        val merged = Json.decodeFromString<MergedPage>(reply)
        rows = rows.withPage(merged, items)
        return rows
    }

    override fun close() {
        closed = true
        if (worker.isInitialized()) worker.value.terminate()
    }
}

@Serializable
private data class MergedPage(val start: Int, val accepted: List<Int>)

private data class CatalogChunk(val merged: MergedPage, val items: List<Molecule>)

/** Indexes already merged pages so the lazy list can read individual rows. */
private class CatalogRows(
    private val chunks: PersistentList<CatalogChunk> = persistentListOf(),
    override val size: Int = 0,
) : AbstractList<Molecule>() {
    fun withPage(merged: MergedPage, items: List<Molecule>): CatalogRows {
        check(merged.start == size)
        if (merged.accepted.isEmpty()) return this
        return CatalogRows(chunks.adding(CatalogChunk(merged, items)), merged.start + merged.accepted.size)
    }

    override fun get(index: Int): Molecule {
        if (index !in indices) throw IndexOutOfBoundsException("Catalog row $index, size $size")
        val chunkIndex = chunks.binarySearch { (merged) ->
            when {
                index < merged.start -> 1
                index >= merged.start + merged.accepted.size -> -1
                else -> 0
            }
        }
        val (merged, items) = chunks[chunkIndex]
        return items[merged.accepted[index - merged.start]]
    }
}
