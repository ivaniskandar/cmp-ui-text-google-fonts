package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.IO
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import org.jetbrains.skia.Data
import org.jetbrains.skia.FontMgr
import org.jetbrains.skia.Typeface
import platform.Foundation.NSDate
import platform.Foundation.NSLock
import platform.Foundation.timeIntervalSince1970

internal class GoogleFontRegistry(
    private val diskCache: GoogleFontDiskCache = GoogleFontDiskCache(),
    private val downloader: GoogleFontDownloader = GoogleFontDownloader(),
    private val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.IO),
    private val maxMemoryBytes: Long = DEFAULT_MAX_MEMORY_BYTES,
    private val transientRetryDelayMs: Long = DEFAULT_TRANSIENT_RETRY_DELAY_MS,
    private val nowMs: () -> Long = { (NSDate().timeIntervalSince1970 * 1000.0).toLong() },
    private val fontValidator: (ByteArray) -> Boolean = ::isValidSkiaFont,
) {
    private val lock = NSLock()
    private val memoryCache = LinkedHashMap<String, ByteArray>()
    private var currentMemoryBytes: Long = 0L
    private val permanentFailedKeys = mutableSetOf<String>()
    private val transientFailedUntilMs = mutableMapOf<String, Long>()
    private val inFlightLoads = mutableMapOf<String, Deferred<ByteArray?>>()

    fun cacheKey(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): String {
        val styleStr = if (style == FontStyle.Italic) "italic" else "normal"
        val modeStr = if (bestEffort) "best" else "exact"
        return "${name.lowercase()}:${weight.weight}:$styleStr:$modeStr"
    }

    /**
     * Retrieves font bytes strictly from in-memory cache without performing disk I/O.
     */
    fun getCachedBytes(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): ByteArray? {
        val key = cacheKey(name, weight, style, bestEffort)
        return lock.withLock {
            val bytes = memoryCache.remove(key) ?: return@withLock null
            memoryCache[key] = bytes
            bytes
        }
    }

    fun isCached(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): Boolean {
        val key = cacheKey(name, weight, style, bestEffort)
        return lock.withLock { memoryCache.containsKey(key) }
    }

    fun isFailed(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): Boolean {
        val key = cacheKey(name, weight, style, bestEffort)
        return lock.withLock { isKeyInFailureCooldownLocked(key, nowMs()) }
    }

    fun evict(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ) {
        val key = cacheKey(name, weight, style, bestEffort)
        lock.withLock {
            removeFromMemoryLocked(key)
            permanentFailedKeys.remove(key)
            transientFailedUntilMs.remove(key)
        }
        diskCache.delete(name, weight, style, bestEffort)
    }

    suspend fun loadFont(
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): ByteArray? {
        val key = cacheKey(name, weight, style, bestEffort)
        val deferred =
            lock.withLock {
                val cached = memoryCache.remove(key)
                if (cached != null) {
                    memoryCache[key] = cached
                    return cached
                }
                if (isKeyInFailureCooldownLocked(key, nowMs())) {
                    return null
                }
                inFlightLoads.getOrPut(key) {
                    scope.async {
                        fetchAndCacheFont(key, name, weight, style, bestEffort)
                    }
                }
            }
        return deferred.await()
    }

    private suspend fun fetchAndCacheFont(
        key: String,
        name: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean,
    ): ByteArray? {
        return try {
            // 1. Check disk cache first on background thread
            val diskBytes = diskCache.get(name, weight, style, bestEffort)
            if (diskBytes != null) {
                if (fontValidator(diskBytes)) {
                    lock.withLock { putInMemoryLocked(key, diskBytes) }
                    return diskBytes
                } else {
                    diskCache.delete(name, weight, style, bestEffort)
                }
            }

            // 2. Download from network
            when (val result = downloader.downloadFont(name, weight, style, bestEffort)) {
                is FontDownloadResult.Success -> {
                    if (fontValidator(result.bytes)) {
                        diskCache.put(name, weight, style, result.bytes, bestEffort)
                        lock.withLock {
                            putInMemoryLocked(key, result.bytes)
                            permanentFailedKeys.remove(key)
                            transientFailedUntilMs.remove(key)
                        }
                        result.bytes
                    } else {
                        lock.withLock {
                            transientFailedUntilMs[key] = nowMs() + transientRetryDelayMs
                        }
                        null
                    }
                }

                is FontDownloadResult.PermanentFailure -> {
                    lock.withLock {
                        permanentFailedKeys.add(key)
                        transientFailedUntilMs.remove(key)
                    }
                    null
                }

                is FontDownloadResult.TransientFailure -> {
                    lock.withLock {
                        transientFailedUntilMs[key] = nowMs() + transientRetryDelayMs
                    }
                    null
                }
            }
        } finally {
            lock.withLock {
                inFlightLoads.remove(key)
            }
        }
    }

    private fun isKeyInFailureCooldownLocked(
        key: String,
        currentTimeMs: Long,
    ): Boolean {
        if (key in permanentFailedKeys) return true
        val retryAfterMs = transientFailedUntilMs[key] ?: return false
        if (currentTimeMs < retryAfterMs) {
            return true
        }
        transientFailedUntilMs.remove(key)
        return false
    }

    private fun putInMemoryLocked(
        key: String,
        bytes: ByteArray,
    ) {
        removeFromMemoryLocked(key)
        memoryCache[key] = bytes
        currentMemoryBytes += bytes.size
        while (currentMemoryBytes > maxMemoryBytes && memoryCache.size > 1) {
            val iterator = memoryCache.entries.iterator()
            val oldest = iterator.next()
            currentMemoryBytes -= oldest.value.size
            iterator.remove()
        }
    }

    private fun removeFromMemoryLocked(key: String) {
        val removed = memoryCache.remove(key)
        if (removed != null) {
            currentMemoryBytes -= removed.size
        }
    }

    companion object {
        private const val DEFAULT_MAX_MEMORY_BYTES = 32L * 1024 * 1024
        private const val DEFAULT_TRANSIENT_RETRY_DELAY_MS = 30_000L

        internal var defaultInstance = GoogleFontRegistry()
    }
}

private inline fun <T> NSLock.withLock(block: () -> T): T {
    lock()
    return try {
        block()
    } finally {
        unlock()
    }
}

internal fun isValidSkiaFont(bytes: ByteArray): Boolean {
    if (bytes.size < 12) return false
    var data: Data? = null
    var typeface: Typeface? = null
    return try {
        data = Data.makeFromBytes(bytes)
        typeface = FontMgr.default.makeFromData(data)
        typeface != null
    } catch (_: Exception) {
        false
    } finally {
        typeface?.close()
        data?.close()
    }
}
