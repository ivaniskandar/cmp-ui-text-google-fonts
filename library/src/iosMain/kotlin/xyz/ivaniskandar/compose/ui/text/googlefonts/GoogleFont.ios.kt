package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.platform.SystemFont
import androidx.compose.ui.text.platform.Font as SkiaFont

@OptIn(ExperimentalTextApi::class)
@Composable
actual fun Font(
    googleFont: GoogleFont,
    weight: FontWeight,
    style: FontStyle,
    variationSettings: FontVariation.Settings,
): Font {
    val registry = GoogleFontRegistry.defaultInstance
    val key =
        remember(googleFont.name, googleFont.bestEffort, weight, style) {
            registry.cacheKey(googleFont.name, weight, style, googleFont.bestEffort)
        }
    var fontBytes by remember(key) {
        mutableStateOf(registry.getCachedBytes(googleFont.name, weight, style, googleFont.bestEffort))
    }

    LaunchedEffect(key) {
        if (fontBytes == null) {
            fontBytes = registry.loadFont(googleFont.name, weight, style, googleFont.bestEffort)
        }
    }

    return remember(key, fontBytes, variationSettings) {
        val bytes = fontBytes
        if (bytes != null) {
            SkiaFont(
                identity = key,
                data = bytes,
                weight = weight,
                style = style,
                variationSettings = variationSettings,
            )
        } else {
            SystemFont(
                identity = "Fallback-${googleFont.name}",
                weight = weight,
                style = style,
                variationSettings = variationSettings,
            )
        }
    }
}
