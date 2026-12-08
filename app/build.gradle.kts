import java.util.Properties
import java.util.Base64
import java.io.File

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

val localProps = Properties().apply {
    rootProject.file("local.properties").takeIf { it.exists() }?.inputStream()?.use(::load)
}

// Personal APK signing: secrets are supplied by Codespaces, never committed.
val puppyKey = System.getenv("PUPPY_POD_KEYSTORE_BASE64")
val puppyPassword = System.getenv("PUPPY_POD_KEYSTORE_PASSWORD")
val permanentSigning = !puppyKey.isNullOrBlank() && !puppyPassword.isNullOrBlank()
if (System.getenv("CODESPACES") == "true" || puppyKey != null || puppyPassword != null) {
    require(permanentSigning) {
        "Set PUPPY_POD_KEYSTORE_BASE64 and PUPPY_POD_KEYSTORE_PASSWORD in Codespaces secrets before building."
    }
}
val puppyKeyFile = if (permanentSigning) {
    File(System.getProperty("user.home"), ".android/puppy-pod-signing.p12").apply {
        parentFile.mkdirs()
        writeBytes(Base64.getMimeDecoder().decode(puppyKey!!))
        setReadable(false, false)
        setWritable(false, false)
        setReadable(true, true)
        setWritable(true, true)
    }
} else null

android {
    namespace = "com.openpod"
    compileSdk = 35

    signingConfigs {
        if (permanentSigning) {
            create("puppyPod") {
                storeFile = puppyKeyFile
                storeType = "PKCS12"
                storePassword = puppyPassword
                keyAlias = "puppy-pod"
                keyPassword = puppyPassword
            }
        }
        val keystorePath = localProps["KEYSTORE_PATH"] as? String
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = localProps["KEYSTORE_PASSWORD"] as String
                keyAlias = localProps["KEY_ALIAS"] as String
                keyPassword = localProps["KEY_PASSWORD"] as String
            }
        }
    }

    defaultConfig {
        applicationId = "com.openpod"
        minSdk = 26
        targetSdk = 35
        versionCode = 9
        versionName = "1.5"
    }

    buildTypes {
        debug {
            if (permanentSigning) {
                signingConfig = signingConfigs.getByName("puppyPod")
            }
        }
        release {
            signingConfig = signingConfigs.findByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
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

    kotlin {
        compilerOptions {
            jvmTarget = org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17
        }
    }

    buildFeatures {
        compose = true
    }
}

dependencies {
    val composeBom = platform(libs.compose.bom)
    implementation(composeBom)
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)

    implementation(libs.activity.compose)
    implementation(libs.navigation.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.lifecycle.runtime.compose)

    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.hilt.navigation.compose)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.media3.exoplayer)
    implementation(libs.media3.session)

    implementation(libs.okhttp)
    implementation(libs.coil.compose)

    testImplementation("junit:junit:4.13.2")
    testImplementation("net.sf.kxml:kxml2:2.3.0")
}
