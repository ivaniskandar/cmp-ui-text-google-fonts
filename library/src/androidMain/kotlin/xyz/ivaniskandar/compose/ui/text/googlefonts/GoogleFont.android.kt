package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.googlefonts.Font as AndroidXGoogleFont
import androidx.compose.ui.text.googlefonts.GoogleFont as AndroidXGoogleFontClass

@Composable
actual fun Font(
    googleFont: GoogleFont,
    weight: FontWeight,
    style: FontStyle,
    variationSettings: FontVariation.Settings,
): Font =
    remember(googleFont, weight, style, variationSettings) {
        val androidFont =
            AndroidXGoogleFontClass(
                name = googleFont.name,
                bestEffort = googleFont.bestEffort,
            )
        AndroidXGoogleFont(
            googleFont = androidFont,
            weight = weight,
            style = style,
            variationSettings = variationSettings,
        )
    }
