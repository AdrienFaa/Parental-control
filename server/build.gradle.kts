plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.serialization)
    application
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

application {
    mainClass.set("eu.parentalcontrol.server.MainKt")
    applicationName = "relay"
}

// `./gradlew :server:run` : le serveur tourne dans le dossier server/ (base SQLite dans server/data/).
tasks.named<JavaExec>("run") {
    workingDir = projectDir
}

dependencies {
    // Uniquement le format des échanges (pas de chiffrement côté serveur : il ne voit que du chiffré).
    implementation(project(":core:sync"))
    implementation(libs.ktor.server.core)
    implementation(libs.ktor.server.cio)
    implementation(libs.ktor.server.content.negotiation)
    implementation(libs.ktor.server.status.pages)
    implementation(libs.ktor.serialization.kotlinx.json)
    implementation(libs.sqlite.jdbc)
    implementation(libs.logback.classic)
    // Envoi du code de connexion par e-mail (SMTP), si configuré. Sinon : affichage dans la console.
    implementation(libs.angus.mail)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.ktor.server.test.host)
    testImplementation(libs.tink)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
}
