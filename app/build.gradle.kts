// SPDX-FileCopyrightText: 2026 Sam Lin
// SPDX-License-Identifier: GPL-3.0-or-later

import com.github.jk1.license.filter.LicenseBundleNormalizer
import com.github.jk1.license.render.InventoryMarkdownReportRenderer
import com.github.jk1.license.render.ReportRenderer
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    // Kotlin compilation is provided by AGP 9 built-in Kotlin support.
    alias(libs.plugins.kotlin.compose)
    // Required for type-safe Navigation Compose routes.
    alias(libs.plugins.kotlin.serialization)
    // CI license check: .\gradlew.bat checkLicense --no-configuration-cache
    alias(libs.plugins.license.report)
}

/**
 * Release signing material, from environment variables (CI) or an untracked
 * keystore.properties in the repository root (local builds). Returns null when
 * neither is present, in which case the release APK is left unsigned.
 */
fun releaseSigning(): Map<String, String>? {
    val keys = listOf("storeFile", "storePassword", "keyAlias", "keyPassword")
    val env = mapOf(
        "storeFile" to System.getenv("SONICLIBRE_KEYSTORE_FILE"),
        "storePassword" to System.getenv("SONICLIBRE_KEYSTORE_PASSWORD"),
        "keyAlias" to System.getenv("SONICLIBRE_KEY_ALIAS"),
        "keyPassword" to System.getenv("SONICLIBRE_KEY_PASSWORD"),
    )
    if (env.values.all { !it.isNullOrBlank() }) return env.mapValues { it.value!! }

    val file = rootProject.file("keystore.properties")
    if (!file.isFile) return null
    val props = Properties().apply { file.inputStream().use { load(it) } }
    val values = keys.associateWith { props.getProperty(it).orEmpty() }
    require(values.values.all { it.isNotBlank() }) {
        "keystore.properties must define ${keys.joinToString()}"
    }
    return values
}

val signing = releaseSigning()

android {
    namespace = "com.soniclibre.app"
    // Compose 1.13 requires compiling against API 37.1 or later.
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "com.soniclibre.app"
        minSdk = 26
        targetSdk = 37
        // versionCode must increase with every published release.
        versionCode = 1
        versionName = "0.1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        if (signing != null) {
            create("release") {
                storeFile = rootProject.file(signing.getValue("storeFile"))
                storePassword = signing.getValue("storePassword")
                keyAlias = signing.getValue("keyAlias")
                keyPassword = signing.getValue("keyPassword")
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            // Built-in JaCoCo report: .\gradlew.bat createDebugUnitTestCoverageReport
            enableUnitTestCoverage = true
        }
        release {
            if (signing != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    dependenciesInfo {
        // AGP otherwise adds a dependency list encrypted with Google's key to the APK signing
        // block. F-Droid rejects it because nobody else can read it, and it is not needed.
        includeInApk = false
        includeInBundle = false
    }

    bundle {
        // The in-app language picker needs every language in the install, not only the device's.
        language {
            enableSplit = false
        }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        // Every string must exist in all nine languages, and no translation may lack an English original.
        error += setOf("MissingTranslation", "ExtraTranslation")
    }
}

licenseReport {
    // Only what ships in the release APK; test and tooling dependencies are not distributed.
    configurations = arrayOf("releaseRuntimeClasspath")
    filters = arrayOf(LicenseBundleNormalizer())
    renderers = arrayOf<ReportRenderer>(InventoryMarkdownReportRenderer("THIRD-PARTY.md", "SonicLibre"))
    allowedLicensesFile = rootProject.file("config/allowed-licenses.json")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.datastore)
    implementation(libs.kotlinx.serialization.json)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)

    androidTestImplementation(libs.androidx.test.core)
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    // Hosts createComposeRule's empty activity in debug builds only.
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
