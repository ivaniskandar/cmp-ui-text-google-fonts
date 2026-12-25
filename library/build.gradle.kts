import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.kotlin.multiplatform)
    alias(libs.plugins.android.kotlinMultiplatformLibrary)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.compose.compiler)
    alias(libs.plugins.vanniktech.mavenPublish)
}

group = "xyz.ivaniskandar"
version = "0.1.0"

kotlin {
    android {
        namespace = "xyz.ivaniskandar.compose.ui.text.googlefonts"
        compileSdk = 37
        minSdk = 23
        withHostTest {}
        compilerOptions {
            jvmTarget.set(JvmTarget.JVM_11)
        }
    }

    iosArm64()
    iosSimulatorArm64()

    sourceSets {
        commonMain.dependencies {
            api(libs.jetbrains.compose.ui)
            implementation(libs.jetbrains.compose.runtime)
        }

        androidMain.dependencies {
            implementation(libs.androidx.compose.uiGoogleFonts)
        }

        iosMain.dependencies {
            implementation(libs.kotlinx.coroutines.core)
        }

        commonTest.dependencies {
            implementation(libs.kotlin.test)
            implementation(libs.kotlinx.coroutines.test)
        }
    }
}

val isSigningRequired =
    gradle.startParameter.taskNames.any { it.contains("MavenCentral", ignoreCase = true) } ||
        providers.gradleProperty("signingInMemoryKey").isPresent ||
        providers.gradleProperty("signing.keyId").isPresent ||
        providers.gradleProperty("signing.gnupg.keyName").isPresent ||
        providers.environmentVariable("ORG_GRADLE_PROJECT_signingInMemoryKey").isPresent

mavenPublishing {
    publishToMavenCentral()
    if (isSigningRequired) {
        signAllPublications()
    }

    coordinates(group.toString(), "cmp-ui-text-google-fonts", version.toString())

    pom {
        name = "CMP UI Text Google Fonts"
        description = "Compose Multiplatform Google Fonts support for Android and iOS."
        inceptionYear = "2026"
        url = "https://github.com/ivaniskandar/cmp-ui-text-google-fonts"

        licenses {
            license {
                name = "The Apache License, Version 2.0"
                url = "https://www.apache.org/licenses/LICENSE-2.0.txt"
                distribution = "https://www.apache.org/licenses/LICENSE-2.0.txt"
            }
        }

        developers {
            developer {
                id = "ivaniskandar"
                name = "Ivan Iskandar"
                url = "https://github.com/ivaniskandar"
            }
        }

        scm {
            url = "https://github.com/ivaniskandar/cmp-ui-text-google-fonts"
            connection = "scm:git:git://github.com/ivaniskandar/cmp-ui-text-google-fonts.git"
            developerConnection = "scm:git:ssh://git@github.com/ivaniskandar/cmp-ui-text-google-fonts.git"
        }
    }
}
