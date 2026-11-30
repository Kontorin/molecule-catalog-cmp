package org.example.project.data.chembl

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.cio.CIO

internal actual fun chemblEngine(): HttpClientEngineFactory<*> = CIO
