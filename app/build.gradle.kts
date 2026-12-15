plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.optimum.nissanlauncher"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.optimum.nissanlauncher"
        minSdk = 24          // Android 7 et plus (AI Box : Android 10 à 13)
        targetSdk = 34
        versionCode = 6
        versionName = "2.0.0"
        // Clé Maps SDK : fournie par la CI (secret MAPS_API_KEY), jamais écrite dans le dépôt.
        // Vide → la carte affiche le raccourci « Ouvrir Google Maps ».
        manifestPlaceholders["mapsApiKey"] = System.getenv("MAPS_API_KEY") ?: ""
    }

    // Clé de signature FIXE (v2.0) : fichier et mots de passe fournis par la CI.
    // Sans ces variables (compilation locale ou secrets absents), repli sur la clé de debug.
    val keystoreFile = System.getenv("KEYSTORE_FILE")?.let { file(it) }
    val hasReleaseKey = keystoreFile?.exists() == true && System.getenv("KEYSTORE_PASSWORD") != null
    signingConfigs {
        if (hasReleaseKey) {
            create("release") {
                storeFile = keystoreFile
                storePassword = System.getenv("KEYSTORE_PASSWORD")
                keyAlias = System.getenv("KEY_ALIAS") ?: "nissanlauncher"
                keyPassword = System.getenv("KEY_PASSWORD") ?: System.getenv("KEYSTORE_PASSWORD")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = if (hasReleaseKey) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            if (hasReleaseKey) signingConfig = signingConfigs.getByName("release")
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
        abortOnError = false
    }
}

dependencies {
    // Seule dépendance ajoutée en v2.0 : carte Google (Maps SDK for Android, gratuit sur mobile).
    implementation("com.google.android.gms:play-services-maps:20.1.0")
}
