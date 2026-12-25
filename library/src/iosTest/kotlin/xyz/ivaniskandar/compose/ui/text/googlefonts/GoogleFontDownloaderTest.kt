package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertContentEquals
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class GoogleFontDownloaderTest {
    private val sampleCss =
        """
        @font-face {
          font-family: 'Roboto';
          font-style: normal;
          font-weight: 400;
          src: url(https://fonts.gstatic.com/s/roboto/v30/KFOmCnqEu92Fr1Me5WZLCzYlKw.ttf) format('truetype');
        }
        @font-face {
          font-family: 'Roboto';
          font-style: normal;
          font-weight: 700;
          src: url(https://fonts.gstatic.com/s/roboto/v30/KFOlCnqEu92Fr1MmWUlfBBc4.ttf) format('truetype');
        }
        """.trimIndent()

    @Test
    fun parseFontUrlExtractsExactWeightAndHandlesBestEffort() {
        val url400 = parseFontUrlFromCss(sampleCss, FontWeight.Normal, FontStyle.Normal, bestEffort = false)
        assertEquals("https://fonts.gstatic.com/s/roboto/v30/KFOmCnqEu92Fr1Me5WZLCzYlKw.ttf", url400)

        val url700 = parseFontUrlFromCss(sampleCss, FontWeight.Bold, FontStyle.Normal, bestEffort = false)
        assertEquals("https://fonts.gstatic.com/s/roboto/v30/KFOlCnqEu92Fr1MmWUlfBBc4.ttf", url700)

        val missingExact = parseFontUrlFromCss(sampleCss, FontWeight.Thin, FontStyle.Normal, bestEffort = false)
        assertNull(missingExact)

        val closestBestEffort = parseFontUrlFromCss(sampleCss, FontWeight.Thin, FontStyle.Normal, bestEffort = true)
        assertEquals("https://fonts.gstatic.com/s/roboto/v30/KFOmCnqEu92Fr1Me5WZLCzYlKw.ttf", closestBestEffort)
    }

    @Test
    fun buildCssUrlEscapesReservedCharacters() {
        val url = buildGoogleFontsCssUrl("Font&Bad#Name", FontWeight.Normal, FontStyle.Normal)
        assertTrue(url.startsWith("https://fonts.googleapis.com/css2?"))
        assertFalse(url.contains("#Name"))
        assertTrue(url.contains("%26"))
        assertTrue(url.contains("%23"))
    }

    @Test
    fun downloadFontSuccessReturnsBytes() =
        runTest {
            val fakeFontBytes = byteArrayOf(0, 1, 0, 0, 0, 4, 0, 0)
            val downloader =
                GoogleFontDownloader { url ->
                    when {
                        url.startsWith("https://fonts.googleapis.com/") -> {
                            HttpGetResponse(200, sampleCss.encodeToByteArray())
                        }

                        url.startsWith("https://fonts.gstatic.com/") -> {
                            HttpGetResponse(200, fakeFontBytes)
                        }

                        else -> {
                            HttpGetResponse(400, ByteArray(0))
                        }
                    }
                }

            val result = downloader.downloadFont("Roboto", FontWeight.Normal, FontStyle.Normal)

            val success = assertIs<FontDownloadResult.Success>(result)
            assertContentEquals(fakeFontBytes, success.bytes)
        }

    @Test
    fun downloadFontFallsBackToFamilyQueryWhenBestEffortIsTrue() =
        runTest {
            val requestedUrls = mutableListOf<String>()
            val fakeFontBytes = byteArrayOf(1, 2, 3, 4)
            val charmCss =
                """
                @font-face {
                  font-family: 'Charm';
                  font-style: normal;
                  font-weight: 400;
                  src: url(https://fonts.gstatic.com/s/charm/v14/7cHmv4oii5K0MeYv.ttf) format('truetype');
                }
                """.trimIndent()

            val downloader =
                GoogleFontDownloader { url ->
                    requestedUrls.add(url)
                    when {
                        url.contains("ital") -> HttpGetResponse(400, ByteArray(0))
                        url.startsWith("https://fonts.googleapis.com/") -> HttpGetResponse(200, charmCss.encodeToByteArray())
                        else -> HttpGetResponse(200, fakeFontBytes)
                    }
                }

            val result = downloader.downloadFont("Charm", FontWeight.Thin, FontStyle.Normal, bestEffort = true)

            val success = assertIs<FontDownloadResult.Success>(result)
            assertContentEquals(fakeFontBytes, success.bytes)
            assertEquals(3, requestedUrls.size)
        }

    @Test
    fun downloadFontDoesNotFallbackWhenBestEffortIsFalse() =
        runTest {
            var calls = 0
            val downloader =
                GoogleFontDownloader {
                    calls++
                    HttpGetResponse(400, "Bad request".encodeToByteArray())
                }

            val result = downloader.downloadFont("Charm", FontWeight.Thin, FontStyle.Normal, bestEffort = false)

            assertIs<FontDownloadResult.PermanentFailure>(result)
            assertEquals(1, calls)
        }

    @Test
    fun downloadFontClassifiesServerAndNetworkErrorsAsTransient() =
        runTest {
            val serverErrorDownloader = GoogleFontDownloader { HttpGetResponse(503, ByteArray(0)) }
            assertIs<FontDownloadResult.TransientFailure>(
                serverErrorDownloader.downloadFont("Roboto", FontWeight.Normal, FontStyle.Normal),
            )

            val networkErrorDownloader = GoogleFontDownloader { throw RuntimeException("No internet") }
            assertIs<FontDownloadResult.TransientFailure>(
                networkErrorDownloader.downloadFont("Roboto", FontWeight.Normal, FontStyle.Normal),
            )

            val emptyBodyDownloader =
                GoogleFontDownloader { url ->
                    if (url.startsWith("https://fonts.googleapis.com/")) {
                        HttpGetResponse(200, sampleCss.encodeToByteArray())
                    } else {
                        HttpGetResponse(200, ByteArray(0))
                    }
                }
            assertIs<FontDownloadResult.TransientFailure>(
                emptyBodyDownloader.downloadFont("Roboto", FontWeight.Normal, FontStyle.Normal),
            )
        }
}
