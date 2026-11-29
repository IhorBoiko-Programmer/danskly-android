import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kover)
    alias(libs.plugins.roborazzi)
}

// Optional local settings (never committed): ai.serverUrl, release signing.
val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}
fun setting(name: String, env: String): String? =
    localProps.getProperty(name) ?: System.getenv(env)?.takeIf { it.isNotBlank() }

// APKs shared outside Google Play update themselves; Play builds leave updates to Play.
val selfUpdate = setting("app.selfUpdate", "DANSKLY_SELF_UPDATE") == "true"

android {
    namespace = "app.danskly"
    // AndroidX 2026.11 libraries need the Android 17 (37.1) SDK to compile against.
    // The app still targets API 36, which is what Google Play requires.
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "app.danskly"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        versionName = "1.1.0"
        // Address of the Danskly AI server (see danskly-server). Can also be changed in the app settings.
        buildConfigField("String", "AI_SERVER_URL", "\"${setting("ai.serverUrl", "DANSKLY_AI_URL") ?: ""}\"")
        // APKs shared outside Google Play tell the learner about a newer build; Play builds leave updates to Play.
        buildConfigField("boolean", "SELF_UPDATE", selfUpdate.toString())
        // The text recognizer for "Слова з фото" ships native code; phones are ARM, so leave out the x86 copies.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    signingConfigs {
        val keystore = setting("release.keystore", "RELEASE_KEYSTORE_PATH")
        if (keystore != null) {
            create("release") {
                storeFile = file(keystore)
                storePassword = setting("release.storePassword", "RELEASE_STORE_PASSWORD")
                keyAlias = setting("release.keyAlias", "RELEASE_KEY_ALIAS")
                keyPassword = setting("release.keyPassword", "RELEASE_KEY_PASSWORD")
            }
        }
    }

    if (selfUpdate) {
        // Adds the install permission only to self-updating builds (see src/selfUpdate/AndroidManifest.xml).
        sourceSets.getByName("release").manifest.srcFile("src/selfUpdate/AndroidManifest.xml")
        sourceSets.getByName("debug").manifest.srcFile("src/selfUpdate/AndroidManifest.xml")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Without an upload key the release build is signed with the debug key, so it can still be installed for testing.
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    testOptions {
        unitTests {
            isIncludeAndroidResources = true
            all {
                it.maxHeapSize = "3g"
                it.systemProperty("robolectric.pixelCopyRenderMode", "hardware")
                it.testLogging {
                    events("failed")
                    exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
                    showStackTraces = true
                }
            }
        }
    }

    packaging {
        resources.excludes += "/META-INF/{AL2.0,LGPL2.1}"
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.coroutines.android)
    implementation(libs.okhttp)
    // Reads text from photos on the phone (the "Слова з фото" screen). The model is built in, so it works offline at once.
    implementation(libs.mlkit.text)
    debugImplementation(libs.compose.ui.tooling)
    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.compose.ui.test.junit4)
    testImplementation(libs.coroutines.test)
    testImplementation(libs.okhttp.mockwebserver)
    testImplementation(libs.roborazzi)
    testImplementation(libs.roborazzi.compose)
    testImplementation(libs.roborazzi.junit.rule)
}

roborazzi {
    outputDir.set(layout.projectDirectory.dir("screenshots"))
}

// 100% line coverage is enforced on the debug unit tests (./gradlew koverVerifyDebug).
// Only code that is generated by tools or exists purely for Android Studio previews is excluded.
kover {
    reports {
        filters {
            excludes {
                classes(
                    "app.danskly.BuildConfig",
                    "*ComposableSingletons*",
                    "*_Previews*",
                )
                annotatedBy("androidx.compose.ui.tooling.preview.Preview")
            }
        }
        verify {
            rule {
                minBound(100)
            }
        }
    }
}
