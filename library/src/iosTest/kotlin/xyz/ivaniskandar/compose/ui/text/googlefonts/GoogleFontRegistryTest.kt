package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.runTest
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class GoogleFontRegistryTest {
    private val rootDir = "${NSTemporaryDirectory().trimEnd('/')}/google_fonts_registry_test_${NSUUID().UUIDString}"
    private val diskCache = GoogleFontDiskCache(rootDir)

    private val sampleCss =
        """
        @font-face {
          font-family: 'Roboto';
          font-style: normal;
          font-weight: 400;
          src: url(https://fonts.gstatic.com/s/roboto/v30/test.ttf) format('truetype');
        }
        """.trimIndent()

    // Synthetic TrueType header bytes (not a full Skia font; used with fake validator)
    private val fakeValidFontBytes =
        byteArrayOf(
            0x00, 0x01, 0x00, 0x00,
            0x00, 0x04,
            0x00, 0x40,
            0x00, 0x02,
            0x00, 0x20,
        )

    private val corruptFontBytes = "<html>404 Not Found</html>".encodeToByteArray()

    private fun fakeValidator(bytes: ByteArray): Boolean = bytes.contentEquals(fakeValidFontBytes) || bytes.size == 16

    @AfterTest
    fun tearDown() {
        NSFileManager.defaultManager.removeItemAtPath(rootDir, error = null)
    }

    @Test
    fun getCachedBytesDoesNotReadDiskDirectly() {
        val downloader = GoogleFontDownloader { HttpGetResponse(400, ByteArray(0)) }
        val registry =
            GoogleFontRegistry(
                diskCache = diskCache,
                downloader = downloader,
                scope = CoroutineScope(SupervisorJob() + Dispatchers.Default),
                fontValidator = ::fakeValidator,
            )

        diskCache.put("Roboto", FontWeight.Normal, FontStyle.Normal, fakeValidFontBytes)
        assertTrue(diskCache.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))

        val cached = registry.getCachedBytes("Roboto", FontWeight.Normal, FontStyle.Normal)
        assertNull(cached, "getCachedBytes must not perform synchronous disk I/O on the main thread")
        assertFalse(registry.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
    }

    @Test
    fun permanentFailureIsCachedAndNotRetried() =
        runTest {
            var networkCalls = 0
            val downloader =
                GoogleFontDownloader {
                    networkCalls++
                    HttpGetResponse(404, "Not found".encodeToByteArray())
                }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    fontValidator = ::fakeValidator,
                )

            assertNull(registry.loadFont("UnknownFont", FontWeight.Normal, FontStyle.Normal))
            assertEquals(1, networkCalls)
            assertTrue(registry.isFailed("UnknownFont", FontWeight.Normal, FontStyle.Normal))

            assertNull(registry.loadFont("UnknownFont", FontWeight.Normal, FontStyle.Normal))
            assertEquals(1, networkCalls, "Permanent 404 failure must not be retried")
        }

    @Test
    fun transientFailureRetriesAfterCooldownExpires() =
        runTest {
            var currentTimeMs = 1_000L
            var attempt = 0
            val downloader =
                GoogleFontDownloader { url ->
                    if (url.startsWith("https://fonts.googleapis.com/")) {
                        attempt++
                        if (attempt == 1) {
                            HttpGetResponse(503, ByteArray(0))
                        } else {
                            HttpGetResponse(200, sampleCss.encodeToByteArray())
                        }
                    } else {
                        HttpGetResponse(200, fakeValidFontBytes)
                    }
                }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    transientRetryDelayMs = 30_000L,
                    nowMs = { currentTimeMs },
                    fontValidator = ::fakeValidator,
                )

            // First attempt fails transiently
            assertNull(registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal))
            assertEquals(1, attempt)
            assertTrue(registry.isFailed("Roboto", FontWeight.Normal, FontStyle.Normal))

            // Still inside cooldown: skipped
            currentTimeMs += 10_000L
            assertNull(registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal))
            assertEquals(1, attempt)

            // After cooldown expires: retries and succeeds
            currentTimeMs += 25_000L
            val loaded = registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal)
            assertContentEquals(fakeValidFontBytes, loaded)
            assertEquals(2, attempt)
        }

    @Test
    fun skiaValidatorRejectsTruncatedTrueTypeHeader() {
        assertFalse(isValidSkiaFont(fakeValidFontBytes))
        assertFalse(isValidSkiaFont(corruptFontBytes))
    }

    @Test
    fun corruptFontBytesAreEvictedFromDiskAndNotCachedInMemory() =
        runTest {
            val downloader = GoogleFontDownloader { HttpGetResponse(404, ByteArray(0)) }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    fontValidator = ::fakeValidator,
                )

            diskCache.put("CorruptFont", FontWeight.Normal, FontStyle.Normal, corruptFontBytes)
            assertTrue(diskCache.isCached("CorruptFont", FontWeight.Normal, FontStyle.Normal))

            assertNull(registry.loadFont("CorruptFont", FontWeight.Normal, FontStyle.Normal))

            assertFalse(diskCache.isCached("CorruptFont", FontWeight.Normal, FontStyle.Normal))
            assertNull(registry.getCachedBytes("CorruptFont", FontWeight.Normal, FontStyle.Normal))
        }

    @Test
    fun validFontFromDiskIsLoadedIntoMemory() =
        runTest {
            val downloader = GoogleFontDownloader { HttpGetResponse(400, ByteArray(0)) }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    fontValidator = ::fakeValidator,
                )

            diskCache.put("Roboto", FontWeight.Normal, FontStyle.Normal, fakeValidFontBytes)

            val loaded = registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal)
            assertNotNull(loaded)
            assertContentEquals(fakeValidFontBytes, registry.getCachedBytes("Roboto", FontWeight.Normal, FontStyle.Normal))
            assertTrue(registry.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
        }

    @Test
    fun concurrentLoadsAreDeduplicated() =
        runTest {
            var cssRequests = 0
            val gate = CompletableDeferred<Unit>()
            val downloader =
                GoogleFontDownloader { url ->
                    if (url.startsWith("https://fonts.googleapis.com/")) {
                        cssRequests++
                        gate.await()
                        HttpGetResponse(200, sampleCss.encodeToByteArray())
                    } else {
                        HttpGetResponse(200, fakeValidFontBytes)
                    }
                }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    fontValidator = ::fakeValidator,
                )

            val load1 = async { registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal) }
            val load2 = async { registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal) }
            gate.complete(Unit)

            val results = awaitAll(load1, load2)
            assertEquals(1, cssRequests, "Concurrent loads for the same font must share one network request")
            assertContentEquals(fakeValidFontBytes, results[0])
            assertContentEquals(fakeValidFontBytes, results[1])
        }

    @Test
    fun evictClearsMemoryDiskAndFailureState() =
        runTest {
            val downloader = GoogleFontDownloader { HttpGetResponse(404, ByteArray(0)) }
            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = downloader,
                    scope = backgroundScope,
                    fontValidator = ::fakeValidator,
                )

            diskCache.put("Roboto", FontWeight.Normal, FontStyle.Normal, fakeValidFontBytes)
            assertNotNull(registry.loadFont("Roboto", FontWeight.Normal, FontStyle.Normal))

            registry.evict("Roboto", FontWeight.Normal, FontStyle.Normal)
            assertFalse(registry.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
            assertFalse(diskCache.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
        }

    @Test
    fun memoryCacheEvictsLeastRecentlyUsedEntriesWhenCapExceeded() =
        runTest {
            val fontA = ByteArray(16) { 1 }
            val fontB = ByteArray(16) { 2 }
            val fontC = ByteArray(16) { 3 }
            diskCache.put("FontA", FontWeight.Normal, FontStyle.Normal, fontA)
            diskCache.put("FontB", FontWeight.Normal, FontStyle.Normal, fontB)
            diskCache.put("FontC", FontWeight.Normal, FontStyle.Normal, fontC)

            val registry =
                GoogleFontRegistry(
                    diskCache = diskCache,
                    downloader = GoogleFontDownloader { HttpGetResponse(404, ByteArray(0)) },
                    scope = backgroundScope,
                    maxMemoryBytes = 32L,
                    fontValidator = ::fakeValidator,
                )

            assertNotNull(registry.loadFont("FontA", FontWeight.Normal, FontStyle.Normal))
            assertNotNull(registry.loadFont("FontB", FontWeight.Normal, FontStyle.Normal))
            // Touch FontA so FontB becomes the least recently used entry
            assertNotNull(registry.getCachedBytes("FontA", FontWeight.Normal, FontStyle.Normal))

            // Loading FontC pushes total to 48 bytes > 32 cap -> FontB must be evicted, FontA kept
            assertNotNull(registry.loadFont("FontC", FontWeight.Normal, FontStyle.Normal))
            assertTrue(registry.isCached("FontA", FontWeight.Normal, FontStyle.Normal))
            assertFalse(registry.isCached("FontB", FontWeight.Normal, FontStyle.Normal))
            assertTrue(registry.isCached("FontC", FontWeight.Normal, FontStyle.Normal))
        }
}
