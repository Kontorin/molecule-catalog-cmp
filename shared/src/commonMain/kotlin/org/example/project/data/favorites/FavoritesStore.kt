package org.example.project.data.favorites

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.serialization.json.Json
import org.example.project.data.store.KeyValueStore
import org.example.project.data.store.decodeStoredJson
import org.example.project.data.store.getJson
import org.example.project.domain.catalog.Molecule

internal class FavoritesStore(private val store: KeyValueStore, private val scope: CoroutineScope) {
    private val savedMolecules = MutableStateFlow(store.getJson<List<Molecule>>(KEY).orEmpty())
    val molecules = savedMolecules.asStateFlow()

    init {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            store.changes(KEY).collect { reload() }
        }
    }

    fun toggle(molecule: Molecule) {
        scope.launch(start = CoroutineStart.UNDISPATCHED) {
            store.update(KEY) { raw ->
                val current = raw.decodeStoredJson<List<Molecule>>().orEmpty()
                val remaining = current.filterNot { it.chemblId == molecule.chemblId }
                val next = if (remaining.size == current.size) listOf(molecule) + current else remaining
                Json.encodeToString(next)
            }
            reload()
        }
    }

    fun find(id: String): Molecule? = savedMolecules.value.firstOrNull { it.chemblId == id }

    private fun reload() {
        savedMolecules.value = store.getJson<List<Molecule>>(KEY).orEmpty()
    }

    private companion object {
        const val KEY = "favorites.molecules.v1"
    }
}
