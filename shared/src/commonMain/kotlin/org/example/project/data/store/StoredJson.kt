package org.example.project.data.store

import kotlinx.serialization.json.Json

internal inline fun <reified T> KeyValueStore.getJson(key: String): T? {
    val raw = get(key) ?: return null
    return try {
        Json.decodeFromString<T>(raw)
    } catch (_: IllegalArgumentException) {
        null
    }
}
