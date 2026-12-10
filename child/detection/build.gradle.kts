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
    // API ONNX Runtime à la compilation seulement : l'appli fournit onnxruntime-android.
    compileOnly(libs.onnxruntime)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.junit)
    testImplementation(libs.onnxruntime)
}

tasks.test {
    // Tests de conformité avec le modèle exporté (ml/export_onnx.py) : actifs seulement
    // si ML_ARTIFACTS_DIR pointe vers le dossier produit (fait par la CI « Prototype IA »).
    System.getenv("ML_ARTIFACTS_DIR")?.let { environment("ML_ARTIFACTS_DIR", it) }
    inputs.property("mlArtifactsDir", System.getenv("ML_ARTIFACTS_DIR") ?: "")
}
