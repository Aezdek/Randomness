pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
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

rootProject.name = "LockIn"

include(
    ":app",
    ":core:model",
    ":core:data",
    ":core:designsystem",
    ":feature:today",
    ":feature:plan",
    ":feature:todo",
    ":feature:topics",
    ":feature:sync",
)
