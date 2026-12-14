package org.example.project.data.store

import android.content.Context
import android.content.SharedPreferences

@Volatile
private var appStore: KeyValueStore = InMemoryKeyValueStore()

fun initializeKeyValueStore(context: Context) {
    appStore = try {
        val preferences = context.applicationContext.getSharedPreferences("molecule-catalog", Context.MODE_PRIVATE)
        SharedPreferencesStore(preferences)
    } catch (_: RuntimeException) {
        InMemoryKeyValueStore()
    }
}

actual fun createKeyValueStore(): KeyValueStore = appStore

private class SharedPreferencesStore(private val preferences: SharedPreferences) : KeyValueStore {
    override fun get(key: String): String? = try {
        preferences.getString(key, null)
    } catch (_: RuntimeException) {
        null
    }

    override fun put(key: String, value: String) {
        synchronized(preferences) {
            try {
                preferences.edit().putString(key, value).apply()
            } catch (_: RuntimeException) {
                // The application can continue if the preferences are unavailable.
            }
        }
    }

    override suspend fun update(key: String, transform: (String?) -> String) {
        synchronized(preferences) { put(key, transform(get(key))) }
    }
}
