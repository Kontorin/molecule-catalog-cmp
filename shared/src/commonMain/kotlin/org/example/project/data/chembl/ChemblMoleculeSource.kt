package org.example.project.data.chembl

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngineFactory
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
import org.example.project.domain.catalog.Molecule
import org.example.project.domain.catalog.MoleculePage

internal expect fun chemblEngine(): HttpClientEngineFactory<*>

class ChemblHttpException(val statusCode: Int) : Exception("ChEMBL returned HTTP $statusCode")

/** [baseUrl] is the absolute ChEMBL data API root, supplied by the application. */
class ChemblMoleculeSource(baseUrl: String) : AutoCloseable {
    private val apiRoot = URLBuilder().takeFrom(baseUrl.trim()).apply {
        require(host.isNotEmpty() && (protocol == URLProtocol.HTTP || protocol == URLProtocol.HTTPS)) {
            "ChEMBL base URL must be an absolute HTTP or HTTPS URL"
        }
    }.build()

    private val client = HttpClient(chemblEngine()) {
        expectSuccess = false
    }
    private val json = Json { ignoreUnknownKeys = true }

    suspend fun getMolecules(query: String = "", offset: Int = 0, limit: Int = 20): MoleculePage =
        withContext(Dispatchers.Default) {
            require(offset >= 0) { "offset must be non-negative" }
            require(limit > 0) { "limit must be positive" }
            val filter = query.trim()
            client.prepareGet {
                accept(ContentType.Application.Json)
                url {
                    takeFrom(apiRoot)
                    appendPathSegments("molecule.json")
                    parameters["limit"] = limit.toString()
                    parameters["offset"] = offset.toString()
                    parameters["order_by"] = "molecule_chembl_id"
                    parameters["only"] = CATALOG_FIELDS
                    if (filter.isNotEmpty()) parameters["pref_name__icontains"] = filter
                }
            }.execute { response ->
                response.status.requireSuccess()
                val page = json.decodeFromString<MoleculePageDto>(response.bodyAsText())
                MoleculePage(
                    items = page.molecules.map(MoleculeDto::toMolecule),
                    totalCount = page.pageMeta.totalCount,
                    nextOffset = page.pageMeta.next?.let(::parseNextOffset),
                )
            }
        }

    suspend fun getMolecule(id: String): Molecule? = withContext(Dispatchers.Default) {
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
            json.decodeFromString<MoleculeDto>(response.bodyAsText()).toMolecule()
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
