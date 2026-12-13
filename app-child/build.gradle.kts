plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
}

android {
    namespace = "eu.parentalcontrol.child"
    compileSdk {
        // 37.2 : requis par le Compose BOM 2026.12 (métadonnées AAR des bibliothèques AndroidX).
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "eu.parentalcontrol.child"
        minSdk = 26
        targetSdk = 36
        versionCode = 4
        versionName = "0.4.0"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        // ONNX Runtime pèse ~25 à 45 Mo par architecture : on garde les téléphones (arm64, arm 32 bits)
        // et l'émulateur (x86_64).
        ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64") }
        // Icône « Tester l'IA » (build debug seulement, src/debug) : visible pour le développement, cachée
        // dans les APK envoyés aux testeurs (-PaiTestApp=false, workflow « APK de test »), sinon ils ouvrent
        // l'écran de test au lieu de l'appli Enfant et ne trouvent pas où saisir le code du parent.
        val aiTestApp = providers.gradleProperty("aiTestApp").getOrElse("true").toBoolean()
        manifestPlaceholders["aiTestCategory"] =
            if (aiTestApp) "android.intent.category.LAUNCHER" else "android.intent.category.DEFAULT"
        // Sans icône, l'écran de test n'a pas à être ouvert par une autre appli du téléphone.
        manifestPlaceholders["aiTestExported"] = aiTestApp.toString()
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
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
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
    implementation(project(":core:crypto"))
    // Liaison chiffrée avec le téléphone du parent via le relais (stockage protégé par l'Android Keystore).
    implementation(project(":core:sync-android"))
    implementation(project(":child:capture"))
    implementation(project(":child:detection"))
    // Exécution du modèle IA sur l'appareil (child:detection n'en dépend qu'à la compilation).
    implementation(libs.onnxruntime.android)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    // Test sur appareil/émulateur du prototype IA (workflow « Prototype IA »).
    androidTestImplementation(libs.androidx.test.runner)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.junit)
}

// Les captures d'écran (Robolectric, lourdes) ne tournent que sur demande : SCREENSHOTS_DIR=… ./gradlew :app-child:testDebugUnitTest
val screenshotsDir: String? = providers.environmentVariable("SCREENSHOTS_DIR").orNull
tasks.withType<Test>().configureEach {
    if (screenshotsDir == null) exclude("**/*Screenshots*")
}
