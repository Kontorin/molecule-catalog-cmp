package org.example.project.data.chembl

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import org.example.project.domain.catalog.Molecule

@Serializable
internal data class MoleculePageDto(
    val molecules: List<MoleculeDto>,
    @SerialName("page_meta") val pageMeta: PageMetaDto,
)

@Serializable
internal data class PageMetaDto(
    @SerialName("total_count") val totalCount: Int,
    val next: String?,
)

@Serializable
internal data class MoleculeDto(
    @SerialName("molecule_chembl_id") val chemblId: String,
    @SerialName("pref_name") val preferredName: String? = null,
    @SerialName("molecule_properties") val properties: MoleculePropertiesDto? = null,
    @SerialName("molecule_hierarchy") val hierarchy: MoleculeHierarchyDto? = null,
)

@Serializable
internal data class MoleculePropertiesDto(
    @SerialName("full_molformula") val formula: String? = null,
    @SerialName("full_mwt") val molecularWeight: String? = null,
)

@Serializable
internal data class MoleculeHierarchyDto(
    @SerialName("parent_chembl_id") val parentChemblId: String? = null,
)

internal fun MoleculeDto.toMolecule() = Molecule(
    chemblId = chemblId,
    preferredName = preferredName,
    formula = properties?.formula,
    molecularWeight = properties?.molecularWeight,
    parentChemblId = hierarchy?.parentChemblId,
)
