package org.example.project.ui

import androidx.lifecycle.ViewModel
import org.example.project.config.BuildKonfig
import org.example.project.data.chembl.ChemblMoleculeSource
import org.example.project.domain.MoleculeRepository

internal class ChemblConnectionViewModel(baseUrl: String = BuildKonfig.BASE_URL) : ViewModel() {
    val repository: MoleculeRepository? = try {
        baseUrl.takeIf(String::isNotBlank)?.let { url ->
            ChemblMoleculeSource(url).also { addCloseable(it) }
        }
    } catch (_: IllegalArgumentException) {
        null
    }
}
