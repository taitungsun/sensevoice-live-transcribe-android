plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val ksFile: String? = System.getenv("SV_KS_FILE")

android {
    namespace = "io.github.taitungsun.livetranscribe"
    compileSdk = 36

    defaultConfig {
        applicationId = "io.github.taitungsun.livetranscribe"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.2.1"
        ndk { abiFilters += "arm64-v8a" }
    }
    buildFeatures { buildConfig = true }

    // Trial builds use this PC's debug key; a published build needs SV_KS_FILE, SV_KS_PASS and SV_KEY_PASS.
    signingConfigs {
        if (ksFile != null) create("release") {
            storeFile = file(ksFile)
            storePassword = System.getenv("SV_KS_PASS")
            keyAlias = System.getenv("SV_KEY_ALIAS") ?: "sensevoice"
            keyPassword = System.getenv("SV_KEY_PASS")
        }
    }
    buildTypes {
        debug { applicationIdSuffix = ".test" }   // installs beside the published app
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = signingConfigs.getByName(if (ksFile != null) "release" else "debug")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    lint { abortOnError = false }

    packaging {
        jniLibs {
            useLegacyPackaging = true   // compressed: a much smaller download
            excludes += listOf("**/libsherpa-onnx-c-api.so", "**/libsherpa-onnx-cxx-api.so")
        }
    }
    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all {
            it.maxParallelForks = 3
            it.jvmArgs("-Djava.library.path=${rootDir}/tools/win-jni", "-Xmx2g")
            it.environment("PATH", "${rootDir}/tools/win-jni;" + System.getenv("PATH"))
            it.testLogging { events("passed", "failed", "skipped"); showStandardStreams = true
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }
        }
    }
}

dependencies {
    implementation(files("libs/sherpa-onnx-1.13.8.aar"))
    testImplementation("junit:junit:4.13.2")
}
