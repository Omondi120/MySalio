import java.util.Properties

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
        versionCode = 46
        versionName = "0.5.1"

        // Password reset codes as notifications (Firebase Cloud Messaging). The values come from the Firebase project
        // (Project settings > Your apps > Android). Left out, the build has no notifications; recovery codes still work.
        for ((field, prop) in listOf("FCM_APP_ID" to "fcmAppId", "FCM_API_KEY" to "fcmApiKey", "FCM_PROJECT_ID" to "fcmProjectId", "FCM_SENDER_ID" to "fcmSenderId")) {
            val v = providers.gradleProperty(prop).orNull ?: System.getenv("MYSALIO_" + field) ?: ""
            buildConfigField("String", field, "\"$v\"")
        }
    }

    // Release signing: a keystore kept OUTSIDE this project, described by a properties file whose path is given with
    // -PsigningProps=<path> (or the MYSALIO_SIGNING env var). The file holds storeFile, storePassword, keyAlias,
    // keyPassword. Without it, release builds come out unsigned (fine for checking, not for installing).
    val signingProps = (providers.gradleProperty("signingProps").orNull ?: System.getenv("MYSALIO_SIGNING"))
        ?.let { file(it) }?.takeIf { it.exists() }
        ?.let { f -> Properties().apply { f.inputStream().use { load(it) } } }
    signingConfigs {
        if (signingProps != null) create("release") {
            storeFile = file(signingProps.getProperty("storeFile"))
            storePassword = signingProps.getProperty("storePassword")
            keyAlias = signingProps.getProperty("keyAlias")
            keyPassword = signingProps.getProperty("keyPassword")
        }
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
            // R8 removes unused code and resources: a smaller, faster app
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The live server, https only: -PapiRelease=https://<server>/api/ . Empty = cloud sync off in this build.
            val api = providers.gradleProperty("apiRelease").getOrElse("")
            require(api.isEmpty() || api.startsWith("https://")) { "apiRelease must be an https:// address" }
            buildConfigField("String", "API_BASE", "\"$api\"")
            signingConfigs.findByName("release")?.let { signingConfig = it }
        }
    }

    // The privacy policy and terms, shared with the web app, so they open offline (ui/Legal.kt)
    sourceSets["main"].assets.directories.add("../../web/public/legal")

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
    // Password reset codes as notifications
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-messaging")

    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20261213") // Android's org.json, for tests on the JVM
}
