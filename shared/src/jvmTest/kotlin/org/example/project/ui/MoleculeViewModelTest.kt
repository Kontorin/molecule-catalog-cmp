package org.example.project.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.ViewModelStore
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.sun.net.httpserver.HttpServer
import java.net.InetSocketAddress
import java.util.concurrent.Executors
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.Continuation
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.coroutines.suspendCoroutine
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFails
import kotlin.test.assertIs
import kotlin.test.assertNotSame
import kotlin.test.assertNull
import kotlin.test.assertSame
import kotlin.test.assertTrue
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.job
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import org.example.project.domain.MoleculeRepository
import org.example.project.domain.catalog.Molecule
import org.example.project.domain.catalog.MoleculePage
import org.example.project.ui.catalog.AppendState
import org.example.project.ui.catalog.BackgroundCatalogPageMerger
import org.example.project.ui.catalog.CatalogContent
import org.example.project.ui.catalog.CatalogViewModel
import org.example.project.ui.detail.MoleculeDetailState
import org.example.project.ui.detail.MoleculeDetailViewModel
import org.example.project.ui.detail.ParentState

@OptIn(ExperimentalCoroutinesApi::class)
class MoleculeViewModelTest {
    @Test
    fun retainedRootStoreKeepsRepositoryUsableUntilCleared() = viewModelTest { store ->
        val requests = AtomicInteger()
        val server = HttpServer.create(InetSocketAddress("127.0.0.1", 0), 0)
        server.createContext("/molecule/CHEMBL5.json") { exchange ->
            requests.incrementAndGet()
            val body = """{"molecule_chembl_id":"CHEMBL5"}""".encodeToByteArray()
            exchange.responseHeaders.set("Content-Type", "application/json")
            exchange.sendResponseHeaders(200, body.size.toLong())
            exchange.responseBody.use { it.write(body) }
        }
        server.start()
        try {
            val initialOwner = store.create { ChemblConnectionViewModel("http://127.0.0.1:${server.address.port}") }
            val repository = checkNotNull(initialOwner.repository)
            assertEquals("CHEMBL5", repository.getMolecule("CHEMBL5")?.chemblId)

            val retainedOwner = store.create<ChemblConnectionViewModel> { error("Root store already has its connection") }
            assertSame(initialOwner, retainedOwner)
            assertSame(repository, retainedOwner.repository)
            assertEquals("CHEMBL5", repository.getMolecule("CHEMBL5")?.chemblId)

            store.clear()
            assertFails { repository.getMolecule("CHEMBL5") }
            assertEquals(2, requests.get())
        } finally {
            store.clear()
            server.stop(0)
        }
    }

    @Test
    fun nativePageMergeReadsRowsOffTheCallingThread() = runTest {
        Executors.newSingleThreadExecutor().asCoroutineDispatcher().use { ui ->
            val merged = withContext(ui) {
                val callingThread = Thread.currentThread()
                BackgroundCatalogPageMerger().append(object : AbstractList<Molecule>() {
                    override val size: Int = 2

                    override fun get(index: Int): Molecule {
                        assertNotSame(callingThread, Thread.currentThread())
                        return molecule("duplicate")
                    }
                })
            }
            assertEquals("duplicate", merged.single().chemblId)
        }
    }

    @Test
    fun debounceAndNewSearchRejectLateSuccess() = viewModelTest { store ->
        lateinit var pending: Continuation<MoleculePage>
        lateinit var oldJob: Job
        val repository = RecordingRepository(page = { request ->
            when (request.query) {
                "old" -> {
                    oldJob = currentCoroutineContext().job
                    suspendCoroutine { pending = it }
                }
                "new" -> page("new")
                else -> page()
            }
        })
        val viewModel = catalogModel(store, repository)
        runCurrent()
        viewModel.onQueryChange("o")
        viewModel.onQueryChange(" old ")
        advanceTimeBy(299)
        assertEquals(listOf(PageRequest("", 0)), repository.pages)
        advanceTimeBy(1)
        runCurrent()
        assertEquals(PageRequest("old", 0), repository.pages.last())

        viewModel.onQueryChange("new")
        assertTrue(oldJob.isCancelled)
        advanceTimeBy(300)
        runCurrent()
        val latest = viewModel.results()
        assertEquals(listOf("new"), latest.molecules.map(Molecule::chemblId))

        pending.resume(page("obsolete"))
        runCurrent()
        assertSame(latest, viewModel.results())
        assertEquals(listOf(PageRequest("", 0), PageRequest("old", 0), PageRequest("new", 0)), repository.pages)
    }

    @Test
    fun newQueryCancelsAppendAndRejectsLateFailure() = viewModelTest { store ->
        lateinit var pending: Continuation<MoleculePage>
        lateinit var appendJob: Job
        val repository = RecordingRepository(page = { request ->
            if (request.offset != 0) {
                appendJob = currentCoroutineContext().job
                suspendCoroutine { pending = it }
            } else if (request.query.isEmpty()) {
                page("first", next = 20)
            } else {
                page()
            }
        })
        val viewModel = catalogModel(store, repository)
        runCurrent()
        viewModel.onLoadNextPage(viewModel.results())
        runCurrent()
        assertEquals(AppendState.Loading, viewModel.results().append)

        viewModel.onQueryChange("missing")
        assertTrue(appendJob.isCancelled)
        advanceTimeBy(300)
        runCurrent()
        val latest = viewModel.results()
        assertEquals(0, latest.totalCount)
        assertTrue(latest.molecules.isEmpty())

        pending.resumeWithException(IllegalStateException("Late server error"))
        runCurrent()
        assertSame(latest, viewModel.results())
        assertEquals(PageRequest("missing", 0), repository.pages.last())
    }

    @Test
    fun appendFailurePreservesRowsAndRetryUsesSameOffsetOnce() = viewModelTest { store ->
        var attempts = 0
        val repository = RecordingRepository(page = { request ->
            when {
                request.query.isEmpty() -> page()
                request.offset == 0 -> page("a", "b", total = 53, next = 17)
                attempts++ == 0 -> error("HTTP 500")
                else -> page("b", "c", total = 53)
            }
        })
        val viewModel = catalogModel(store, repository)
        viewModel.onQueryChange(" nalidix ")
        advanceTimeBy(300)
        runCurrent()
        val first = viewModel.results()
        viewModel.onLoadNextPage(first)
        viewModel.onLoadNextPage(first)
        runCurrent()

        val failed = viewModel.results()
        assertEquals(AppendState.Failed, failed.append)
        assertSame(first.molecules, failed.molecules)
        assertEquals(53, failed.totalCount)
        assertEquals(17, failed.nextOffset)
        viewModel.onLoadNextPage(failed)
        runCurrent()
        assertEquals(1, attempts)

        viewModel.onRetry()
        viewModel.onRetry()
        runCurrent()
        val complete = viewModel.results()
        assertEquals(listOf("a", "b", "c"), complete.molecules.map(Molecule::chemblId))
        assertEquals(AppendState.Idle, complete.append)
        assertNull(complete.nextOffset)
        viewModel.onLoadNextPage(complete)
        runCurrent()
        assertEquals(listOf(PageRequest("nalidix", 17), PageRequest("nalidix", 17)), repository.pages.filter { it.offset != 0 })
    }

    @Test
    fun firstPageFailureCanBeRetried() = viewModelTest { store ->
        var attempts = 0
        val repository = RecordingRepository(page = {
            if (attempts++ == 0) error("HTTP 500")
            page("recovered")
        })
        val viewModel = catalogModel(store, repository)
        runCurrent()
        assertEquals(CatalogContent.Failed, viewModel.state.value.content)

        viewModel.onRetry()
        runCurrent()
        assertEquals("recovered", viewModel.results().molecules.single().chemblId)
        assertEquals(listOf(PageRequest("", 0), PageRequest("", 0)), repository.pages)
    }

    @Test
    fun parentFailureLeavesDetailAndRetryOnlyLoadsParent() = viewModelTest { store ->
        val salt = molecule("CHEMBL1255939", parent = "CHEMBL5")
        val parent = molecule("CHEMBL5", parent = "CHEMBL5")
        var attempts = 0
        val repository = RecordingRepository(detail = { id ->
            when {
                id == salt.chemblId -> salt
                attempts++ == 0 -> error("HTTP 500")
                else -> parent
            }
        })
        val viewModel = store.create { MoleculeDetailViewModel(repository, salt.chemblId) }
        runCurrent()
        val failed = assertIs<MoleculeDetailState.Loaded>(viewModel.state.value)
        assertSame(salt, failed.molecule)
        assertEquals(ParentState.Failed(parent.chemblId), failed.parent)

        viewModel.onRetry()
        runCurrent()
        assertEquals(MoleculeDetailState.Loaded(salt, ParentState.Loaded(parent)), viewModel.state.value)
        assertEquals(listOf(salt.chemblId, parent.chemblId, parent.chemblId), repository.details)
    }

    @Test
    fun detailCanRetryAnErrorAndDistinguishesNotFound() = viewModelTest { store ->
        var attempts = 0
        val repository = RecordingRepository(detail = {
            if (attempts++ == 0) error("HTTP 500")
            null
        })
        val viewModel = store.create { MoleculeDetailViewModel(repository, "missing") }
        runCurrent()
        assertEquals(MoleculeDetailState.Failed, viewModel.state.value)

        viewModel.onRetry()
        runCurrent()
        assertEquals(MoleculeDetailState.NotFound, viewModel.state.value)
        viewModel.onRetry()
        runCurrent()
        assertEquals(listOf("missing", "missing"), repository.details)
    }

    @Test
    fun detailSkipsSelfParent() = viewModelTest { store ->
        val molecule = molecule("CHEMBL5", parent = " CHEMBL5 ")
        val repository = RecordingRepository(detail = { molecule })
        val viewModel = store.create { MoleculeDetailViewModel(repository, molecule.chemblId) }
        runCurrent()
        assertEquals(MoleculeDetailState.Loaded(molecule, ParentState.None), viewModel.state.value)
        assertEquals(listOf(molecule.chemblId), repository.details)
    }

    @Test
    fun clearingDetailCancelsParentRequest() = viewModelTest { store ->
        var parentCancelled = false
        val salt = molecule("salt", parent = "parent")
        val repository = RecordingRepository(detail = { id ->
            if (id == salt.chemblId) salt
            else try {
                awaitCancellation()
            } finally {
                parentCancelled = true
            }
        })
        val viewModel = store.create { MoleculeDetailViewModel(repository, salt.chemblId) }
        runCurrent()
        val loading = MoleculeDetailState.Loaded(salt, ParentState.Loading)
        assertEquals(loading, viewModel.state.value)

        store.clear()
        runCurrent()
        assertTrue(parentCancelled)
        assertEquals(loading, viewModel.state.value)
    }

    private fun viewModelTest(test: suspend TestScope.(ViewModelStore) -> Unit) = runTest {
        val store = ViewModelStore()
        Dispatchers.setMain(StandardTestDispatcher(testScheduler))
        try {
            test(store)
        } finally {
            store.clear()
            runCurrent()
            Dispatchers.resetMain()
        }
    }

    private inline fun <reified T : ViewModel> ViewModelStore.create(crossinline create: () -> T): T {
        val factory = viewModelFactory { initializer { create() } }
        return ViewModelProvider.create(this, factory)[T::class]
    }

    private fun TestScope.catalogModel(store: ViewModelStore, repository: MoleculeRepository): CatalogViewModel =
        store.create { CatalogViewModel(repository) { BackgroundCatalogPageMerger(StandardTestDispatcher(testScheduler)) } }

    private fun CatalogViewModel.results(): CatalogContent.Results = assertIs(state.value.content)
}

private data class PageRequest(val query: String, val offset: Int)

private class RecordingRepository(
    private val page: suspend (PageRequest) -> MoleculePage = { error("Unexpected catalog request") },
    private val detail: suspend (String) -> Molecule? = { error("Unexpected detail request") },
) : MoleculeRepository {
    val pages = mutableListOf<PageRequest>()
    val details = mutableListOf<String>()

    override suspend fun getMolecules(query: String, offset: Int, limit: Int): MoleculePage {
        assertEquals(20, limit)
        val request = PageRequest(query, offset)
        pages += request
        return page(request)
    }

    override suspend fun getMolecule(id: String): Molecule? {
        details += id
        return detail(id)
    }
}

private fun molecule(id: String, parent: String? = null): Molecule =
    Molecule(id, preferredName = null, formula = null, molecularWeight = null, parentChemblId = parent)

private fun page(vararg ids: String, total: Int = ids.size, next: Int? = null): MoleculePage =
    MoleculePage(ids.map { molecule(it) }, total, next)
