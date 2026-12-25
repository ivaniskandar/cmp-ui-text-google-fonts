package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import platform.Foundation.NSHTTPURLResponse
import platform.Foundation.NSURL
import platform.Foundation.NSURLComponents
import platform.Foundation.NSURLQueryItem
import platform.Foundation.NSURLSession
import platform.Foundation.NSURLSessionConfiguration
import platform.Foundation.dataTaskWithURL
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlin.math.abs

internal data class HttpGetResponse(
    val statusCode: Int,
    val body: ByteArray,
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is HttpGetResponse) return false
        return statusCode == other.statusCode && body.contentEquals(other.body)
    }

    override fun hashCode(): Int {
        var result = statusCode
        result = 31 * result + body.contentHashCode()
        return result
    }
}

internal sealed interface FontDownloadResult {
    class Success(
        val bytes: ByteArray,
    ) : FontDownloadResult

    class PermanentFailure(
        val reason: String,
    ) : FontDownloadResult

    class TransientFailure(
        val reason: String,
    ) : FontDownloadResult
}

internal class GoogleFontDownloader(
    private val httpGet: suspend (url: String) -> HttpGetResponse = ::defaultHttpGet,
) {
    suspend fun downloadFont(
        fontName: String,
        weight: FontWeight,
        style: FontStyle,
        bestEffort: Boolean = true,
    ): FontDownloadResult {
        return try {
            val exactCssUrl = buildGoogleFontsCssUrl(fontName, weight, style)
            var cssResponse = httpGet(exactCssUrl)

            if (cssResponse.statusCode == 400 && bestEffort) {
                val fallbackCssUrl = buildGoogleFontsCssUrl(fontName, weight = null, style = null)
                cssResponse = httpGet(fallbackCssUrl)
            }

            if (cssResponse.statusCode != 200) {
                val reason = "Google Fonts CSS request failed with status ${cssResponse.statusCode}"
                return if (cssResponse.statusCode in 400..499 && cssResponse.statusCode != 429) {
                    FontDownloadResult.PermanentFailure(reason)
                } else {
                    FontDownloadResult.TransientFailure(reason)
                }
            }

            val cssContent = cssResponse.body.decodeToString()
            val fontUrl =
                parseFontUrlFromCss(cssContent, weight, style, bestEffort)
                    ?: return FontDownloadResult.PermanentFailure(
                        "Could not find font URL in CSS for $fontName weight ${weight.weight} style $style",
                    )

            val fontResponse = httpGet(fontUrl)
            if (fontResponse.statusCode != 200) {
                val reason = "Google Fonts font download failed with status ${fontResponse.statusCode}"
                return if (fontResponse.statusCode in 400..499 && fontResponse.statusCode != 429) {
                    FontDownloadResult.PermanentFailure(reason)
                } else {
                    FontDownloadResult.TransientFailure(reason)
                }
            }

            if (fontResponse.body.isEmpty()) {
                return FontDownloadResult.TransientFailure("Downloaded font file was empty")
            }

            FontDownloadResult.Success(fontResponse.body)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            FontDownloadResult.TransientFailure(e.message ?: "Font download failed")
        }
    }

    companion object {
        private const val REQUEST_TIMEOUT_SECONDS = 15.0
        private const val RESOURCE_TIMEOUT_SECONDS = 30.0

        private val defaultSession: NSURLSession by lazy {
            val config =
                NSURLSessionConfiguration.defaultSessionConfiguration.apply {
                    timeoutIntervalForRequest = REQUEST_TIMEOUT_SECONDS
                    timeoutIntervalForResource = RESOURCE_TIMEOUT_SECONDS
                }
            NSURLSession.sessionWithConfiguration(config)
        }

        private suspend fun defaultHttpGet(url: String): HttpGetResponse =
            suspendCancellableCoroutine { continuation ->
                val nsUrl =
                    NSURL.URLWithString(url)
                        ?: run {
                            continuation.resumeWithException(IllegalArgumentException("Invalid URL: $url"))
                            return@suspendCancellableCoroutine
                        }
                val task =
                    defaultSession.dataTaskWithURL(nsUrl) { data, response, error ->
                        if (error != null) {
                            continuation.resumeWithException(RuntimeException(error.localizedDescription))
                            return@dataTaskWithURL
                        }
                        val statusCode = (response as? NSHTTPURLResponse)?.statusCode?.toInt() ?: 0
                        val bytes = data?.toByteArray() ?: ByteArray(0)
                        continuation.resume(HttpGetResponse(statusCode = statusCode, body = bytes))
                    }
                continuation.invokeOnCancellation { task.cancel() }
                task.resume()
            }
    }
}

internal fun buildGoogleFontsCssUrl(
    fontName: String,
    weight: FontWeight?,
    style: FontStyle?,
): String {
    val familyValue =
        if (weight != null && style != null) {
            val italicFlag = if (style == FontStyle.Italic) "1" else "0"
            "$fontName:ital,wght@$italicFlag,${weight.weight}"
        } else {
            fontName
        }
    val components =
        NSURLComponents.componentsWithString("https://fonts.googleapis.com/css2")
            ?: error("Failed to initialize Google Fonts base URL")
    components.queryItems =
        listOf(
            NSURLQueryItem(name = "family", value = familyValue),
            NSURLQueryItem(name = "display", value = "swap"),
        )
    return components.URL?.absoluteString
        ?: error("Failed to build Google Fonts URL for $fontName")
}

private val fontFaceRegex = Regex("""@font-face\s*\{([^}]+)\}""", RegexOption.DOT_MATCHES_ALL)
private val weightRegex = Regex("""font-weight:\s*(\d+)""")
private val styleRegex = Regex("""font-style:\s*(normal|italic)""")
private val srcUrlRegex = Regex("""src:\s*url\(['"]?(https://fonts\.gstatic\.com/[^)'"]+\.(?:ttf|otf))['"]?\)""")

internal fun parseFontUrlFromCss(
    css: String,
    weight: FontWeight,
    style: FontStyle,
    bestEffort: Boolean = true,
): String? {
    val targetStyle = if (style == FontStyle.Italic) "italic" else "normal"
    val targetWeight = weight.weight
    val candidates = mutableListOf<Triple<String, Int?, String?>>()

    for (match in fontFaceRegex.findAll(css)) {
        val block = match.groupValues[1]
        val url = srcUrlRegex.find(block)?.groupValues?.get(1) ?: continue
        val blockWeight = weightRegex.find(block)?.groupValues?.get(1)?.toIntOrNull()
        val blockStyle = styleRegex.find(block)?.groupValues?.get(1)

        if (blockWeight == targetWeight && blockStyle == targetStyle) {
            return url
        }
        candidates.add(Triple(url, blockWeight, blockStyle))
    }

    if (candidates.size == 1) {
        return candidates[0].first
    }
    if (bestEffort && candidates.isNotEmpty()) {
        return candidates.minByOrNull { (_, blockWeight, blockStyle) ->
            val stylePenalty = if (blockStyle == targetStyle) 0 else 1000
            val weightPenalty = abs((blockWeight ?: targetWeight) - targetWeight)
            stylePenalty + weightPenalty
        }?.first
    }
    return null
}
