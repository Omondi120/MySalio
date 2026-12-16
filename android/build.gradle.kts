// AGP 9 compiles Kotlin itself ("built-in Kotlin"); the classpath entry pins the Kotlin version to the core's.
buildscript {
    repositories {
        google()
        mavenCentral()
    }
    dependencies {
        classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.4.0")
    }
}

plugins {
    id("com.android.application") version "9.5.0" apply false
    id("org.jetbrains.kotlin.plugin.compose") version "2.4.0" apply false
}

// Build output goes outside the project folder: the project lives in OneDrive, which would otherwise upload
// thousands of temporary build files and slow every build down.
allprojects {
    layout.buildDirectory.set(File(System.getProperty("user.home"), ".mysalio-build/android/$name"))
}
