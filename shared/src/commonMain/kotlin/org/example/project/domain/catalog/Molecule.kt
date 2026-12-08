package org.example.project.domain.catalog

data class Molecule(
    val chemblId: String,
    val preferredName: String?,
    val formula: String?,
    val molecularWeight: String?,
    val parentChemblId: String?,
)

data class MoleculePage(
    val items: List<Molecule>,
    val totalCount: Int,
    val nextOffset: Int?,
)
