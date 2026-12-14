package org.example.project.ui.detail

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.dp
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.back
import kotlinproject.shared.generated.resources.formula
import kotlinproject.shared.generated.resources.molecular_properties
import kotlinproject.shared.generated.resources.molecular_weight
import kotlinproject.shared.generated.resources.molecule_load_failed
import kotlinproject.shared.generated.resources.molecule_not_found
import kotlinproject.shared.generated.resources.no_parent_molecule
import kotlinproject.shared.generated.resources.parent_load_failed
import kotlinproject.shared.generated.resources.parent_molecule
import kotlinproject.shared.generated.resources.parent_unavailable_offline
import org.example.project.domain.catalog.Molecule
import org.example.project.ui.CachedDataLabel
import org.example.project.ui.LoadError
import org.example.project.ui.LoadingStatus
import org.example.project.ui.displayFormula
import org.example.project.ui.displayName
import org.example.project.ui.favorites.FavoriteToggle
import org.example.project.ui.appStringResource as stringResource

@Composable
fun MoleculeDetailScreen(
    state: MoleculeDetailState,
    onRetry: () -> Unit,
    onMoleculeClick: (String) -> Unit,
    onBack: () -> Unit,
    favorite: Boolean,
    onToggleFavorite: (Molecule) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        TextButton(onClick = onBack) {
            Icon(
                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                contentDescription = null,
                modifier = Modifier.padding(end = 8.dp),
            )
            Text(stringResource(Res.string.back))
        }

        when (state) {
            MoleculeDetailState.Loading -> LoadingStatus()
            MoleculeDetailState.Failed -> LoadError(Res.string.molecule_load_failed, onRetry)
            MoleculeDetailState.NotFound -> Text(
                text = stringResource(Res.string.molecule_not_found),
                style = MaterialTheme.typography.titleLarge,
            )
            is MoleculeDetailState.Loaded -> {
                if (state.fromCache) CachedDataLabel()
                MoleculeProperties(state.molecule, favorite) { onToggleFavorite(state.molecule) }
                Text(
                    text = stringResource(Res.string.parent_molecule),
                    style = MaterialTheme.typography.titleMedium,
                )
                when (val parent = state.parent) {
                    ParentState.None -> Text(stringResource(Res.string.no_parent_molecule))
                    ParentState.Unavailable -> LoadError(Res.string.parent_unavailable_offline, onRetry)
                    ParentState.Loading -> LoadingStatus()
                    is ParentState.Failed -> LoadError(Res.string.parent_load_failed, onRetry)
                    is ParentState.Loaded -> Card(
                        onClick = { onMoleculeClick(parent.molecule.chemblId) },
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(parent.molecule.displayName, style = MaterialTheme.typography.titleMedium)
                            Text(parent.molecule.chemblId, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MoleculeProperties(molecule: Molecule, favorite: Boolean, onToggleFavorite: () -> Unit) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row {
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(molecule.displayName, style = MaterialTheme.typography.titleLarge)
                    Text(
                        text = molecule.chemblId,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontFamily = FontFamily.Monospace,
                    )
                }
                FavoriteToggle(favorite, onToggleFavorite)
            }

            HorizontalDivider()

            Text(
                text = stringResource(Res.string.molecular_properties),
                style = MaterialTheme.typography.titleSmall,
            )
            Text("${stringResource(Res.string.formula)}: ${molecule.displayFormula}")
            val weight = molecule.molecularWeight?.takeIf(String::isNotBlank)?.let { "$it Da" } ?: "—"
            Text("${stringResource(Res.string.molecular_weight)}: $weight")
        }
    }
}
