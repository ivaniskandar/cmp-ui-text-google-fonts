package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.addressOf
import kotlinx.cinterop.usePinned
import platform.Foundation.NSCachesDirectory
import platform.Foundation.NSData
import platform.Foundation.NSFileManager
import platform.Foundation.NSFileSize
import platform.Foundation.NSNumber
import platform.Foundation.NSTemporaryDirectory
import platform.Foundation.NSURL
import platform.Foundation.NSUserDomainMask
import platform.Foundation.create
import platform.Foundation.dataWithContentsOfFile
import platform.Foundation.writeToFile
import platform.posix.memcpy

@OptIn(ExperimentalForeignApi::class)
internal class GoogleFontDiskCache(
    private val rootDirectory: String = defaultCachesDirectory(),
) {
    internal fun getFilePath(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): String {
        val lowered = fontName.lowercase()
        val safePrefix =
            lowered
                .replace(nonAlphaNumRegex, "_")
                .trim('_')
                .take(48)
                .ifEmpty { "font" }
        val hash = fnv1a64Hex(lowered)
        val styleStr = if (style == FontStyle.Italic) "italic" else "normal"
        val modeStr = if (bestEffort) "best" else "exact"
        val fileName = "${safePrefix}_${hash}_${weight.weight}_${styleStr}_$modeStr.ttf"
        return "${rootDirectory.trimEnd('/')}/$fileName"
    }

    fun isCached(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): Boolean {
        val path = getFilePath(fontName, weight, style, bestEffort)
        return try {
            val attrs = NSFileManager.defaultManager.attributesOfItemAtPath(path, error = null)
            val size = (attrs?.get(NSFileSize) as? NSNumber)?.longLongValue ?: 0L
            size > 0L
        } catch (_: Exception) {
            false
        }
    }

    fun get(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): ByteArray? {
        val path = getFilePath(fontName, weight, style, bestEffort)
        return try {
            val data = NSData.dataWithContentsOfFile(path) ?: return null
            if (data.length == 0uL) {
                delete(fontName, weight, style, bestEffort)
                return null
            }
            data.toByteArray()
        } catch (_: Exception) {
            null
        }
    }

    fun put(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bytes: ByteArray,
        bestEffort: Boolean = true,
    ) {
        if (bytes.isEmpty()) return
        val path = getFilePath(fontName, weight, style, bestEffort)
        try {
            NSFileManager.defaultManager.createDirectoryAtPath(
                path = rootDirectory,
                withIntermediateDirectories = true,
                attributes = null,
                error = null,
            )
            bytes.toNSData().writeToFile(path, atomically = true)
        } catch (_: Exception) {
            // Best-effort disk cache write
        }
    }

    fun delete(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ) {
        val path = getFilePath(fontName, weight, style, bestEffort)
        try {
            NSFileManager.defaultManager.removeItemAtPath(path, error = null)
        } catch (_: Exception) {
            // Ignore missing or undeletable cache entry
        }
    }

    companion object {
        private val nonAlphaNumRegex = Regex("[^a-z0-9]+")

        private fun defaultCachesDirectory(): String {
            val url =
                NSFileManager.defaultManager.URLsForDirectory(
                    NSCachesDirectory,
                    NSUserDomainMask,
                ).firstOrNull() as? NSURL
            val basePath = url?.path ?: NSTemporaryDirectory().trimEnd('/')
            return "$basePath/google_fonts"
        }

        private fun fnv1a64Hex(value: String): String {
            var hash = -0x340d631b7bdddcdbL
            for (byte in value.encodeToByteArray()) {
                hash = hash xor (byte.toLong() and 0xFFL)
                hash *= 0x100000001b3L
            }
            return hash.toULong().toString(16).padStart(16, '0')
        }
    }
}

@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
internal fun ByteArray.toNSData(): NSData =
    usePinned { pinned ->
        NSData.create(bytes = pinned.addressOf(0), length = size.toULong())
    }

@OptIn(ExperimentalForeignApi::class)
internal fun NSData.toByteArray(): ByteArray {
    val len = length.toInt()
    if (len == 0) return ByteArray(0)
    return ByteArray(len).apply {
        usePinned { pinned ->
            memcpy(pinned.addressOf(0), this@toByteArray.bytes, length)
        }
    }
}
