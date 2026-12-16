// MySalio shared core: the budget maths every app uses (Android, iOS, web, and server-side checks).
// Pure Kotlin in commonMain with no dependencies, so it builds for every target below.
plugins {
    kotlin("multiplatform") version "2.4.0"
}

group = "app.mysalio"
version = "0.1.0"

// Build output outside the (OneDrive-synced) project folder
layout.buildDirectory.set(File(System.getProperty("user.home"), ".mysalio-build/core"))

kotlin {
    jvm {                       // Android apps and server-side tools use the JVM build
        compilerOptions { jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17) }
    }
    js { browser(); nodejs(); binaries.library() }  // the React web app
    iosArm64()                  // iPhone (needs a Mac to build)
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}
