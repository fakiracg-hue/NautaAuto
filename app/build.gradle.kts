plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "cu.jcell.apn"
    compileSdk = 34

    defaultConfig {
        // Clave maestra de activación. En CI viene del secreto ACTIVATION_SECRET de GitHub.
        // Sin ella se usa una clave de desarrollo PÚBLICA: no es segura para repartir.
        val secret = System.getenv("ACTIVATION_SECRET")?.takeIf { it.isNotBlank() } ?: "JCELL-DEV-KEY"
        buildConfigField("String", "ACTIVATION_SECRET", "\"$secret\"")
        applicationId = "cu.jcell.apn"
        minSdk = 21
        targetSdk = 34
        versionCode = 1
        versionName = "1.0"
    }

    // Usa siempre la misma clave de prueba (si existe) para poder actualizar sin desinstalar
    signingConfigs {
        getByName("debug") {
            val key = file(System.getProperty("user.home") + "/.android/debug.keystore")
            if (key.exists()) storeFile = key
        }
    }

    // Dos variantes: Android 5.0 o superior, y Android 9.0 o superior (con APIs más nuevas)
    flavorDimensions += "api"
    productFlavors {
        create("android5") { dimension = "api"; minSdk = 21; versionNameSuffix = "-android5" }
        create("android9") { dimension = "api"; minSdk = 28; versionNameSuffix = "-android9" }
    }

    buildFeatures {
        buildConfig = true
        viewBinding = true
        aidl = true // servicio de Shizuku
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")
    implementation("com.google.android.material:material:1.11.0")
    implementation("androidx.constraintlayout:constraintlayout:2.1.4")
    implementation("androidx.activity:activity-ktx:1.8.2")
    implementation("androidx.lifecycle:lifecycle-viewmodel-ktx:2.7.0")
    implementation("androidx.lifecycle:lifecycle-runtime-ktx:2.7.0")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.7.3")

    // Shizuku: automatización sin root
    implementation("dev.rikka.shizuku:api:13.1.5")
    implementation("dev.rikka.shizuku:provider:13.1.5")

    testImplementation("junit:junit:4.13.2")
}
