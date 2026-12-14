package org.example.project.ui.favorites

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.add_favorite
import kotlinproject.shared.generated.resources.empty_favorites
import kotlinproject.shared.generated.resources.favorite_star
import kotlinproject.shared.generated.resources.favorite_star_outline
import kotlinproject.shared.generated.resources.remove_favorite
import org.example.project.domain.catalog.Molecule
import org.example.project.ui.appStringResource
import org.example.project.ui.catalog.MoleculeListCard
import org.jetbrains.compose.resources.painterResource

@Composable
internal fun FavoritesScreen(
    molecules: List<Molecule>,
    selectedId: String?,
    onMoleculeClick: (String) -> Unit,
    onToggleFavorite: (Molecule) -> Unit,
) {
    if (molecules.isEmpty()) {
        Text(
            text = appStringResource(Res.string.empty_favorites),
            modifier = Modifier.padding(16.dp),
            style = MaterialTheme.typography.bodyLarge,
        )
        return
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items(molecules, key = { it.chemblId }) { molecule ->
            MoleculeListCard(
                molecule = molecule,
                selected = molecule.chemblId == selectedId,
                favorite = true,
                onClick = { onMoleculeClick(molecule.chemblId) },
                onToggleFavorite = { onToggleFavorite(molecule) },
            )
        }
    }
}

@Composable
internal fun FavoriteToggle(favorite: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    IconToggleButton(checked = favorite, onCheckedChange = { onToggle() }, modifier = modifier) {
        Icon(
            painter = painterResource(if (favorite) Res.drawable.favorite_star else Res.drawable.favorite_star_outline),
            contentDescription = appStringResource(if (favorite) Res.string.remove_favorite else Res.string.add_favorite),
            tint = if (favorite) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
