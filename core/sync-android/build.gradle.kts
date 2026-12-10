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
}
