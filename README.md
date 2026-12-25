# CMP UI Text Google Fonts

[![Kotlin](https://img.shields.io/badge/kotlin-2.4.21-blue.svg?logo=kotlin)](http://kotlinlang.org)
[![Compose](https://img.shields.io/badge/compose-1.12.2-blue.svg?logo=jetpackcompose)](https://www.jetbrains.com/lp/compose-multiplatform)

Compose Multiplatform Google Fonts for **Android** and **iOS**. The API is modeled after `androidx.compose.ui:ui-text-google-fonts` so migration is minimal for typical usage.

This library is a temporary solution for [CMP-3976](https://youtrack.jetbrains.com/issue/CMP-3976/Support-for-Downloadable-Google-Fonts-ui-text-google-fonts) until 1st-party library is available.

## Usage

```kotlin
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import xyz.ivaniskandar.compose.ui.text.googlefonts.Font
import xyz.ivaniskandar.compose.ui.text.googlefonts.GoogleFont

@Composable
fun Greeting() {
    val inter = GoogleFont("Inter")
    val interFontFamily = FontFamily(
        Font(googleFont = inter, weight = FontWeight.Normal),
        Font(googleFont = inter, weight = FontWeight.Medium),
        Font(googleFont = inter, weight = FontWeight.Bold),
        Font(googleFont = inter, weight = FontWeight.Normal, style = FontStyle.Italic),
    )

    Text(
        text = "Hello, Google Fonts!",
        fontFamily = interFontFamily,
    )
}
```

## Supported Platforms

| Platform    | Implementation                                                                                                                                                             |
|-------------|----------------------------------------------------------------------------------------------------------------------------------------------------------------------------|
| **Android** | Delegates to `androidx.compose.ui:ui-text-google-fonts`.                                                                                                                   |
| **iOS**     | Downloads font files via the Google Fonts CSS API, and caches them in an in-memory LRU cache plus the app's `NSCachesDirectory`. Falls back to `SystemFont` while loading. |

## Installation

[![Maven Central](https://img.shields.io/maven-central/v/xyz.ivaniskandar/cmp-ui-text-google-fonts)](https://central.sonatype.com/artifact/xyz.ivaniskandar/cmp-ui-text-google-fonts)

```kotlin
kotlin {
    sourceSets {
        commonMain.dependencies {
            implementation("xyz.ivaniskandar:cmp-ui-text-google-fonts:{version}")
        }
    }
}
```

## Sample App

- **Android:**
  ```bash
  ./gradlew :sample:androidApp:installDebug
  ```
- **iOS:**
  Open `iosApp/iosApp.xcodeproj` in Xcode and run the `iosApp` scheme on a simulator or device.

## License

```
Copyright 2026 Ivan Iskandar

Licensed under the Apache License, Version 2.0 (the "License");
you may not use this file except in compliance with the License.
You may obtain a copy of the License at

    http://www.apache.org/licenses/LICENSE-2.0

Unless required by applicable law or agreed to in writing, software
distributed under the License is distributed on an "AS IS" BASIS,
WITHOUT WARRANTIES OR CONDITIONS OF ANY KIND, either express or implied.
See the License for the specific language governing permissions and
limitations under the License.
```
