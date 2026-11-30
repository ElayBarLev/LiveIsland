// Pure Kotlin/JVM: no Android imports allowed here, so its tests run on the PC in seconds.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

// Built with the JDK running Gradle (21); emits Java 17 bytecode like the Android modules.
java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    testImplementation(kotlin("test"))
}

tasks.test {
    useJUnitPlatform()
}
