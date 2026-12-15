import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
}

// Test login details are read from local.properties (never pushed to GitHub)
val localProps = Properties().apply {
    val f = rootProject.file("local.properties")
    if (f.exists()) f.inputStream().use { load(it) }
}

android {
    namespace = "com.example.kaching"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "com.example.kaching"
        minSdk = 26
        targetSdk = 37
        versionCode = 1
        versionName = "1.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        testInstrumentationRunnerArguments["adminEmail"] = localProps.getProperty("test.admin.email", "")
        testInstrumentationRunnerArguments["adminPassword"] = localProps.getProperty("test.admin.password", "")
        testInstrumentationRunnerArguments["employeeEmail"] = localProps.getProperty("test.employee.email", "")
        testInstrumentationRunnerArguments["employeePassword"] = localProps.getProperty("test.employee.password", "")
    }

    buildTypes {
        release {
            optimization {
                enable = false
            }
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }

    // Turns off phone animations while the tests run
    testOptions {
        animationsDisabled = true
    }
}

dependencies {
    implementation(libs.activity.ktx)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Barcode scanner (ZXing)
    implementation("com.journeyapps:zxing-android-embedded:4.3.0")

    // NEW: explicit AndroidX Core (provides androidx.core.content.FileProvider for camera photos)
    implementation("androidx.core:core:1.13.1")
}