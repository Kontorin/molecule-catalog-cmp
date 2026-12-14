package org.example.project.data.chembl

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import org.example.project.data.favorites.FavoritesStore
import org.example.project.data.store.KeyValueStore
import org.example.project.data.store.getJson
import org.example.project.domain.MoleculeLookup
import org.example.project.domain.MoleculeRepository
import org.example.project.domain.catalog.Molecule
import org.example.project.domain.catalog.MoleculePage

internal class CachedMoleculeRepository(
    private val network: MoleculeRepository?,
    private val store: KeyValueStore,
    private val favorites: FavoritesStore,
) : MoleculeRepository {
    private val cacheLock = Mutex()

    override suspend fun getMolecules(query: String, offset: Int, limit: Int): MoleculePage {
        require(offset >= 0) { "offset must be non-negative" }
        require(limit > 0) { "limit must be positive" }
        val request = CatalogRequest(query.trim(), offset, limit)
        return loadWithCache(
            load = { source -> source.getMolecules(request.query, request.offset, request.limit) },
            read = {
                readPages().firstOrNull { it.request == request }
                    ?.page
                    ?.copy(fromCache = true)
            },
            write = { page -> rememberPage(CachedPage(request, page)) },
        )
    }

    override suspend fun getMolecule(id: String): Molecule? = getMoleculeWithSource(id).molecule

    override suspend fun getMoleculeWithSource(id: String): MoleculeLookup = loadWithCache(
        load = { source -> MoleculeLookup(source.getMolecule(id)) },
        read = { findMolecule(id) },
        write = { lookup -> lookup.molecule?.let(::rememberDetail) },
    )

    private suspend fun <T : Any> loadWithCache(
        load: suspend (MoleculeRepository) -> T,
        read: () -> T?,
        write: (T) -> Unit,
    ): T {
        val result = try {
            val source = checkNotNull(network) { "ChEMBL is not configured" }
            withTimeoutOrNull(NETWORK_TIMEOUT_MS) { load(source) }
                ?: error("ChEMBL request timed out")
        } catch (error: CancellationException) {
            throw error
        } catch (error: Exception) {
            currentCoroutineContext().ensureActive()
            return withCache(read) ?: throw error
        }
        withCache { write(result) }
        return result
    }

    private fun rememberPage(page: CachedPage) {
        val recent = listOf(page) + readPages().filterNot { it.request == page.request }
        val retained = recent.take(MAX_PAGES)
        // Keep the first catalog page available after many searches.
        val home = recent.firstOrNull { it.request.query.isEmpty() && it.request.offset == 0 }
        val pages = if (home != null && home !in retained) retained.dropLast(1) + home else retained
        store.put(PAGES_KEY, Json.encodeToString(pages))
    }

    private fun rememberDetail(molecule: Molecule) {
        val recent = readDetails().filterNot { it.chemblId == molecule.chemblId }
        store.put(DETAILS_KEY, Json.encodeToString((listOf(molecule) + recent).take(MAX_DETAILS)))
    }

    private fun findMolecule(id: String): MoleculeLookup? {
        readDetails().firstOrNull { it.chemblId == id }?.let {
            return MoleculeLookup(it, fromCache = true)
        }
        val summary = favorites.find(id)
            ?: readPages().firstNotNullOfOrNull { page -> page.page.items.firstOrNull { it.chemblId == id } }
        return summary?.let { MoleculeLookup(it, fromCache = true, isSummary = true) }
    }

    private fun readPages(): List<CachedPage> = store.getJson<List<CachedPage>>(PAGES_KEY).orEmpty()

    private fun readDetails(): List<Molecule> = store.getJson<List<Molecule>>(DETAILS_KEY).orEmpty()

    private suspend fun <T> withCache(action: () -> T): T = withContext(Dispatchers.Default) {
        cacheLock.withLock { action() }
    }

    @Serializable
    private data class CatalogRequest(val query: String, val offset: Int, val limit: Int)

    @Serializable
    private data class CachedPage(val request: CatalogRequest, val page: MoleculePage)

    private companion object {
        const val PAGES_KEY = "chembl.catalog.v1"
        const val DETAILS_KEY = "chembl.details.v1"
        const val MAX_PAGES = 32
        const val MAX_DETAILS = 128
        const val NETWORK_TIMEOUT_MS = 8_000L
    }
}
