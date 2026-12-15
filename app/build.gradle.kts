plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "com.path.player"
    compileSdk = libs.versions.compile.sdk.get().toInt()

    defaultConfig {
        applicationId = "com.path.player"
        minSdk = libs.versions.min.sdk.get().toInt()
        targetSdk = libs.versions.target.sdk.get().toInt()
        versionCode = libs.versions.app.version.code.get().toInt()
        versionName = libs.versions.app.version.name.get()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // Vosk ships native libraries for four ABIs. A phone APK only needs the
        // two ARM variants; keeping x86/mips out avoids ~20 MB of dead weight.
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    bundle {
        language {
            // The app ships Persian copy inline; do not strip it from language-split bundles.
            enableSplit = false
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.toVersion(libs.versions.java.get())
        targetCompatibility = JavaVersion.toVersion(libs.versions.java.get())
    }
    kotlinOptions { jvmTarget = libs.versions.java.get() }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(platform(libs.androidx.compose.bom))

    implementation(project(":core:common"))
    implementation(project(":core:library-api"))
    implementation(project(":core:playback-api"))
    implementation(project(":platform:execution"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.documentfile)
    implementation(libs.bundles.compose.ui)
    implementation(libs.bundles.media3.player)
    // Real on-device ASR runtime (Apache-2.0). Models are imported by the user.
    implementation(libs.vosk.android)

    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    // Use the real JSON implementation in local JVM tests instead of Android's mocked framework stub.
    testImplementation(libs.org.json)
    androidTestImplementation(libs.bundles.android.instrumentation.test)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
