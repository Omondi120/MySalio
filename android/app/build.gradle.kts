plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

android {
    namespace = "app.mysalio.android"
    compileSdk = 37

    defaultConfig {
        applicationId = "app.mysalio"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "0.1.0"
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            // The Laravel backend on this PC ("php artisan serve"), as the Android emulator sees it.
            // A build for a real phone passes this PC's Wi-Fi address instead: -Papi=http://<address>:8000/api/
            // (tools/build-phone.ps1 does that).
            val api = providers.gradleProperty("api").getOrElse("http://10.0.2.2:8000/api/")
            buildConfigField("String", "API_BASE", "\"$api\"")
        }
        release {
            isMinifyEnabled = false
            // Set to the live server's address before the first release
            buildConfigField("String", "API_BASE", "\"\"")
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    // SyncE2ETest talks to a real backend; it only runs with -Pe2e=<backend address> (see tools/sync-e2e.ps1)
    testOptions.unitTests.all { test ->
        test.systemProperty("mysalio.e2e", providers.gradleProperty("e2e").getOrElse(""))
    }
}

dependencies {
    implementation("app.mysalio:mysalio-core")

    implementation(platform("androidx.compose:compose-bom:2026.08.00"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.foundation:foundation")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.activity:activity-compose:1.13.0")
    debugImplementation("androidx.compose.ui:ui-tooling")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303") // Android's org.json, for tests on the JVM
}
