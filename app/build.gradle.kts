plugins {
    id("com.android.application")
}

// versionCode comes from the CI run number so every release is an upgrade.
fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }

val ciRun = (System.getenv("GITHUB_RUN_NUMBER") ?: "1").toInt()

android {
    namespace = "dev.elay.liveisland"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.elay.liveisland"
        minSdk = 26
        targetSdk = 37
        versionCode = ciRun
        versionName = "1.0.$ciRun"
    }

    signingConfigs {
        // Stable key so Obtainium updates install over each other. It is committed on
        // purpose (throwaway test app). Override with KEYSTORE_* env vars for a private key.
        create("release") {
            storeFile = file(env("KEYSTORE_FILE") ?: "../signing/liveisland.jks")
            storePassword = env("KEYSTORE_PASSWORD") ?: "liveisland"
            keyAlias = env("KEY_ALIAS") ?: "liveisland"
            keyPassword = env("KEY_PASSWORD") ?: "liveisland"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation("androidx.core:core:1.19.1")
}
