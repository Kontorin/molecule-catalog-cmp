package org.example.project.data.chembl

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.plugins.HttpResponseValidator
import io.ktor.client.request.accept
import io.ktor.client.request.prepareGet
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpStatusCode
import io.ktor.http.URLBuilder
import io.ktor.http.URLProtocol
import io.ktor.http.appendPathSegments
import io.ktor.http.isSuccess
import io.ktor.http.takeFrom
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import org.example.project.domain.MoleculeRepository
import org.example.project.domain.catalog.Molecule
import org.example.project.domain.catalog.MoleculePage

internal expect fun chemblEngine(): HttpClientEngineFactory<*>
internal expect suspend fun prepareChemblJson(body: String, isPage: Boolean): String

class ChemblHttpException(val statusCode: Int) : Exception("ChEMBL returned HTTP $statusCode")

/** [baseUrl] is the absolute ChEMBL data API root, supplied by the application. */
class ChemblMoleculeSource(baseUrl: String) : MoleculeRepository, AutoCloseable {
    private val apiRoot = URLBuilder().takeFrom(baseUrl.trim()).apply {
        require(host.isNotEmpty() && (protocol == URLProtocol.HTTP || protocol == URLProtocol.HTTPS)) {
            "ChEMBL base URL must be an absolute HTTP or HTTPS URL"
        }
    }.build()

    private val client = HttpClient(chemblEngine()) {
        expectSuccess = false
        HttpResponseValidator {
            handleResponseExceptionWithRequest { error, _ ->
                // Ktor's Wasm Fetch bridge wraps rejected requests in kotlin.Error.
                if (error is Error && error.message == "Fail to fetch") {
                    throw IllegalStateException("ChEMBL network request failed", error)
                }
            }
        }
    }
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun getMolecules(query: String, offset: Int, limit: Int): MoleculePage =
        withContext(Dispatchers.Default) {
            require(offset >= 0) { "offset must be non-negative" }
            require(limit > 0) { "limit must be positive" }
            val filter = query.trim()
            client.prepareGet {
                accept(ContentType.Application.Json)
                url {
                    takeFrom(apiRoot)
                    if (filter.isEmpty()) appendPathSegments("molecule.json")
                    else appendPathSegments("molecule", "search.json")
                    parameters["limit"] = limit.toString()
                    parameters["offset"] = offset.toString()
                    parameters["only"] = CATALOG_FIELDS
                    if (filter.isEmpty()) {
                        parameters["order_by"] = "molecule_chembl_id"
                    } else {
                        // Keep the server's relevance order while matching the name shown in the UI.
                        parameters["q"] = filter
                        parameters["pref_name__icontains"] = filter
                    }
                }
            }.execute { response ->
                response.status.requireSuccess()
                val page = json.decodeFromString<MoleculePageDto>(prepareChemblJson(response.bodyAsText(), isPage = true))
                MoleculePage(
                    items = page.molecules.map(MoleculeDto::toMolecule),
                    totalCount = page.pageMeta.totalCount,
                    nextOffset = page.pageMeta.next?.let(::parseNextOffset),
                )
            }
        }

    override suspend fun getMolecule(id: String): Molecule? = withContext(Dispatchers.Default) {
        client.prepareGet {
            accept(ContentType.Application.Json)
            url {
                takeFrom(apiRoot)
                appendPathSegments("molecule", "$id.json", encodeSlash = true)
                parameters["only"] = DETAIL_FIELDS
            }
        }.execute { response ->
            if (response.status == HttpStatusCode.NotFound) return@execute null
            response.status.requireSuccess()
            json.decodeFromString<MoleculeDto>(prepareChemblJson(response.bodyAsText(), isPage = false)).toMolecule()
        }
    }

    override fun close() = client.close()

    private fun parseNextOffset(next: String): Int =
        URLBuilder().takeFrom(next).parameters["offset"]?.toIntOrNull()?.takeIf { it >= 0 }
            ?: throw SerializationException("ChEMBL page_meta.next has no valid offset")

    private fun HttpStatusCode.requireSuccess() {
        if (!isSuccess()) throw ChemblHttpException(value)
    }

    private companion object {
        const val CATALOG_FIELDS = "molecule_chembl_id,pref_name,molecule_properties"
        const val DETAIL_FIELDS = "$CATALOG_FIELDS,molecule_hierarchy"
    }
}
