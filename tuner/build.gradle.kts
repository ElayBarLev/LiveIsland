// Desktop creature tuner (dev only): the shared :paint painter over Skiko in a Swing window, plus a headless
// snapshot mode. Nothing Android depends on this module. Run: ./gradlew :tuner:run
plugins {
    alias(libs.plugins.kotlin.jvm)
    application
}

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
    implementation(project(":paint"))
    implementation(libs.skiko.awt)
    runtimeOnly(libs.skiko.awt.runtime.linux.x64)
    testImplementation(kotlin("test"))
}

application {
    mainClass.set("dev.elay.liveisland.tuner.TunerKt")
}

tasks.named<JavaExec>("run") {
    // Relative paths (e.g. --snapshot out.png) resolve against the repo root, not tuner/.
    workingDir = rootDir
    // Shader hot reload watches the source file, not the copy on the classpath.
    systemProperty(
        "liveisland.shader",
        rootDir.resolve("paint/src/main/resources/dev/elay/liveisland/paint/creature.agsl").absolutePath,
    )
}

tasks.test {
    useJUnitPlatform()
}
