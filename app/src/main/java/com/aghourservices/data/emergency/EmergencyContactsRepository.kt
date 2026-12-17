package com.aghourservices.data.emergency

import com.aghourservices.data.remote.ApiResult
import com.aghourservices.data.remote.EmergencyDirectoryDto
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * The emergency directory, offline first: emergency numbers have to show without internet.
 *
 * [directory] starts as [BundledEmergencyDirectory], is replaced by the last answer saved in
 * [cacheFile] as soon as that is read, and by the server's answer after each [refresh] that works.
 * A failed or empty answer keeps what is shown. Device-level: the directory is the same for everyone.
 */
class EmergencyContactsRepository(
    private val fetch: suspend () -> ApiResult<EmergencyDirectoryDto>,
    private val json: Json,
    private val cacheFile: File,
    scope: CoroutineScope,
    private val now: () -> Long = System::currentTimeMillis,
) {
    private val _directory = MutableStateFlow(BundledEmergencyDirectory.directory)
    val directory: StateFlow<EmergencyDirectory> = _directory.asStateFlow()

    private val mutex = Mutex()
    private var lastFetchMs: Long? = null

    init {
        scope.launch {
            val cached = withContext(Dispatchers.IO) { readCache() } ?: return@launch
            // Only over the bundled list: a server answer that came first is newer.
            _directory.compareAndSet(BundledEmergencyDirectory.directory, cached)
        }
    }

    /**
     * Asks the server, at most every [MIN_INTERVAL_MS] unless [force]; the server's ETag makes a
     * repeat cheap anyway. Returns false when the request failed (the shown directory is kept).
     */
    suspend fun refresh(force: Boolean = false): Boolean = mutex.withLock {
        val last = lastFetchMs
        if (!force && last != null && now() - last < MIN_INTERVAL_MS) return true
        when (val result = fetch()) {
            is ApiResult.Success -> {
                lastFetchMs = now()
                val fresh = result.data.toDirectory()
                // An empty directory is a dashboard mistake, not a reason to hide every number.
                if (!fresh.isEmpty) {
                    _directory.value = fresh
                    withContext(Dispatchers.IO) { writeCache(result.data) }
                }
                true
            }
            is ApiResult.Failure -> false
        }
    }

    private fun readCache(): EmergencyDirectory? =
        parseCachedDirectory(json, runCatching { cacheFile.takeIf { it.exists() }?.readText() }.getOrNull())

    private fun writeCache(dto: EmergencyDirectoryDto) {
        runCatching {
            val tmp = File(cacheFile.parentFile, cacheFile.name + ".tmp")
            tmp.writeText(json.encodeToString(EmergencyDirectoryDto.serializer(), dto))
            tmp.renameTo(cacheFile) // whole file or none: a crash mid-write never leaves half a list
        }
    }

    companion object {
        const val MIN_INTERVAL_MS = 5 * 60 * 1000L
    }
}

/** The saved answer, or null when there is none or it no longer parses (then the bundled list stays). */
internal fun parseCachedDirectory(json: Json, text: String?): EmergencyDirectory? {
    if (text.isNullOrBlank()) return null
    return runCatching { json.decodeFromString(EmergencyDirectoryDto.serializer(), text).toDirectory() }
        .getOrNull()
        ?.takeIf { !it.isEmpty }
}
