pluginManagement {
    repositories {
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "LiveIsland"
include(":app", ":core", ":paint", ":render", ":platform", ":oem")
// Desktop-only dev tool (Skiko). Nothing Android depends on it.
include(":tuner")
