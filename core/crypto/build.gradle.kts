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

dependencies {
    api(project(":core:model"))
    // Tink fournit HPKE (RFC 9180) et Ed25519. Seulement à la compilation : sur Android, les applis
    // fournissent tink-android (même API, protobuf-lite), et le serveur n'en a pas besoin.
    compileOnly(libs.tink)
    testImplementation(libs.tink)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
