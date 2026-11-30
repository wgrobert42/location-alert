package com.miparada.app.data

import android.content.Context
import com.miparada.core.AppData
import com.miparada.core.StoreCodec
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import java.io.File
import java.util.concurrent.Executors

/** Favorites, history, settings and the active trip, in one JSON file. */
object Repository {
    private lateinit var file: File
    private val state = MutableStateFlow(AppData())
    private val writer = Executors.newSingleThreadExecutor()

    val data: StateFlow<AppData> = state

    fun init(context: Context) {
        file = File(context.filesDir, "data.json")
        state.value = StoreCodec.decode(runCatching { file.readText() }.getOrNull())
    }

    fun update(transform: (AppData) -> AppData) {
        val next = synchronized(this) { transform(state.value).also { state.value = it } }
        val text = StoreCodec.encode(next)
        writer.execute {
            runCatching {
                val tmp = File(file.parentFile, "data.json.tmp")
                tmp.writeText(text)
                if (!tmp.renameTo(file)) file.writeText(text)
            }
        }
    }
}
