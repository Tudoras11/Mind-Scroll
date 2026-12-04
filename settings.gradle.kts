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

rootProject.name = "Mind-Scroll"
include(
    ":app",
    ":core:model", ":core:srs", ":core:data", ":core:sync", ":core:designsystem",
    ":feature:feed", ":feature:quiz", ":feature:topics", ":feature:stats", ":feature:settings",
    ":tools:content-cli",
)
