package org.example.project.data.chembl

import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.js.toJsString
import kotlinproject.shared.generated.resources.Res
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.serialization.SerializationException
import org.w3c.dom.Worker

internal actual suspend fun prepareChemblJson(body: String, isPage: Boolean): String {
    val worker = createChemblWorker()
    try {
        return worker.request(if (isPage) 'p' else 'm', body)
    } finally {
        worker.terminate()
    }
}

internal fun createChemblWorker(): Worker = Worker(Res.getUri("files/chembl-response-worker.js"))

@OptIn(kotlin.js.ExperimentalWasmJsInterop::class)
internal suspend fun Worker.request(kind: Char, body: String): String = try {
    suspendCancellableCoroutine { continuation ->
        onmessage = { event ->
            if (continuation.isActive) {
                val reply = event.data.toString()
                if (reply.startsWith("+")) continuation.resume(reply.substring(1))
                else continuation.resumeWithException(SerializationException(reply.removePrefix("-")))
            }
        }
        onerror = {
            if (continuation.isActive) {
                continuation.resumeWithException(IllegalStateException("ChEMBL worker could not run"))
            }
        }
        postMessage("$kind$body".toJsString())
    }
} finally {
    onmessage = null
    onerror = null
}
