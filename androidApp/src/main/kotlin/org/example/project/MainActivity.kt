package org.example.project

import org.example.project.ui.App

import android.os.Bundle
import android.content.res.Configuration
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalConfiguration
import java.util.Locale
import androidx.compose.ui.tooling.preview.Preview
import org.example.project.data.store.AppPreferences
import org.example.project.data.store.createKeyValueStore
import org.example.project.data.store.initializeKeyValueStore

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge()
        super.onCreate(savedInstanceState)

        initializeKeyValueStore(applicationContext)
        val store = createKeyValueStore()
        val preferences = AppPreferences(store)
        val savedLanguage = preferences.language
        val initialLanguage = savedLanguage ?: if (Locale.getDefault().language == "en") "en" else "ru"
        savedLanguage?.let { Locale.setDefault(Locale.forLanguageTag(it)) }

        setContent {
            var language by remember { mutableStateOf(initialLanguage) }
            val configuration = Configuration(LocalConfiguration.current).apply {
                setLocale(Locale.forLanguageTag(language))
            }
            CompositionLocalProvider(LocalConfiguration provides configuration) {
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
}

@Preview
@Composable
fun AppAndroidPreview() {
    App()
}
