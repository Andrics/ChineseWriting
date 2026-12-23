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
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
    }
}

rootProject.name = "ChineseWriting"

include(":core")
include(":languages:chinese")

// The Android module needs the Android SDK and Google's Maven repository. Pass -PjvmOnly to work on
// the pure Kotlin modules on a machine that has neither.
if (!providers.gradleProperty("jvmOnly").isPresent) {
    include(":app")
}
