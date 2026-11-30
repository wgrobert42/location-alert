package com.miparada.core

import kotlinx.serialization.json.Json

/** Reads and writes the app's single data file. A damaged file never crashes the app. */
object StoreCodec {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        coerceInputValues = true
    }

    fun encode(data: AppData): String = json.encodeToString(AppData.serializer(), data)

    fun decode(text: String?): AppData {
        if (text.isNullOrBlank()) return AppData()
        return runCatching { json.decodeFromString(AppData.serializer(), text) }.getOrElse { AppData() }
    }
}
