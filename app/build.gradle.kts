plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android") version "2.0.21"
    id("org.jetbrains.kotlin.plugin.compose") version "2.0.21" // Compose Compiler plugin
    id("kotlin-kapt") // KAPT (no version here; Kotlin plugin manages the version)
}

android {
    namespace = "com.example.jetlagresetv3"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.example.jetlagresetv3"
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.3"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

// Kapt config
kapt {
    correctErrorTypes = true
}

val roomVersion = "2.5.2"
val coroutinesVersion = "1.7.3"
val threetenVersion = "1.4.4"
val gsonVersion = "2.10.1"
val okhttpVersion = "4.11.0"
val placesVersion = "3.5.0" // optional: Google Places SDK for Android

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.6.2")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.compose.ui:ui:1.5.3")
    implementation("androidx.compose.ui:ui-tooling-preview:1.5.3")
    implementation("androidx.compose.material3:material3:1.1.2")

    // JSON parsing
    implementation("com.google.code.gson:gson:2.10.1")

    // Compose tooling (debug)
    debugImplementation("androidx.compose.ui:ui-tooling:1.5.3")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.5.3")

    // ThreeTenABP backport for java.time APIs on lower API levels (you already use this)
    implementation("com.jakewharton.threetenabp:threetenabp:$threetenVersion")

    // Coroutines (Kotlin concurrency)
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:$coroutinesVersion")

    // Gson for JSON serialization of Trip objects in Room
    implementation("com.google.code.gson:gson:$gsonVersion")

    // OkHttp (useful for Time Zone API / small network calls)
    implementation("com.squareup.okhttp3:okhttp:$okhttpVersion")

    // ROOM (persistence)
    implementation("androidx.room:room-runtime:$roomVersion")
    implementation("androidx.room:room-ktx:$roomVersion")
    kapt("androidx.room:room-compiler:$roomVersion")

    // Optional: Google Places SDK (autocomplete). Add only if you plan to enable Places now.
    // If you won't use Places yet, you can remove this dependency to avoid extra APK size.
    implementation("com.google.android.libraries.places:places:$placesVersion")

    // Testing
    testImplementation("junit:junit:4.13.2")
    androidTestImplementation("androidx.test.ext:junit:1.1.5")
    androidTestImplementation("androidx.test.espresso:espresso-core:3.5.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.5.3")
}