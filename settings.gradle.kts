pluginManagement {
    repositories {
        google()
        // Google-hosted Maven Central mirror reduces CI failures from Maven Central rate limits.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        // Prefer the mirror for Maven Central artifacts, including Android Lint's dependencies.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2/") }
        mavenCentral()
        maven { url = uri("https://maven.mozilla.org/maven2/") }
        maven { url = uri("https://jitpack.io") }
    }
}
rootProject.name = "9tail"
include(":app")


// Pinned upstream Velune InnerTube source is included as a separate module.
include(":velune-innertube")
project(":velune-innertube").projectDir = file("modules/velune-innertube")
