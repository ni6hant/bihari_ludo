import java.io.File
import java.util.Properties
import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Signing material can live outside the project (for security). Point to it
// with -Pbihari.keystoreProperties=<absolute path> or BIHARI_KEYSTORE_PROPERTIES.
// The storeFile inside that properties file may also be an absolute path.
val keystorePropertiesOverride = providers.gradleProperty("bihari.keystoreProperties").orNull
    ?: providers.environmentVariable("BIHARI_KEYSTORE_PROPERTIES").orNull
val keystorePropertiesFile = if (keystorePropertiesOverride != null) {
    File(keystorePropertiesOverride)
} else {
    rootProject.file("keystore.properties")
}
val keystoreProperties = Properties().apply {
    if (keystorePropertiesFile.isFile) {
        keystorePropertiesFile.inputStream().use { load(it) }
    }
}
// A Windows path in a .properties file loses its backslashes (they are escape
// characters), so build-release.bat passes the raw store path separately,
// normalized to forward slashes.
val storeFileOverride = providers.gradleProperty("bihari.storeFile").orNull
    ?: providers.environmentVariable("BIHARI_STORE_FILE").orNull
fun signingFile(key: String): File {
    if (key == "storeFile" && storeFileOverride != null) {
        val override = File(storeFileOverride)
        // Relative store paths belong to the properties file's folder.
        return if (override.isAbsolute) override else keystorePropertiesFile.parentFile.resolve(storeFileOverride)
    }
    val value = File(keystoreProperties.getProperty(key))
    // Relative paths are resolved next to the properties file, so the
    // keystore and its properties can be moved together.
    return if (value.isAbsolute) value else keystorePropertiesFile.parentFile.resolve(value)
}

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "com.ni6hant.bihari_ludo"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.ni6hant.bihari_ludo"
        minSdk = 26
        targetSdk = 36
        versionCode = providers.gradleProperty("bihari.versionCode").get().toInt()
        versionName = providers.gradleProperty("bihari.versionName").get()

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables.useSupportLibrary = true
    }

    signingConfigs {
        // Reuse a "release" config the reusable signing.init.gradle may have
        // created already (built_version.bat passes it via --init-script).
        if (keystorePropertiesFile.isFile && findByName("release") == null) {
            create("release") {
                storeFile = signingFile("storeFile")
                storePassword = keystoreProperties.getProperty("storePassword")
                keyAlias = keystoreProperties.getProperty("keyAlias")
                keyPassword = keystoreProperties.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            if (keystorePropertiesFile.isFile) {
                signingConfig = signingConfigs.getByName("release")
            }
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
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

// Offline cache has concurrent-futures-ktx 1.1.0; the newer test artifacts request
// 1.2.0. The API used by AndroidX Test is compatible, so pin the cached version.
configurations.configureEach {
    resolutionStrategy.force("androidx.concurrent:concurrent-futures-ktx:1.1.0")
}

dependencies {
    implementation(project(":engine"))

    val composeBom = platform("androidx.compose:compose-bom:2025.05.00")
    implementation(composeBom)
    androidTestImplementation(composeBom)

    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.1")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.1")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")

    implementation("com.google.code.gson:gson:2.10.1")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")

    androidTestImplementation("androidx.test:runner:1.7.0")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.7.0")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.10.2")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
    debugImplementation("androidx.compose.ui:ui-tooling")
}
