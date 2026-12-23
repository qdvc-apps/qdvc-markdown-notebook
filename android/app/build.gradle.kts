plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

android {
    namespace = "qdvc.markdownnotebook.android.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "qdvc.markdownnotebook.android.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
        // What scripts/build-app.sh installs by default. Release code, not
        // debuggable, so GrapheneOS compiles it ahead of time. A debuggable build
        // gets no ahead-of-time code, and GrapheneOS has no JIT, so a debug build
        // runs interpreted there (Cursed Knowledge: "On GrapheneOS, debug builds
        // run interpreted"). Signed with this computer's automatic debug key, so it
        // installs over a debug build and keeps the app's data. For your own
        // phones only.
        create("personal") {
            initWith(getByName("release"))
            // Not shrunk: only being non-debuggable matters here, and R8 brings its
            // own risks (keep rules, unreadable crash logs).
            isMinifyEnabled = false
            isShrinkResources = false
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    // No kotlinOptions block: it belonged to the kotlin-android plugin, which
    // AGP 9 replaces. Kotlin's jvmTarget now follows targetCompatibility (17).
    buildFeatures {
        compose = true
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.06.00")
    implementation(composeBom)

    implementation("androidx.core:core-ktx:1.13.1")
    implementation("androidx.activity:activity-compose:1.9.1")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.4")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.4")

    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.compose.foundation:foundation")

    implementation("androidx.datastore:datastore-preferences:1.1.1")
    implementation("androidx.documentfile:documentfile:1.0.1")

    // Room 2.7 is the first Room with KSP2 support, which KSP 2.3.x runs. From 2.7,
    // room-ktx is an empty artifact merged into room-runtime, and Room's KSP
    // processor generates Kotlin rather than Java by default.
    val roomVersion = "2.8.5"
    implementation("androidx.room:room-runtime:$roomVersion")
    ksp("androidx.room:room-compiler:$roomVersion")

    debugImplementation("androidx.compose.ui:ui-tooling")
}
