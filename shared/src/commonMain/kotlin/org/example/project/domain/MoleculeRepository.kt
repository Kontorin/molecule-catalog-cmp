package org.example.project.domain

import org.example.project.domain.catalog.Molecule
import org.example.project.domain.catalog.MoleculePage

interface MoleculeRepository {
    suspend fun getMolecules(query: String = "", offset: Int = 0, limit: Int = 20): MoleculePage
    suspend fun getMolecule(id: String): Molecule?
}

