plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("io.github.takahirom.roborazzi")
}

android {
    namespace = "com.adishura.caelus"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.adishura.caelus"
        minSdk = 26
        targetSdk = 35
        versionCode = 35
        versionName = "RC XXXIII Experimental"
        // 64-bit ARM only: the knowledge core (LiteRT-LM) needs it, and the panel has it.
        // Leaving out 32-bit ARM and x86 keeps the APK small.
        ndk { abiFilters += listOf("arm64-v8a") }
        // English only: leave out the other languages' text that the AndroidX libraries bring in.
        resourceConfigurations += listOf("en")
    }

    signingConfigs {
        // Release key comes from GitHub Actions secrets, never from the repository.
        val ks = System.getenv("KEYSTORE_FILE")
        if (ks != null && file(ks).exists()) {
            create("release") {
                storeFile = file(ks)
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS")
                keyPassword = System.getenv("KEY_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.findByName("release") ?: signingConfigs.getByName("debug")
        }
    }

    packaging {
        // Compress native libraries inside the APK: a smaller download for the panel.
        jniLibs { useLegacyPackaging = true }
        // Build metadata that nothing reads at run time.
        resources.excludes += listOf(
            "/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "/META-INF/*.kotlin_module",
            "DebugProbesKt.bin", "kotlin-tooling-metadata.json", "/META-INF/androidx/**",
        )
    }

    // Leave out the dependency list Google Play uses; this app is sideloaded.
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true }
    // Shared with Evie (the phone app in evie/): the design and the Wi-Fi link to the phone.
    sourceSets["main"].java.srcDir("../shared/src")
    // Jenny's voice model and the sherpa-onnx engine (downloaded by tools/fetch_models.sh).
    sourceSets["main"].assets.srcDir("../shared/assets")
    sourceSets["main"].jniLibs.srcDir("../shared/jniLibs")

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Robolectric downloads its Android runtime while testing; use the same mirror.
        unitTests.all { it.systemProperty("robolectric.dependency.repo.url", "https://maven-central.storage-download.googleapis.com/maven2/") }
    }

    lint {
        abortOnError = true
        checkReleaseBuilds = true
        warningsAsErrors = false
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
        // No run-time null checks on parameters, calls and receivers: Kotlin already guarantees them
        // inside the app, and R8 would only have to strip them again (see proguard-rules.pro).
        freeCompilerArgs.addAll("-Xno-param-assertions", "-Xno-call-assertions", "-Xno-receiver-assertions")
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material:material-icons-core")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("com.alphacephei:vosk-android:0.3.47@aar")
    implementation("net.java.dev.jna:jna:5.13.0@aar")
    // Knowledge core: Google LiteRT-LM runs the offline language model (64-bit ARM only).
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.16.1")
    // LiteRT-LM is compiled against coroutines 1.11 (calls SendChannel.close$default when an answer
    // finishes); with 1.9 that call fails on its worker thread and closes the app.
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.11.0")
    testImplementation("junit:junit:4.13.2")
    // Screenshot tests: render screens to PNG on the build machine.
    testImplementation("org.robolectric:robolectric:4.14.1")
    testImplementation("io.github.takahirom.roborazzi:roborazzi:1.39.0")
    testImplementation("io.github.takahirom.roborazzi:roborazzi-compose:1.39.0")
    testImplementation("androidx.compose.ui:ui-test-junit4")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
