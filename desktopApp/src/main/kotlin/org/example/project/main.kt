package org.example.project

import org.example.project.ui.App

import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import java.util.Locale
import kotlinx.coroutines.launch
import kotlinproject.shared.generated.resources.Res
import kotlinproject.shared.generated.resources.catalog_title
import org.example.project.data.store.AppPreferences
import org.example.project.data.store.createKeyValueStore
import org.example.project.data.store.flushDesktopKeyValueStore
import org.jetbrains.compose.resources.stringResource

fun main() {
    val store = createKeyValueStore()
    val preferences = AppPreferences(store)
    val locale = System.getProperty("moleculeCatalog.appLanguage")?.let(Locale::forLanguageTag)
        ?: preferences.language?.let(Locale::forLanguageTag)
        ?: Locale.getDefault()
    Locale.setDefault(locale)

    application {
        var language by remember { mutableStateOf(if (locale.language == "en") "en" else "ru") }
        val scope = rememberCoroutineScope()
        Window(
            onCloseRequest = {
                scope.launch {
                    flushDesktopKeyValueStore()
                    exitApplication()
                }
            },
            title = key(language) { stringResource(Res.string.catalog_title) },
        ) {
            App(
                language = language,
                onLanguageChange = { selectedLanguage ->
                    preferences.saveLanguage(selectedLanguage)
                    Locale.setDefault(Locale.forLanguageTag(selectedLanguage))
                    language = selectedLanguage
                },
                store = store,
            )
        }
    }
}
