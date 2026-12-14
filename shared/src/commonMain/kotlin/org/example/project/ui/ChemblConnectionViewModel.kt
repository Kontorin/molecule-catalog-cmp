package org.example.project.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import org.example.project.config.BuildKonfig
import org.example.project.data.chembl.CachedMoleculeRepository
import org.example.project.data.chembl.ChemblMoleculeSource
import org.example.project.data.favorites.FavoritesStore
import org.example.project.data.store.KeyValueStore
import org.example.project.domain.MoleculeRepository

internal class ChemblConnectionViewModel(
    baseUrl: String = BuildKonfig.BASE_URL,
    store: KeyValueStore? = null,
) : ViewModel() {
    val favorites = store?.let { FavoritesStore(it, viewModelScope) }

    private val source = try {
        baseUrl.takeIf(String::isNotBlank)?.let { url ->
            ChemblMoleculeSource(url).also { addCloseable(it) }
        }
    } catch (_: IllegalArgumentException) {
        null
    }

    val isConfigured: Boolean get() = source != null
    val repository: MoleculeRepository? = if (store != null && favorites != null) {
        CachedMoleculeRepository(source, store, favorites)
    } else {
        source
    }
}
