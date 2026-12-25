package xyz.ivaniskandar.compose.ui.text.googlefonts.sample

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.fastForEach
import xyz.ivaniskandar.compose.ui.text.googlefonts.Font
import xyz.ivaniskandar.compose.ui.text.googlefonts.GoogleFont

private val PresetFonts =
    listOf(
        "Google Sans",
        "Noto Serif Display",
        "JetBrains Mono",
        "Lora",
        "Space Grotesk",
    )

private val SampleWeights =
    listOf(
        "Light (300)" to FontWeight.Light,
        "Normal (400)" to FontWeight.Normal,
        "Medium (500)" to FontWeight.Medium,
        "SemiBold (600)" to FontWeight.SemiBold,
        "Bold (700)" to FontWeight.Bold,
    )

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun App() {
    MaterialTheme {
        val customFontInputState = rememberTextFieldState("Pacifico")
        var activeCustomFont by rememberSaveable { mutableStateOf("Pacifico") }
        val scrollBehavior = TopAppBarDefaults.pinnedScrollBehavior()

        Scaffold(
            topBar = {
                TopAppBar(
                    title = { Text("CMP Google Fonts") },
                    scrollBehavior = scrollBehavior,
                )
            },
        ) { innerPadding ->
            LazyColumn(
                modifier = Modifier
                    .nestedScroll(scrollBehavior.nestedScrollConnection)
                    .fillMaxSize(),
                contentPadding =
                    PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = innerPadding.calculateTopPadding() + 12.dp,
                        bottom = innerPadding.calculateBottomPadding() + 24.dp,
                    ),
                verticalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                item(key = "custom-font") {
                    CustomFontCard(
                        inputState = customFontInputState,
                        activeFontName = activeCustomFont,
                        onApply = {
                            val trimmed = customFontInputState.text.trim()
                            if (trimmed.isNotEmpty()) {
                                activeCustomFont = trimmed.toString()
                            }
                        },
                    )
                }

                items(PresetFonts, key = { it }) { fontName ->
                    FontShowcaseCard(fontName = fontName)
                }
            }
        }
    }
}

@Composable
private fun CustomFontCard(
    inputState: TextFieldState,
    activeFontName: String,
    onApply: () -> Unit,
) {
    val safeName = activeFontName.trim()
    val customFontFamily =
        if (safeName.isNotEmpty()) {
            rememberGoogleFontFamily(safeName)
        } else {
            FontFamily.Default
        }

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Try any Google Font",
                style = MaterialTheme.typography.titleMedium,
            )
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    state = inputState,
                    label = { Text("Font name") },
                    lineLimits = TextFieldLineLimits.SingleLine,
                    modifier = Modifier.weight(1f),
                )
                Button(
                    onClick = onApply,
                    enabled = inputState.text.isNotBlank(),
                ) {
                    Text("Load")
                }
            }
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "The quick brown fox jumps over the lazy dog.",
                fontFamily = customFontFamily,
                style = MaterialTheme.typography.titleLarge,
            )
        }
    }
}

@Composable
private fun FontShowcaseCard(fontName: String) {
    val fontFamily = rememberGoogleFontFamily(fontName)

    OutlinedCard(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            Text(
                text = fontName,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.primary,
            )
            Text(
                text = "The quick brown fox jumps over the lazy dog.",
                fontFamily = fontFamily,
                fontWeight = FontWeight.Normal,
                style = MaterialTheme.typography.titleLarge,
            )
            Text(
                text = "Italic: The quick brown fox jumps over the lazy dog.",
                fontFamily = fontFamily,
                fontStyle = FontStyle.Italic,
                style = MaterialTheme.typography.bodyLarge,
            )
            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
            SampleWeights.fastForEach { (label, weight) ->
                Text(
                    text = "$label — 0123456789",
                    fontFamily = fontFamily,
                    fontWeight = weight,
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
        }
    }
}

@Composable
private fun rememberGoogleFontFamily(name: String): FontFamily {
    val googleFont = remember(name) { GoogleFont(name = name) }
    return FontFamily(
        Font(googleFont = googleFont, weight = FontWeight.Light, style = FontStyle.Normal),
        Font(googleFont = googleFont, weight = FontWeight.Normal, style = FontStyle.Normal),
        Font(googleFont = googleFont, weight = FontWeight.Normal, style = FontStyle.Italic),
        Font(googleFont = googleFont, weight = FontWeight.Medium, style = FontStyle.Normal),
        Font(googleFont = googleFont, weight = FontWeight.SemiBold, style = FontStyle.Normal),
        Font(googleFont = googleFont, weight = FontWeight.Bold, style = FontStyle.Normal),
    )
}
