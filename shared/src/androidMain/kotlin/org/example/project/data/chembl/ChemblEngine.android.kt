package org.example.project.data.chembl

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.android.Android

internal actual fun chemblEngine(): HttpClientEngineFactory<*> = Android

internal actual suspend fun prepareChemblJson(body: String, isPage: Boolean): String = body
