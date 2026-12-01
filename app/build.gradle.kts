import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.google.services)
}

val localConfig = Properties().apply {
    val file = rootProject.file("local.properties")
    if (file.exists()) file.inputStream().use { load(it) }
}

val roadGuardApiUrl = localConfig.getProperty("ROADGUARD_API_URL", "https://3.144.93.145/api/v1/roadguard/")
require(roadGuardApiUrl.startsWith("https://") && roadGuardApiUrl.endsWith("/")) {
    "ROADGUARD_API_URL debe usar HTTPS y terminar en /"
}

android {
    namespace = "io.github.kenner23016.roadguard"
    compileSdk {
        version = release(37)
    }

    defaultConfig {
        applicationId = "io.github.kenner23016.roadguard"
        minSdk = 30
        targetSdk = 37
        versionCode = 5
        versionName = "1.1.3"
        buildConfigField("String", "ROADGUARD_API_URL", "\"$roadGuardApiUrl\"")

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildFeatures {
        resValues = true
        buildConfig = true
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
}

dependencies {
    implementation("com.squareup.retrofit2:retrofit:3.0.0")
    implementation("com.squareup.retrofit2:converter-gson:3.0.0")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    implementation("org.maplibre.gl:android-sdk:13.8.0")
    implementation(platform(libs.firebase.bom))
    implementation(libs.firebase.auth)
    implementation(libs.firebase.firestore)
    implementation(libs.work.runtime)
    implementation(libs.room.runtime)
    annotationProcessor(libs.room.compiler)
    implementation(libs.appcompat)
    implementation(libs.constraintlayout)
    implementation(libs.material)
    testImplementation(libs.junit)
    androidTestImplementation(libs.espresso.core)
    androidTestImplementation(libs.ext.junit)
}