package org.example.project.data.store

import kotlinx.serialization.json.Json

internal inline fun <reified T> KeyValueStore.getJson(key: String): T? = get(key).decodeStoredJson()

internal inline fun <reified T> String?.decodeStoredJson(): T? {
    val raw = this ?: return null
    return try {
        Json.decodeFromString<T>(raw)
    } catch (_: IllegalArgumentException) {
        null
    }
}
