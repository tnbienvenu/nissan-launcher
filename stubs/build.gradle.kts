// Applications factices installées sur l'émulateur de test, pour que les captures
// montrent les favoris de démonstration (et leurs icônes automatiques) comme sur l'AI Box.
// Elles ne sont ni compilées pour la release ni livrées.
plugins {
    id("com.android.application")
}

android {
    namespace = "stub"
    compileSdk = 34

    defaultConfig {
        minSdk = 24
        targetSdk = 34
        versionCode = 1
        versionName = "1"
    }

    flavorDimensions += "app"
    productFlavors {
        listOf(
            Triple("maps", "com.google.android.apps.maps", "Maps"),
            Triple("waze", "com.waze", "Waze"),
            Triple("vlc", "org.videolan.vlc", "VLC"),
            Triple("youtube", "com.google.android.youtube", "YouTube"),
            Triple("chrome", "com.android.chrome", "Chrome"),
            Triple("nissanmedia", "com.optimum.nissanmedia", "Nissan Média")
        ).forEach { (flavor, pkg, label) ->
            create(flavor) {
                dimension = "app"
                applicationId = pkg
                resValue("string", "stub_label", label)
            }
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    lint {
        abortOnError = false
    }
}
