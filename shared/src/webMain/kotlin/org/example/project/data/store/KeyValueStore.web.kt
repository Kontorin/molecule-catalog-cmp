package org.example.project.data.store

import kotlinx.browser.window
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.suspendCancellableCoroutine
import org.w3c.dom.StorageEvent
import org.w3c.dom.events.Event

actual fun createKeyValueStore(): KeyValueStore = BrowserKeyValueStore

private object BrowserKeyValueStore : KeyValueStore {
    private const val KEY_PREFIX = "molecule-catalog."
    private val sessionValues = mutableMapOf<String, String>()

    override fun get(key: String): String? = sessionValues[key] ?: runCatching {
        window.localStorage.getItem(KEY_PREFIX + key)
    }.getOrNull()

    override fun put(key: String, value: String) {
        runCatching { window.localStorage.setItem(KEY_PREFIX + key, value) }
            .onSuccess { sessionValues.remove(key) }
            .onFailure { sessionValues[key] = value }
    }

    override suspend fun update(key: String, transform: (String?) -> String) {
        suspendCancellableCoroutine<Unit> { continuation ->
            requestStorageLock(KEY_PREFIX + key) {
                if (continuation.isActive) {
                    continuation.resumeWith(runCatching { put(key, transform(get(key))) })
                }
            }
        }
    }

    override fun changes(key: String): Flow<Unit> = callbackFlow {
        val listener: (Event) -> Unit = { event ->
            val storedKey = (event as StorageEvent).key
            if (storedKey == null || storedKey == KEY_PREFIX + key) trySend(Unit)
        }
        window.addEventListener("storage", listener)
        trySend(Unit)
        awaitClose { window.removeEventListener("storage", listener) }
    }
}

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
private fun requestStorageLock(name: String, action: () -> Unit): Unit = js("""
    {
        const locks = navigator.locks;
        if (!locks) {
            action();
        } else {
            let started = false;
            locks.request(name, () => {
                started = true;
                action();
            }).catch(() => {
                if (!started) action();
            });
        }
    }
""")
