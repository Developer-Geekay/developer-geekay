plugins { id("com.android.application") }

val platformKey = rootProject.file("keys/platform.p12") // made by scripts/fetch-deps.sh

android {
    namespace = "dev.focusos.agent"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.focusos.agent"
        minSdk = 36
        targetSdk = 37
        versionCode = 1
        versionName = "0.0-spike"
        ndk { abiFilters += listOf("x86_64", "arm64-v8a") }
    }

    signingConfigs {
        if (platformKey.exists()) create("platform") {
            storeFile = platformKey
            storePassword = "android" // the public AOSP test key; not a secret
            keyAlias = "platform"
            keyPassword = "android"
        }
    }
    buildTypes {
        debug {
            signingConfigs.findByName("platform")?.let { signingConfig = it }
        }
    }

    // The device spike runs the same command set as the host evaluation.
    sourceSets["main"].assets.directories.add("../eval")

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("com.google.ai.edge.litertlm:litertlm-android:0.21.0")
    implementation(files("libs/sherpa-onnx.aar"))
}
