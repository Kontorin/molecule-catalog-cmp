package org.example.project.ui.navigation

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.scene.Scene
import androidx.navigation3.scene.SceneStrategy
import androidx.navigation3.scene.SceneStrategyScope
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.select_molecule
import org.example.project.ui.appStringResource

private const val MOLECULE_LIST_PANE = "moleculeListPane"
internal val moleculeListPaneMetadata = mapOf(MOLECULE_LIST_PANE to true)

internal object CatalogSceneStrategy : SceneStrategy<NavKey> {
    override fun SceneStrategyScope<NavKey>.calculateScene(entries: List<NavEntry<NavKey>>): Scene<NavKey>? {
        val list = entries.lastOrNull { MOLECULE_LIST_PANE in it.metadata } ?: return null
        val detail = entries.last().takeUnless { it == list }
        return CatalogScene(list, detail, entries.dropLast(1))
    }
}

private data class CatalogScene(
    val list: NavEntry<NavKey>,
    val detail: NavEntry<NavKey>?,
    override val previousEntries: List<NavEntry<NavKey>>,
) : Scene<NavKey> {
    override val key: Any = detail?.contentKey ?: list.contentKey
    override val entries: List<NavEntry<NavKey>> = listOfNotNull(list, detail)

    override val content: @Composable () -> Unit = {
        Row(Modifier.fillMaxSize()) {
            Box(Modifier.width(360.dp).fillMaxHeight()) { list.Content() }
            VerticalDivider(Modifier.fillMaxHeight())
            Box(Modifier.weight(1f).fillMaxHeight(), contentAlignment = Alignment.Center) {
                if (detail != null) {
                    detail.Content()
                } else {
                    Text(
                        text = appStringResource(Res.string.select_molecule),
                        modifier = Modifier.padding(24.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyLarge,
                    )
                }
            }
        }
    }
}
