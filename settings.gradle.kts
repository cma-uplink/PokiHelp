pluginManagement {
    repositories { google(); mavenCentral(); gradlePluginPortal() }
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories { google(); mavenCentral() }
}
rootProject.name = "PokiHelp"
include(":app")
// Build-time only: generates the app's baseline profile on a device (see baselineprofile/README.md). Never part of the APK.
include(":baselineprofile")
