plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "eu.parentalcontrol.core.sync.android"
    compileSdk {
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
        // Adresse du relais intégrée aux applis. Par défaut : le PC vu depuis l'émulateur.
        // Pour des APK de test à envoyer : ./gradlew assembleDebug -PrelayUrl=https://mon-pc.mon-reseau.ts.net
        val relayUrl = providers.gradleProperty("relayUrl").getOrElse("http://10.0.2.2:8080")
        buildConfigField("String", "RELAY_URL", "\"$relayUrl\"")
    }

    buildFeatures {
        buildConfig = true
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:sync"))
    // Version Android de Tink (même API que la version JVM utilisée par core:crypto à la compilation).
    api(libs.tink.android)
    api(libs.kotlinx.coroutines.android)
    // Signal de réveil Google (FCM), sans contenu. Aucun autre SDK Firebase.
    api(libs.firebase.messaging)
    implementation(libs.androidx.lifecycle.process)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
