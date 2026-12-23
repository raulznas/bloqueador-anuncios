plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

val numeroCompilacion = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    namespace = "com.raul.bloqueador"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.raul.bloqueador"
        minSdk = 26
        targetSdk = 34
        versionCode = numeroCompilacion
        versionName = "0.1.$numeroCompilacion"
    }

    // Llave fija para que cada versión se instale encima de la anterior sin perder
    // los ajustes. La llave NO está en el repositorio: GitHub Actions la crea a
    // partir del secreto KEYSTORE_BASE64 justo antes de compilar.
    val llave = file("fija.keystore")
    signingConfigs {
        create("fija") {
            storeFile = llave
            storePassword = "bloqueador"
            keyAlias = "bloqueador"
            keyPassword = "bloqueador"
        }
    }

    buildTypes {
        getByName("release") {
            isMinifyEnabled = false
            signingConfig = if (llave.exists()) signingConfigs.getByName("fija") else signingConfigs.getByName("debug")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    lint {
        checkReleaseBuilds = false
        abortOnError = false
    }
}
