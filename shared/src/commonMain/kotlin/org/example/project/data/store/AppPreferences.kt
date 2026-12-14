package org.example.project.data.store

class AppPreferences(private val store: KeyValueStore) {
    val language: String?
        get() = store.get(LANGUAGE_KEY)?.takeIf { it == "en" || it == "ru" }

    val darkTheme: Boolean
        get() = store.get(DARK_THEME_KEY).toBoolean()

    fun saveLanguage(language: String) = store.put(LANGUAGE_KEY, language)

    fun saveDarkTheme(darkTheme: Boolean) = store.put(DARK_THEME_KEY, darkTheme.toString())

    private companion object {
        const val LANGUAGE_KEY = "settings.language"
        const val DARK_THEME_KEY = "settings.darkTheme"
    }
}
