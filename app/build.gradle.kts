import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
    id("com.google.devtools.ksp")
}

val adminPasswordHashProp: String = (project.findProperty("adminPasswordHash") as String?)
    ?: System.getenv("ADMIN_PASSWORD_HASH")
    ?: ""

val deviceHeartbeatUrlProp: String = (project.findProperty("deviceHeartbeatUrl") as String?)
    ?: System.getenv("DEVICE_HEARTBEAT_URL")
    ?: "https://script.google.com/macros/s/AKfycbzes-9R392MgdceAdZKHdhS_8wY-WU_XMOMUoXyRytswFeGmxaaPhsHBrt548nIbOpWBw/exec"

val keystorePassword: String? = System.getenv("KEYSTORE_PASSWORD")
val keyAliasEnv: String? = System.getenv("KEY_ALIAS")
val keyPasswordEnv: String? = System.getenv("KEY_PASSWORD")
val releaseKeystoreFile = file("release.jks")
val fixedDebugKeystoreFile = file("debug.keystore")

val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull()
val propVersionCode = (project.findProperty("versionCode") as String?)?.toIntOrNull()
val computedVersionCode = (propVersionCode ?: ((ciRunNumber ?: 1) + 1)).coerceAtLeast(2)
val computedVersionName = (project.findProperty("versionName") as String?)
    ?.takeIf { it.isNotBlank() }
    ?: "1.0.${computedVersionCode - 1}"

android {
    namespace = "com.pampatv.player"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.pampatv.player"
        minSdk = 28
        targetSdk = 35
        versionCode = computedVersionCode
        versionName = computedVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables {
            useSupportLibrary = true
        }

        // APK Universal compatible con TV Box ARM64, ARMv7, x86 y x86_64
        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86", "x86_64")
        }

        buildConfigField(
            "String",
            "ADMIN_PASSWORD_HASH",
            "\"${adminPasswordHashProp.replace("\"", "")}\""
        )
        buildConfigField(
            "String",
            "DEVICE_HEARTBEAT_URL",
            "\"${deviceHeartbeatUrlProp.replace("\"", "")}\""
        )
    }

    signingConfigs {
        getByName("debug") {
            if (fixedDebugKeystoreFile.exists()) {
                storeFile = fixedDebugKeystoreFile
                storeType = "PKCS12"
                storePassword = "android"
                keyAlias = "androiddebugkey"
                keyPassword = "android"
            }
        }
        if (releaseKeystoreFile.exists() && !keystorePassword.isNullOrBlank()) {
            create("release") {
                storeFile = releaseKeystoreFile
                storePassword = keystorePassword
                keyAlias = keyAliasEnv
                keyPassword = keyPasswordEnv
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            signingConfig = signingConfigs.findByName("release")
        }
        debug {
            applicationIdSuffix = ""
            isDebuggable = true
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
        buildConfig = true
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
        jniLibs {
            useLegacyPackaging = true
            pickFirsts += listOf(
                "lib/**/libc++_shared.so",
                "lib/**/libvlc.so",
                "lib/**/libvlcjni.so"
            )
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.activity:activity-compose:1.9.3")

    // Jetpack Compose + Material 3
    implementation(platform("androidx.compose:compose-bom:2024.12.01"))
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.ui:ui-graphics")
    implementation("androidx.compose.ui:ui-tooling-preview")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")

    // Android TV / Google TV (Leanback + DPAD)
    implementation("androidx.tv:tv-foundation:1.0.0-alpha11")
    implementation("androidx.tv:tv-material:1.0.0")

    // Navegación
    implementation("androidx.navigation:navigation-compose:2.8.5")

    // Motor principal: AndroidX Media3 / ExoPlayer (HLS, DASH, RTSP, OkHttp)
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-exoplayer-dash:1.5.1")
    implementation("androidx.media3:media3-exoplayer-rtsp:1.5.1")
    implementation("androidx.media3:media3-datasource-okhttp:1.5.1")
    implementation("androidx.media3:media3-ui:1.5.1")

    // Motor alternativo clásico: ExoPlayer 2.19.1 (alta compatibilidad TV Box y audio heredado)
    implementation("com.google.android.exoplayer:exoplayer-core:2.19.1")
    implementation("com.google.android.exoplayer:exoplayer-hls:2.19.1")
    implementation("com.google.android.exoplayer:exoplayer-dash:2.19.1")
    implementation("com.google.android.exoplayer:exoplayer-rtsp:2.19.1")
    implementation("com.google.android.exoplayer:exoplayer-ui:2.19.1")
    implementation("com.google.android.exoplayer:extension-okhttp:2.19.1")

    // Motor alternativo: LibVLC (MKV, AC3, EAC3, DTS, MPEG-2, HTTP/IP)
    implementation("org.videolan.android:libvlc-all:3.6.5")

    // Base de datos local Room (offline, sin dependencias Google Play Services)
    implementation("androidx.room:room-runtime:2.6.1")
    implementation("androidx.room:room-ktx:2.6.1")
    ksp("androidx.room:room-compiler:2.6.1")

    // Tareas periódicas de listas y EPG
    implementation("androidx.work:work-runtime-ktx:2.10.0")

    // Red y parsing
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.squareup.retrofit2:retrofit:2.11.0")
    implementation("com.squareup.retrofit2:converter-gson:2.11.0")
    implementation("com.google.code.gson:gson:2.11.0")

    // Carga de logos de canales
    implementation("io.coil-kt:coil-compose:2.7.0")

    // Corrutinas
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-core:1.9.0")
}
