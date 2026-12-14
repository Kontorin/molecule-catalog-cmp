package org.example.project.ui.detail

import org.example.project.domain.catalog.Molecule

sealed interface MoleculeDetailState {
    data object Loading : MoleculeDetailState
    data object Failed : MoleculeDetailState
    data object NotFound : MoleculeDetailState
    data class Loaded(
        val molecule: Molecule,
        val parent: ParentState,
        val fromCache: Boolean = false,
    ) : MoleculeDetailState
}

sealed interface ParentState {
    data object None : ParentState
    data object Unavailable : ParentState
    data object Loading : ParentState
    data class Failed(val id: String) : ParentState
    data class Loaded(val molecule: Molecule) : ParentState
}
