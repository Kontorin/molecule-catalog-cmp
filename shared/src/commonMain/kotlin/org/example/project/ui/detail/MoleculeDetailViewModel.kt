package org.example.project.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.project.domain.MoleculeRepository
import org.example.project.domain.catalog.Molecule
import org.example.project.ui.loadResult

class MoleculeDetailViewModel(private val repository: MoleculeRepository, private val id: String) : ViewModel() {
    private val mutableState = MutableStateFlow<MoleculeDetailState>(MoleculeDetailState.Loading)
    val state = mutableState.asStateFlow()

    init {
        loadMolecule()
    }

    fun onRetry() {
        when (val current = state.value) {
            MoleculeDetailState.Failed -> loadMolecule()
            is MoleculeDetailState.Loaded -> {
                val failedParent = current.parent as? ParentState.Failed ?: return
                mutableState.value = current.copy(parent = ParentState.Loading)
                viewModelScope.launch { loadParent(current.molecule, failedParent.id) }
            }
            MoleculeDetailState.Loading, MoleculeDetailState.NotFound -> Unit
        }
    }

    private fun loadMolecule() {
        mutableState.value = MoleculeDetailState.Loading
        viewModelScope.launch {
            val result = loadResult { repository.getMolecule(id) }
            if (result.isFailure) {
                mutableState.value = MoleculeDetailState.Failed
                return@launch
            }
            val molecule = result.getOrNull()
            if (molecule == null) {
                mutableState.value = MoleculeDetailState.NotFound
                return@launch
            }
            val parentId = molecule.parentChemblId?.trim()?.takeIf { it.isNotEmpty() && it != molecule.chemblId }
            mutableState.value = MoleculeDetailState.Loaded(
                molecule,
                if (parentId == null) ParentState.None else ParentState.Loading,
            )
            if (parentId != null) loadParent(molecule, parentId)
        }
    }

    private suspend fun loadParent(molecule: Molecule, parentId: String) {
        val result = loadResult { repository.getMolecule(parentId) }
        val parent = result.fold(
            onSuccess = { if (it == null) ParentState.None else ParentState.Loaded(it) },
            onFailure = { ParentState.Failed(parentId) },
        )
        mutableState.value = MoleculeDetailState.Loaded(molecule, parent)
    }
}
