plugins {
    id("com.android.library")
    id("org.jetbrains.kotlin.android")
}

// Built into the main app as a library (single APK). The service components still run in their
// own process (:ai) so the native runtime can be restarted without killing the island.
android {
    namespace = "com.ajit.dynamicisland.module.ai"
    compileSdk = 35
    defaultConfig {
        minSdk = 31
        // LiteRT-LM ships native code for several ABIs; 64-bit ARM covers practically every Android 12+ phone.
        ndk { abiFilters += listOf("arm64-v8a") }
    }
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
    implementation(project(":modules:nano"))
    // On-device LLM runtime (Apache 2.0): https://github.com/google-ai-edge/LiteRT-LM
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.18.1")
    implementation("androidx.appcompat:appcompat:1.7.0")
    implementation("com.google.android.material:material:1.12.0")
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.17")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.77.0")
    testImplementation("androidx.test:core-ktx:1.6.1")
    testImplementation("androidx.test.ext:junit:1.2.1")
}

kotlin {
    compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
}
