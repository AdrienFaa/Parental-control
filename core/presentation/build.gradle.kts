plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

// Kotlin pur : textes et règles d'affichage partagés par les deux applis (testables sans Android).
dependencies {
    api(project(":core:model"))
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
