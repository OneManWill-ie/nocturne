plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.detekt)
    alias(libs.plugins.ktlint)
}

android {
    namespace = "dev.nocturne.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "dev.nocturne.player"
        minSdk = 26
        targetSdk = 35
        versionCode = 50
        versionName = "0.7.41"
    }

    buildTypes {
        release {
            // The build that goes on the phone: optimised, and signed with the debug key so it
            // installs over earlier builds without losing the library. Debug builds run Compose
            // interpreted and lag badly with a large queue.
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
            signingConfig = signingConfigs.getByName("debug")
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
}

detekt {
    buildUponDefaultConfig = true
    config.setFrom("$projectDir/detekt.yml")
    // Test sources are expected-value style; detekt covers production code only.
    source.setFrom("src/main/kotlin")
}

dependencies {
    implementation(project(":core:library"))
    implementation(project(":core:playback"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.media3.session)
    implementation(libs.media3.common)
    debugImplementation(libs.androidx.compose.ui.tooling)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
