plugins {
    alias(libs.plugins.android.library)
}

android {
    namespace = "eu.parentalcontrol.child.capture"
    compileSdk {
        // 37.2 : requis par le Compose BOM 2026.12 (métadonnées AAR des bibliothèques AndroidX).
        version = release(37) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        minSdk = 26
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    api(project(":core:model"))
    implementation(libs.androidx.core.ktx)

    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
