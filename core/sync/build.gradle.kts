plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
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

dependencies {
    api(project(":core:model"))
    api(project(":core:crypto"))
    api(libs.kotlinx.serialization.json)
    // Voir core/crypto : tink (JVM) pour les tests, tink-android fourni par les applis.
    compileOnly(libs.tink)
    testImplementation(libs.tink)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
