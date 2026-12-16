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

rootProject.name = "MySalio"
include(":app")

// The shared budget maths (Kotlin Multiplatform), used as app.mysalio:mysalio-core
includeBuild("../core")
