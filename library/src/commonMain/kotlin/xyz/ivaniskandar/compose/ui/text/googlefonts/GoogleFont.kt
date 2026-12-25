package xyz.ivaniskandar.compose.ui.text.googlefonts

import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight

class GoogleFont(
    val name: String,
    val bestEffort: Boolean = true,
) {
    init {
        require(name.isNotBlank()) { "name cannot be blank" }
    }

    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is GoogleFont) return false
        return name == other.name && bestEffort == other.bestEffort
    }

    override fun hashCode(): Int {
        var result = name.hashCode()
        result = 31 * result + bestEffort.hashCode()
        return result
    }

    override fun toString(): String = "GoogleFont(name='$name', bestEffort=$bestEffort)"
}

/**
 * Creates a [Font] backed by Google Fonts.
 *
 * This function is composable, allowing asynchronous font resolution to automatically
 * recompose the UI when the font finishes downloading.
 */
@Composable
expect fun Font(
    googleFont: GoogleFont,
    weight: FontWeight = FontWeight.Normal,
    style: FontStyle = FontStyle.Normal,
    variationSettings: FontVariation.Settings = FontVariation.Settings(weight, style),
): Font
