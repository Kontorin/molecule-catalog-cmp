package org.example.project.data.store

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.update

interface KeyValueStore {
    fun get(key: String): String?
    fun put(key: String, value: String)
}

expect fun createKeyValueStore(): KeyValueStore

internal class InMemoryKeyValueStore : KeyValueStore {
    private val values = MutableStateFlow<Map<String, String>>(emptyMap())

    override fun get(key: String): String? = values.value[key]

    override fun put(key: String, value: String) {
        values.update { it + (key to value) }
    }
}
