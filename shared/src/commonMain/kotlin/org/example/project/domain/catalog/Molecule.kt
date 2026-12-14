package org.example.project.domain.catalog

import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Molecule(
    val chemblId: String,
    val preferredName: String?,
    val formula: String?,
    val molecularWeight: String?,
    val parentChemblId: String?,
)

@Serializable
data class MoleculePage(
    val items: List<Molecule>,
    val totalCount: Int,
    val nextOffset: Int?,
    @Transient val fromCache: Boolean = false,
)
