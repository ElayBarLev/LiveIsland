import com.android.build.api.artifact.SingleArtifact

plugins {
    alias(libs.plugins.android.application)
}

fun env(name: String): String? = System.getenv(name)?.takeIf { it.isNotBlank() }
fun prop(name: String): String? = (findProperty(name) as String?)?.takeIf { it.isNotBlank() }

// versionCode = number of commits, so every local build of a newer commit is an upgrade.
// (The last Obtainium release was versionCode 3; this history already has more commits.)
val commitCount: Int = runCatching {
    providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
        .standardOutput.asText.get().trim().toInt()
}.getOrDefault(1)

// Release key: a local keystore outside the repo. Set these in ~/.gradle/gradle.properties
// (liveisland.keystore.file / .password / liveisland.key.alias / .password) or the KEYSTORE_* env vars.
// The old committed key (signing/liveisland.jks) is burned and no longer used.
val keystoreFile = env("KEYSTORE_FILE") ?: prop("liveisland.keystore.file")

android {
    namespace = "dev.elay.liveisland"
    compileSdk = 37

    defaultConfig {
        applicationId = "dev.elay.liveisland"
        minSdk = 33
        targetSdk = 37
        versionCode = commitCount
        versionName = "1.1.$commitCount"
    }

    signingConfigs {
        if (keystoreFile != null) {
            create("release") {
                storeFile = file(keystoreFile)
                storePassword = env("KEYSTORE_PASSWORD") ?: prop("liveisland.keystore.password")
                keyAlias = env("KEY_ALIAS") ?: prop("liveisland.key.alias")
                keyPassword = env("KEY_PASSWORD") ?: prop("liveisland.key.password")
            }
        }
    }

    buildTypes {
        debug {
            // Debug and release install side by side; each needs its own overlay / usage grants.
            applicationIdSuffix = ".debug"
        }
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

if (keystoreFile == null) {
    logger.warn("LiveIsland: no release keystore configured; assembleRelease will produce an unsigned APK.")
}

dependencies {
    implementation(project(":platform"))
    implementation(project(":render"))
    implementation(project(":oem"))
}

// Provable offline-ness: fail the build if anything (including a dependency) adds INTERNET.
abstract class NoInternetCheck : DefaultTask() {
    @get:InputFile
    abstract val manifest: RegularFileProperty

    @get:OutputFile
    abstract val marker: RegularFileProperty

    @TaskAction
    fun run() {
        val text = manifest.get().asFile.readText()
        if ("android.permission.INTERNET" in text) {
            throw GradleException("Merged manifest requests android.permission.INTERNET. LiveIsland must stay offline.")
        }
        marker.get().asFile.writeText("ok\n")
    }
}

androidComponents {
    onVariants { variant ->
        val cap = variant.name.replaceFirstChar { it.uppercase() }
        val check = tasks.register<NoInternetCheck>("check${cap}NoInternet") {
            manifest.set(variant.artifacts.get(SingleArtifact.MERGED_MANIFEST))
            marker.set(layout.buildDirectory.file("noInternet/${variant.name}.txt"))
        }
        tasks.matching { it.name == "assemble$cap" || it.name == "install$cap" }.configureEach { dependsOn(check) }
    }
}
