plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cu.nauta.auto"
    compileSdk = 34

    defaultConfig {
        applicationId = "cu.nauta.auto"
        minSdk = 21
        targetSdk = 34
        // Número de compilación = número de ejecución de GitHub Actions (1 en compilaciones locales)
        versionCode = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1
        versionName = "1.5.1"
    }
    defaultConfig {
        // Clave maestra de activación. En CI viene del secreto ACTIVATION_SECRET de GitHub.
        // Sin ella se usa una clave de desarrollo PÚBLICA: no es segura para repartir.
        val secret = System.getenv("ACTIVATION_SECRET")?.takeIf { it.isNotBlank() } ?: "JCELL-DEV-KEY"
        buildConfigField("String", "ACTIVATION_SECRET", "\"$secret\"")
    }
    // Usa siempre la clave de prueba de ~/.android, si existe
    signingConfigs {
        getByName("debug") {
            val key = file(System.getProperty("user.home") + "/.android/debug.keystore")
            if (key.exists()) storeFile = key
        }
    }
    // Dos variantes: Android 5 o superior, y Android 9 o superior
    flavorDimensions += "api"
    productFlavors {
        create("android5") { dimension = "api"; minSdk = 21; versionNameSuffix = "-android5" }
        create("android9") { dimension = "api"; minSdk = 28; versionNameSuffix = "-android9" }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    composeOptions { kotlinCompilerExtensionVersion = "1.5.8" } // compatible con Kotlin 1.9.22
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    val composeBom = platform("androidx.compose:compose-bom:2024.02.00")
    implementation(composeBom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.8.2")
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.7.0")
    implementation("androidx.work:work-runtime-ktx:2.9.0")
    implementation("androidx.security:security-crypto:1.1.0-alpha06")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("org.jsoup:jsoup:1.17.2")

    testImplementation("junit:junit:4.13.2")
    testImplementation("com.squareup.okhttp3:mockwebserver:4.12.0")
    testImplementation("org.jetbrains.kotlinx:kotlinx-coroutines-test:1.7.3")
}
