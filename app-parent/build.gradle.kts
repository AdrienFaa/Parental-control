plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "eu.parentalcontrol.parent"
    compileSdk {
        // 37.2 : requis par le Compose BOM 2026.12 (métadonnées AAR des bibliothèques AndroidX).
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "eu.parentalcontrol.parent"
        minSdk = 26
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0"
    }

    // Clé de signature fixe des APK de test (secrets GitHub, voir docs/signature-apk.md) : sans elle, Android
    // refuse la mise à jour par-dessus. Variables absentes (CI, PC d'un autre) = clé debug habituelle.
    val sharedKeystore = providers.environmentVariable("SIGNING_KEYSTORE_FILE").orNull
    if (sharedKeystore != null) {
        val sharedPassword = providers.environmentVariable("SIGNING_PASSWORD").get()
        signingConfigs.create("shared") {
            storeFile = file(sharedKeystore)
            storePassword = sharedPassword
            keyAlias = "mistercharles"
            keyPassword = sharedPassword
        }
        buildTypes.getByName("debug").signingConfig = signingConfigs.getByName("shared")
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
    }

    // Configuration Firebase (notifications Google seulement), commune aux deux applis : firebase/google-services.json.
    // Fichier absent = pas de notifications Google, l'appli attend ses messages en direct.
    sourceSets.getByName("main").assets.directories.add(rootProject.file("firebase").path)

    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":core:model"))
    implementation(project(":core:ui"))
    implementation(project(":core:presentation"))
    // Relais + chiffrement de bout en bout (stockage protégé par l'Android Keystore).
    implementation(project(":core:sync-android"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.zxing.core)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}

// Les captures d'écran (Robolectric, lourdes) ne tournent que sur demande : SCREENSHOTS_DIR=… ./gradlew :app-parent:testDebugUnitTest
val screenshotsDir: String? = providers.environmentVariable("SCREENSHOTS_DIR").orNull
tasks.withType<Test>().configureEach {
    if (screenshotsDir == null) {
        exclude("**/*Screenshots*")
        // Sans captures, l'appli Parent n'a pas d'autre test local (la logique est testée dans core:presentation).
        failOnNoDiscoveredTests.set(false)
    }
}
