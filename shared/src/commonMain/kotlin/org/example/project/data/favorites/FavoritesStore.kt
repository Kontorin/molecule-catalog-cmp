package org.example.project.data.favorites

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.json.Json
import org.example.project.data.store.KeyValueStore
import org.example.project.data.store.getJson
import org.example.project.domain.catalog.Molecule

internal class FavoritesStore(private val store: KeyValueStore) {
    private val savedMolecules = MutableStateFlow(store.getJson<List<Molecule>>(KEY).orEmpty())
    val molecules = savedMolecules.asStateFlow()

    fun toggle(molecule: Molecule) {
        val current = savedMolecules.value
        val remaining = current.filterNot { it.chemblId == molecule.chemblId }
        val next = if (remaining.size == current.size) listOf(molecule) + current else remaining
        store.put(KEY, Json.encodeToString(next))
        savedMolecules.value = next
    }

    fun find(id: String): Molecule? = savedMolecules.value.firstOrNull { it.chemblId == id }

    private companion object {
        const val KEY = "favorites.molecules.v1"
    }
}
