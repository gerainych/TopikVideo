import org.jetbrains.kotlin.gradle.dsl.JvmTarget

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

android {
    namespace = "com.topikvideo.app"
    compileSdk = 36

    defaultConfig {
        applicationId = "com.topikvideo.app"
        minSdk = 24
        targetSdk = 36
        versionCode = 29
        versionName = "1.4.0"

        buildConfigField(
            "String",
            "BUILD_DATE",
            "\"30.12.2026\"",
        )

        // Канал сборки: false — Beta, true — Stable.
        buildConfigField("boolean", "IS_STABLE", "true")

        // SHA-256 отпечаток сертификата релизной подписи (anti-tamper).
        // При несовпадении подписи установленного пакета приложение завершает работу.
        buildConfigField(
            "String",
            "RELEASE_CERT_SHA256",
            "\"05126e5cfe5910077b09dc9a67608090f286641ce379f3ce39a153504e31c7ef\"",
        )

        buildConfigField(
            "String",
            "TMDB_API_KEY",
            "\"61f67251591b1b19963b25917d76ed77\"",
        )

        // Репозиторий для проверки обновлений (GitHub Releases API).
        // Пустая строка или неверный формат — приложение покажет «репозиторий не настроен».
        buildConfigField(
            "String",
            "UPDATE_REPO_URL",
            "\"https://github.com/Gerainych/TopikVideo\"",
        )

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    signingConfigs {
        create("release") {
            // Постоянный релизный ключ (не коммитится, см. .gitignore).
            storeFile = rootProject.file("keystore/topikvideo_release.jks")
            storePassword = "TopikVideo2026Secure"
            keyAlias = "topikvideo"
            keyPassword = "TopikVideo2026Secure"
            // v1+v2: v2 — основная проверка, v1 — совместимость с Android 7/8
            // (анти-тампер на API < 28 читает подпись через GET_SIGNATURES).
            enableV1Signing = true
            enableV2Signing = true
        }
    }

    buildTypes {
        release {
            signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }

    packaging {
        resources {
            excludes += setOf(
                "/META-INF/{AL2.0,LGPL2.1}",
                "META-INF/DEPENDENCIES",
                "META-INF/LICENSE*",
                "META-INF/NOTICE*",
                "META-INF/INDEX.LIST",
            )
        }
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(JvmTarget.JVM_17)
    }
}

dependencies {
    // AndroidX / lifecycle
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)

    // Jetpack Compose
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.graphics)
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.ui.tooling.preview)
    debugImplementation(libs.compose.ui.tooling)

    // Android TV (Material 3 for TV)
    implementation(libs.androidx.tv.material)

    // Media3 ExoPlayer (встроенный плеер)
    implementation(libs.media3.exoplayer)
    implementation(libs.media3.ui)

    // Retrofit + OkHttp + Kotlinx Serialization
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.okhttp.logging)
    implementation(libs.okhttp.dnsoverhttps)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)

    // DataStore Preferences
    implementation(libs.datastore.preferences)

    // Room (история просмотров и поиска)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    // Навигация между экранами
    implementation(libs.androidx.navigation.compose)

    // Coil (постеры)
    implementation(libs.coil.compose)

    // libtorrent4j + нативные библиотеки под все ABI
    implementation(libs.libtorrent4j)
    implementation(libs.libtorrent4j.android.arm64)
    implementation(libs.libtorrent4j.android.arm)
    implementation(libs.libtorrent4j.android.x8664)
    implementation(libs.libtorrent4j.android.x86)
    // libtorrent4j использует SLF4J; на Android достаточно no-op биндинга
    runtimeOnly(libs.slf4j.nop)

    testImplementation(libs.junit)
}
