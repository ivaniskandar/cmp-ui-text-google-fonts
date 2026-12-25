package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.cinterop.ExperimentalForeignApi
import platform.Foundation.NSFileManager
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSUUID
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

@OptIn(ExperimentalForeignApi::class)
class GoogleFontDiskCacheTest {
    private val rootDir = "${NSTemporaryDirectory().trimEnd('/')}/google_fonts_test_${NSUUID().UUIDString}"
    private val diskCache = GoogleFontDiskCache(rootDir)

    @AfterTest
    fun tearDown() {
        NSFileManager.defaultManager.removeItemAtPath(rootDir, error = null)
    }

    @Test
    fun returnsNullWhenNotCached() {
        assertFalse(diskCache.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
        assertNull(diskCache.get("Roboto", FontWeight.Normal, FontStyle.Normal))
    }

    @Test
    fun writesAndReadsCachedBytes() {
        val sampleBytes = byteArrayOf(1, 2, 3, 4, 5)
        diskCache.put("Roboto", FontWeight.Normal, FontStyle.Normal, sampleBytes)

        assertTrue(diskCache.isCached("Roboto", FontWeight.Normal, FontStyle.Normal))
        val readBytes = diskCache.get("Roboto", FontWeight.Normal, FontStyle.Normal)
        assertContentEquals(sampleBytes, readBytes)
    }

    @Test
    fun removesCorruptedZeroByteFile() {
        val filePath = diskCache.getFilePath("Roboto", FontWeight.Bold, FontStyle.Normal)
        NSFileManager.defaultManager.createDirectoryAtPath(
            path = rootDir,
            withIntermediateDirectories = true,
            attributes = null,
            error = null,
        )
        assertTrue(NSFileManager.defaultManager.createFileAtPath(filePath, contents = null, attributes = null))
        assertTrue(NSFileManager.defaultManager.fileExistsAtPath(filePath))

        assertFalse(diskCache.isCached("Roboto", FontWeight.Bold, FontStyle.Normal))
        assertNull(diskCache.get("Roboto", FontWeight.Bold, FontStyle.Normal))
        assertFalse(NSFileManager.defaultManager.fileExistsAtPath(filePath))
    }

    @Test
    fun sanitizesPathTraversalFontNamesInsideRootDirectory() {
        val traversalPath = diskCache.getFilePath("../../Documents/secret", FontWeight.Normal, FontStyle.Normal)
        val absolutePath = diskCache.getFilePath("/etc/passwd", FontWeight.Normal, FontStyle.Normal)

        assertTrue(traversalPath.startsWith("$rootDir/"))
        assertFalse(traversalPath.removePrefix("$rootDir/").contains("/"))
        assertFalse(traversalPath.contains(".."))

        assertTrue(absolutePath.startsWith("$rootDir/"))
        assertFalse(absolutePath.removePrefix("$rootDir/").contains("/"))
    }

    @Test
    fun separatesBestEffortAndExactCacheEntries() {
        val bestBytes = byteArrayOf(1, 2, 3)
        val exactBytes = byteArrayOf(4, 5, 6)

        diskCache.put("Charm", FontWeight.Thin, FontStyle.Normal, bestBytes, bestEffort = true)
        diskCache.put("Charm", FontWeight.Thin, FontStyle.Normal, exactBytes, bestEffort = false)

        assertContentEquals(bestBytes, diskCache.get("Charm", FontWeight.Thin, FontStyle.Normal, bestEffort = true))
        assertContentEquals(exactBytes, diskCache.get("Charm", FontWeight.Thin, FontStyle.Normal, bestEffort = false))
    }
}
