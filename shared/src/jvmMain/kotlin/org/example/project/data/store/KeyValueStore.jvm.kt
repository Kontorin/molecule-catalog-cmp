package org.example.project.data.store

import java.io.IOException
import java.nio.file.AtomicMoveNotSupportedException
import java.nio.file.Files
import java.nio.file.Path
import java.nio.file.Paths
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.util.Properties

private val desktopStore: KeyValueStore by lazy {
    runCatching {
        FileKeyValueStore(Paths.get(System.getProperty("user.home"), ".molecule-catalog", "catalog.properties"))
    }.getOrElse { InMemoryKeyValueStore() }
}

actual fun createKeyValueStore(): KeyValueStore = desktopStore

private class FileKeyValueStore(private val file: Path) : KeyValueStore {
    private val values = runCatching {
        Files.newInputStream(file).use { input -> Properties().apply { load(input) } }
    }.getOrElse { Properties() }

    override fun get(key: String): String? = values.getProperty(key)

    override fun put(key: String, value: String) {
        synchronized(values) {
            values.setProperty(key, value)
            try {
                save()
            } catch (_: IOException) {
                // Keep the new value available for this session if disk storage is unavailable.
            } catch (_: SecurityException) {
                // The runtime may restrict access to the application directory.
            }
        }
    }

    private fun save() {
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
