package org.example.project.data.store

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties
import java.util.concurrent.Executors
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

private val desktopStore: KeyValueStore by lazy {
    runCatching {
        FileKeyValueStore(Paths.get(System.getProperty("user.home"), ".molecule-catalog"))
    }.getOrElse { InMemoryKeyValueStore() }
}

actual fun createKeyValueStore(): KeyValueStore = desktopStore

public suspend fun flushDesktopKeyValueStore() {
    (desktopStore as? FileKeyValueStore)?.flush()
}

private class FileKeyValueStore(directory: Path) : KeyValueStore {
    private val preferences = PropertiesFile(directory.resolve("preferences.properties"))
    private val cache = PropertiesFile(directory.resolve("cache.properties"))
    private val legacy = PropertiesFile(directory.resolve("catalog.properties"))
    private val lock = Any()
    private val writer = Executors.newSingleThreadExecutor { task ->
        Thread(task, "molecule-catalog-storage").apply { isDaemon = true }
    }

    override fun get(key: String): String? = synchronized(lock) {
        fileFor(key).values.getProperty(key) ?: legacy.values.getProperty(key)
    }

    override fun put(key: String, value: String) {
        synchronized(lock) {
            val file = fileFor(key)
            file.values.setProperty(key, value)
            val snapshot = Properties().apply { putAll(file.values) }
            writer.execute {
                try {
                    save(file.path, snapshot)
                } catch (_: IOException) {
                    // Keep the new value available for this session.
                } catch (_: SecurityException) {
                    // The runtime may restrict access to the application directory.
                }
            }
        }
    }

    override suspend fun update(key: String, transform: (String?) -> String) {
        synchronized(lock) { put(key, transform(get(key))) }
    }

    suspend fun flush() {
        suspendCancellableCoroutine<Unit> { continuation ->
            writer.execute { continuation.resume(Unit) }
        }
    }

    private fun fileFor(key: String): PropertiesFile =
        if (key.startsWith("chembl.")) cache else preferences

    private fun save(file: Path, values: Properties) {
        val directory = Files.createDirectories(file.parent)
        val temporaryFile = Files.createTempFile(directory, "catalog-", ".tmp")
        try {
            Files.newOutputStream(temporaryFile).use { values.store(it, null) }
            try {
                Files.move(temporaryFile, file, ATOMIC_MOVE, REPLACE_EXISTING)
            } catch (_: AtomicMoveNotSupportedException) {
                Files.move(temporaryFile, file, REPLACE_EXISTING)
            }
        } finally {
            Files.deleteIfExists(temporaryFile)
        }
    }
}

private class PropertiesFile(val path: Path) {
    val values by lazy {
        runCatching {
            Files.newInputStream(path).use { input -> Properties().apply { load(input) } }
        }.getOrElse { Properties() }
    }
}
