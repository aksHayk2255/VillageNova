import java.util.Properties
import org.gradle.api.GradleException

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

val localProperties = Properties().apply {
    val propertiesFile = rootProject.file("local.properties")
    if (propertiesFile.exists()) {
        propertiesFile.inputStream().use { load(it) }
    }
}
val signingProperties = Properties().apply {
    val propertiesFile = rootProject.file("signing.properties")
    if (propertiesFile.exists()) {
        propertiesFile.inputStream().use { load(it) }
    }
}

fun resolveConfigValue(key: String, defaultValue: String = ""): String =
    providers.gradleProperty(key)
        .orElse(providers.environmentVariable(key))
        .orElse(localProperties.getProperty(key) ?: signingProperties.getProperty(key) ?: defaultValue)
        .get()

val mapsApiKey = resolveConfigValue("MAPS_API_KEY")
val mapsConfigured = mapsApiKey.isNotBlank() &&
    !mapsApiKey.contains("your_", ignoreCase = true) &&
    !mapsApiKey.contains("placeholder", ignoreCase = true)
val debugApiBaseUrl = resolveConfigValue("DEBUG_API_BASE_URL", "http://10.0.2.2:5000/api/")
val releaseApiBaseUrl = resolveConfigValue("RELEASE_API_BASE_URL", "https://api.villagenova.in/api/")

val releaseStoreFile = resolveConfigValue("RELEASE_STORE_FILE")
val releaseStorePassword = resolveConfigValue("RELEASE_STORE_PASSWORD")
val releaseKeyAlias = resolveConfigValue("RELEASE_KEY_ALIAS")
val releaseKeyPassword = resolveConfigValue("RELEASE_KEY_PASSWORD")
val releaseSigningConfigured = releaseStoreFile.isNotBlank() &&
    releaseStorePassword.isNotBlank() &&
    releaseKeyAlias.isNotBlank() &&
    releaseKeyPassword.isNotBlank()

val isReleaseTaskRequested = gradle.startParameter.taskNames.any {
    it.contains("Release", ignoreCase = true)
}
if (isReleaseTaskRequested) {
    val normalizedReleaseUrl = releaseApiBaseUrl.trim().lowercase()
    if (!normalizedReleaseUrl.startsWith("https://")) {
        throw GradleException(
            "RELEASE_API_BASE_URL must use HTTPS for release builds. Current value: '$releaseApiBaseUrl'"
        )
    }
    if (!normalizedReleaseUrl.endsWith("/")) {
        throw GradleException(
            "RELEASE_API_BASE_URL must end with '/'. Current value: '$releaseApiBaseUrl'"
        )
    }
    if (normalizedReleaseUrl.contains("localhost") ||
        normalizedReleaseUrl.contains("127.0.0.1") ||
        normalizedReleaseUrl.contains("10.0.2.2")
    ) {
        throw GradleException(
            "RELEASE_API_BASE_URL must never point to localhost or emulator addresses in release builds."
        )
    }
    if (!releaseSigningConfigured) {
        throw GradleException(
            "Release signing credentials are missing. Provide RELEASE_STORE_FILE, RELEASE_STORE_PASSWORD, RELEASE_KEY_ALIAS, and RELEASE_KEY_PASSWORD via Gradle properties, environment variables, or signing.properties."
        )
    }
    if (!rootProject.file(releaseStoreFile).exists()) {
        throw GradleException(
            "Release keystore file not found at '$releaseStoreFile'."
        )
    }
}

android {
    namespace = "com.villagenova.app"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.villagenova.app"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        buildConfigField("boolean", "MAPS_CONFIGURED", mapsConfigured.toString())
        manifestPlaceholders["MAPS_API_KEY"] = mapsApiKey
    }

    signingConfigs {
        create("release") {
            if (releaseSigningConfigured) {
                storeFile = rootProject.file(releaseStoreFile)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            buildConfigField("String", "API_BASE_URL", "\"${debugApiBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
        }
        release {
            if (releaseSigningConfigured) {
                signingConfig = signingConfigs.getByName("release")
            }
            buildConfigField("String", "API_BASE_URL", "\"${releaseApiBaseUrl.replace("\\", "\\\\").replace("\"", "\\\"")}\"")
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.material.icons.extended)

    implementation(libs.androidx.navigation.compose)
    implementation(libs.retrofit.core)
    implementation(libs.retrofit.converter.gson)
    implementation(libs.okhttp.core)
    implementation(libs.okhttp.logging)
    implementation(libs.coil.compose)
    implementation(libs.maps.compose)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
