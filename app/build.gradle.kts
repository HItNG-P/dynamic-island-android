import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

// Your own release key (NOT the shared debug key, which Play Protect distrusts).
// keystore.properties + the .jks file are git-ignored: back them up, you need the same key for every update.
val keystoreProps = Properties().apply {
    val f = rootProject.file("keystore.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.ajit.dynamicisland"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ajit.dynamicisland"
        minSdk = 31          // Android 12+ (Poco M8 ships with Android 15 / HyperOS)
        targetSdk = 35
        versionCode = 28
        versionName = "3.0.0"
        // Official modules are built into this APK. Their native runtimes (LiteRT-LM, Moonshine,
        // ONNX Runtime) ship arm64-v8a only, matching what the module apps supported.
        ndk { abiFilters += listOf("arm64-v8a") }
    }
    // Native libraries are compressed in the APK (smaller download; Android extracts on install).
    // Moonshine Voice (Meeting Notes) and ONNX Runtime (Speech Pack) both ship libonnxruntime.so;
    // they are pinned to the same version (1.23.2), so picking either copy is safe.
    packaging {
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += listOf("**/libonnxruntime.so")
        }
    }

    signingConfigs {
        create("release") {
            if (keystoreProps.isNotEmpty()) {
                storeFile = rootProject.file(keystoreProps.getProperty("storeFile"))
                storePassword = keystoreProps.getProperty("storePassword")
                keyAlias = keystoreProps.getProperty("keyAlias")
                keyPassword = keystoreProps.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (keystoreProps.isNotEmpty()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
    }
    // Screenshot tests (Robolectric + Roborazzi) render real screens on the JVM, no emulator needed.
    // ./gradlew :app:testDebugUnitTest -Pscreenshots=record   → writes docs/screenshots/app/*.png
    // ./gradlew :app:testDebugUnitTest -Pscreenshots=verify   → fails if a screen changed but its picture wasn't updated
    testOptions {
        unitTests.isIncludeAndroidResources = true
        unitTests.all { t ->
            t.systemProperty("screenshots.dir", rootProject.file("docs/screenshots/app").absolutePath)
            when (project.findProperty("screenshots")) {
                "record" -> t.systemProperty("roborazzi.test.record", "true")
                "verify" -> t.systemProperty("roborazzi.test.verify", "true")
                else -> t.exclude("**/ScreenshotTest*")
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(project(":module-sdk"))
    // Built-in official modules (source-level integration: libraries compiled into this APK, each
    // running in its own private process; see docs/plans/single-apk-integration.md).
    implementation(project(":modules:ai"))
    implementation(project(":modules:automation"))
    implementation(project(":modules:calendar"))
    implementation(project(":modules:scanner"))
    implementation(project(":modules:screen"))
    implementation(project(":modules:speech"))
    implementation(project(":modules:updater"))
    implementation(project(":modules:voice"))
    implementation(project(":modules:weather"))
    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.8.1")
    implementation("androidx.recyclerview:recyclerview:1.3.2")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.6")
    // Cast / media route discovery and the system route picker (F4).
    implementation("androidx.mediarouter:mediarouter:1.7.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20260719")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
