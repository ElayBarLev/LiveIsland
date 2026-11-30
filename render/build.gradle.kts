plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "dev.elay.liveisland.render"
    compileSdk = 37

    defaultConfig {
        minSdk = 33
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":paint"))
}
