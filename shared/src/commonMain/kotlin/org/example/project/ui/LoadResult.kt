package org.example.project.ui

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive

internal suspend inline fun <T> loadResult(load: () -> T): Result<T> = try {
    val value = load()
    currentCoroutineContext().ensureActive()
    Result.success(value)
} catch (error: CancellationException) {
    throw error
} catch (error: Exception) {
    currentCoroutineContext().ensureActive()
    Result.failure(error)
}
