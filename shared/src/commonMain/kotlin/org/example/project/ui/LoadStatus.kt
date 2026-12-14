package org.example.project.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.cached_data
import kotlinproject.shared.generated.resources.loading
import kotlinproject.shared.generated.resources.retry
import org.example.project.domain.catalog.Molecule
import org.jetbrains.compose.resources.StringResource

@Composable
internal fun LoadingStatus() {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
        Text(appStringResource(Res.string.loading))
    }
}

@Composable
internal fun LoadError(message: StringResource, onRetry: () -> Unit) {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(appStringResource(message), modifier = Modifier.weight(1f))
        TextButton(onClick = onRetry) { Text(appStringResource(Res.string.retry)) }
    }
}

@Composable
internal fun CachedDataLabel() {
    Text(
        text = appStringResource(Res.string.cached_data),
        color = MaterialTheme.colorScheme.primary,
        style = MaterialTheme.typography.labelLarge,
    )
}

internal val Molecule.displayName: String
    get() = preferredName?.takeIf(String::isNotBlank) ?: chemblId

internal val Molecule.displayFormula: String
    get() = formula?.takeIf(String::isNotBlank) ?: "—"
