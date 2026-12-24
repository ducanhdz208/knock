package io.github.ducanhdz208.knock.data

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.KSerializer
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.IOException

private val json = Json {
    ignoreUnknownKeys = true // a file from a newer version still opens
    encodeDefaults = true
}

/**
 * One value, kept in memory and mirrored to one JSON file.
 * Reading is instant, and everyone who watches [state] sees each change.
 */
class JsonStore<T>(
    file: File,
    private val serializer: KSerializer<T>,
    default: T,
    private val scope: CoroutineScope,
) {
    private val file = AtomicFile(file)
    private val oneAtATime = Mutex()
    private val current = MutableStateFlow(read() ?: default)

    val state: StateFlow<T> = current.asStateFlow()
    val value: T get() = current.value

    fun update(change: (T) -> T) {
        current.update(change)
        scope.launch(Dispatchers.IO) { oneAtATime.withLock { write(current.value) } }
    }

    private fun read(): T? = try {
        json.decodeFromString(serializer, file.readFully().decodeToString())
    } catch (_: IOException) {
        null // the first start: there is no file yet
    } catch (e: SerializationException) {
        Log.w("Knock", "Unreadable ${file.baseFile.name}, starting over", e)
        null
    }

    private fun write(value: T) {
        val out = file.startWrite()
        try {
            out.write(json.encodeToString(serializer, value).encodeToByteArray())
            file.finishWrite(out)
        } catch (e: IOException) {
            file.failWrite(out)
            Log.w("Knock", "Could not save ${file.baseFile.name}", e)
        }
    }
}
