package org.example.project.data.chembl

import io.ktor.client.engine.HttpClientEngineFactory
import io.ktor.client.engine.js.Js

internal actual fun chemblEngine(): HttpClientEngineFactory<*> = Js
