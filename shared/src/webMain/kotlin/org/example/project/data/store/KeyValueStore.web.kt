package org.example.project.data.store

import kotlinx.browser.window

actual fun createKeyValueStore(): KeyValueStore = BrowserKeyValueStore

private object BrowserKeyValueStore : KeyValueStore {
    private const val KEY_PREFIX = "molecule-catalog."

    override fun get(key: String): String? = runCatching {
        window.localStorage.getItem(KEY_PREFIX + key)
    }.getOrNull()

    override fun put(key: String, value: String) {
        runCatching { window.localStorage.setItem(KEY_PREFIX + key, value) }
    }
}
