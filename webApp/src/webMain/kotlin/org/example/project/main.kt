package org.example.project

import org.example.project.data.store.AppPreferences
import org.example.project.data.store.createKeyValueStore
import org.example.project.ui.App

import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.window.ComposeViewport
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.intl.Locale

@OptIn(ExperimentalComposeUiApi::class)
fun main() {
    val store = createKeyValueStore()
    val preferences = AppPreferences(store)
    val savedLanguage = preferences.language
    val initialLanguage = savedLanguage ?: if (Locale.current.language == "en") "en" else "ru"
    savedLanguage?.let(::updateBrowserLanguage)
    val navigation = BrowserNavigation()

    ComposeViewport {
        var language by remember { mutableStateOf(initialLanguage) }
        App(
            language = language,
            onLanguageChange = { selectedLanguage ->
                preferences.saveLanguage(selectedLanguage)
                updateBrowserLanguage(selectedLanguage)
                language = selectedLanguage
            },
            store = store,
            navigation = navigation,
        )
    }
}

internal expect fun updateBrowserLanguage(language: String)
