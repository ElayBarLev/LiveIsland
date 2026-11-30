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

// A tiny CLI source set (not shipped in the library) for :core tools.
val cli: SourceSet = sourceSets.create("cli") {
    compileClasspath += sourceSets.main.get().output + configurations.runtimeClasspath.get()
    runtimeClasspath += output + compileClasspath
}

// ./gradlew :core:genomeStats -Pfrom=0 -Pcount=10000
tasks.register<JavaExec>("genomeStats") {
    group = "liveisland"
    description = "Prints min/max/mean of every genome parameter and palette frequencies over a seed range."
    classpath = cli.runtimeClasspath
    mainClass.set("dev.elay.liveisland.core.cli.GenomeStatsKt")
    args(
        providers.gradleProperty("from").getOrElse("0"),
        providers.gradleProperty("count").getOrElse("10000"),
    )
}
