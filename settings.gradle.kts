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

rootProject.name = "ViviBrowser"

include(
    ":app",
    ":core-design",
    ":core-data",
    ":core-web",
    ":core-inject",
    ":core-rules",
    ":core-adblock",
    ":core-download",
    ":feature-browser",
    ":feature-reader",
    ":feature-player",
)