import java.util.Base64

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "uz.alijonov.joystick.tv"
    compileSdk = 35

    defaultConfig {
        applicationId = "uz.alijonov.joystick.tv"
        minSdk = 28
        targetSdk = 35
        versionCode = 2
        versionName = "1.1.0"
    }

    val keystorePath = System.getenv("KEYSTORE_PATH")
    val keystorePassword = System.getenv("KEYSTORE_PASSWORD")
    val keyAliasEnv = System.getenv("KEY_ALIAS")
    val keyPasswordEnv = System.getenv("KEY_PASSWORD")
    val hasSigningEnv = !keystorePath.isNullOrBlank() &&
        !keystorePassword.isNullOrBlank() &&
        !keyAliasEnv.isNullOrBlank() &&
        !keyPasswordEnv.isNullOrBlank() &&
        file(keystorePath).exists()

    signingConfigs {
        if (hasSigningEnv) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = keystorePassword
                keyAlias = keyAliasEnv
                keyPassword = keyPasswordEnv
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
            if (hasSigningEnv) {
                signingConfig = signingConfigs.getByName("release")
            }
        }
        debug {
            isMinifyEnabled = false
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

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

val generateAmoledTvIcons by tasks.registering {
    val iconB64 = rootProject.file("gradle/icons/ic_launcher_art.webp.b64")
    val bannerB64 = rootProject.file("gradle/icons/tv_banner_art.webp.b64")
    val outIcon = file("src/main/res/drawable-nodpi/ic_launcher_art.webp")
    val outBanner = file("src/main/res/drawable-nodpi/tv_banner_art.webp")
    inputs.files(iconB64, bannerB64)
    outputs.files(outIcon, outBanner)
    doLast {
        outIcon.parentFile.mkdirs()
        val decoder = Base64.getDecoder()
        outIcon.writeBytes(decoder.decode(iconB64.readText().replace(Regex("\\s+"), "")))
        outBanner.writeBytes(decoder.decode(bannerB64.readText().replace(Regex("\\s+"), "")))
    }
}

tasks.matching { it.name == "preBuild" }.configureEach {
    dependsOn(generateAmoledTvIcons)
}

dependencies {
    implementation(project(":shared"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.tv.foundation)
    implementation(libs.androidx.tv.material)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
