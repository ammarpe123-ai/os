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
rootProject.name = "OS"
include(
    ":app",
    ":core:common",
    ":core:media-model",
    ":core:playback-api",
    ":core:library-api",
    ":platform:execution",
)
