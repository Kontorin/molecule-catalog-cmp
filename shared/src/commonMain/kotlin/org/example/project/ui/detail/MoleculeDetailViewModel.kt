package org.example.project.ui.detail

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import org.example.project.domain.MoleculeRepository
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
            is MoleculeDetailState.Loaded -> when (val parent = current.parent) {
                ParentState.Unavailable -> loadMolecule()
                is ParentState.Failed -> {
                    val loadingParent = current.copy(parent = ParentState.Loading)
                    mutableState.value = loadingParent
                    viewModelScope.launch { loadParent(loadingParent, parent.id) }
                }
                else -> Unit
            }
            MoleculeDetailState.Loading, MoleculeDetailState.NotFound -> Unit
        }
    }

    private fun loadMolecule() {
        mutableState.value = MoleculeDetailState.Loading
        viewModelScope.launch {
            val lookup = loadResult { repository.getMoleculeWithSource(id) }.getOrNull()
            if (lookup == null) {
                mutableState.value = MoleculeDetailState.Failed
                return@launch
            }
            val molecule = lookup.molecule
            if (molecule == null) {
                mutableState.value = MoleculeDetailState.NotFound
                return@launch
            }
            val parentId = molecule.parentChemblId?.trim()?.takeIf { it.isNotEmpty() && it != molecule.chemblId }
            val detail = MoleculeDetailState.Loaded(
                molecule,
                when {
                    parentId != null -> ParentState.Loading
                    lookup.isSummary -> ParentState.Unavailable
                    else -> ParentState.None
                },
                fromCache = lookup.fromCache,
            )
            mutableState.value = detail
            if (parentId != null) loadParent(detail, parentId)
        }
    }

    private suspend fun loadParent(detail: MoleculeDetailState.Loaded, parentId: String) {
        val lookup = loadResult { repository.getMoleculeWithSource(parentId) }.getOrNull()
        val parent = when {
            lookup == null -> ParentState.Failed(parentId)
            lookup.molecule == null -> ParentState.None
            else -> ParentState.Loaded(lookup.molecule)
        }
        mutableState.value = detail.copy(
            parent = parent,
            fromCache = detail.fromCache || lookup?.fromCache == true,
        )
    }
}
