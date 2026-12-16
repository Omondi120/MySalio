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
    js {                        // the React web app (see Web.kt and the exportWeb task below)
        browser { testTask { enabled = false } }
        useEsModules()
        generateTypeScriptDefinitions()
        binaries.library()
    }
    iosArm64()                  // iPhone (needs a Mac to build)
    iosSimulatorArm64()

    sourceSets {
        commonTest.dependencies {
            implementation(kotlin("test"))
        }
    }
}

// Copies the core's JavaScript build into the web app, which commits it, so the web app builds without Java.
// Run after changing the core: gradlew -p ../core exportWeb (see web/README.md).
tasks.register<Sync>("exportWeb") {
    description = "Copies the core's JavaScript build into web/src/core."
    from(tasks.named("compileProductionLibraryKotlinJs"))
    include("*.mjs", "*.d.mts")
    // No source maps: they hold this computer's folder paths, and the web app debugs its own TypeScript, not these
    filter { line: String -> if (line.startsWith("//# sourceMappingURL=")) "" else line }
    into(layout.projectDirectory.dir("../web/src/core"))
}
