plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
    id("org.jetbrains.kotlin.plugin.compose")
}

val numeroCompilacion = System.getenv("GITHUB_RUN_NUMBER")?.toIntOrNull() ?: 1

android {
    // El identificador interno se mantiene para que las actualizaciones
    // se instalen encima de las versiones anteriores.
    namespace = "com.raul.bloqueador"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.raul.bloqueador"
        minSdk = 26
        targetSdk = 34
        versionCode = numeroCompilacion
        versionName = "0.2.$numeroCompilacion"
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
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (llave.exists()) signingConfigs.getByName("fija") else signingConfigs.getByName("debug")
        }
    }

    buildFeatures {
        compose = true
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

dependencies {
    val bom = platform("androidx.compose:compose-bom:2024.12.01")
    implementation(bom)
    implementation("androidx.compose.ui:ui")
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.material:material-icons-extended")
    implementation("androidx.activity:activity-compose:1.9.3")
    implementation("androidx.navigation:navigation-compose:2.8.5")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.core:core-ktx:1.13.1")
}
