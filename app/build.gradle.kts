plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.ace.westconnect"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.ace.westconnect2"
        minSdk = 26
        targetSdk = 35
        versionCode = 40
        versionName = "2.0"
    }

    signingConfigs {
        create("fixed") {
            storeFile = rootProject.file("westconnect2.p12")
            storePassword = "westconnect"
            keyAlias = "westconnect"
            keyPassword = "westconnect"
            enableV1Signing = true
            enableV2Signing = true
        }
        create("upload") {
            storeFile = rootProject.file("westconnect-upload.p12")
            storePassword = "westconnect"
            keyAlias = "westconnect-upload"
            keyPassword = "westconnect"
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        debug {
            signingConfig = signingConfigs.getByName("fixed")
        }
        release {
            signingConfig = signingConfigs.getByName("upload")
        }
    }

    bundle {
    }

    buildFeatures {
        compose = true
    }

    composeOptions {
        kotlinCompilerExtensionVersion = "1.5.14"
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(platform("androidx.compose:compose-bom:2024.09.03"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.2")
    implementation("androidx.core:core-ktx:1.13.1")
}
