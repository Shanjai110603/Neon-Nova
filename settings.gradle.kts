pluginManagement {
    repositories {
        maven { url = uri("$rootDir/repo") }
        google()
        mavenCentral()
        gradlePluginPortal()
    }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        maven { url = uri("$rootDir/repo") }
        google()
        mavenCentral()
    }
}

rootProject.name = "NextGenLauncher"

include(":launcher-platform-api")
include(":launcher-core")
include(":launcher-features")
include(":launcher-app")
