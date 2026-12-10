package eu.parentalcontrol.child.detection

import java.io.File

/**
 * Assemble le détecteur IA à partir des fichiers produits par `ml/export_embedding.py`
 * (`embedder.onnx`, `tokenizer.bin`, `anchors.bin`), copiés hors de l'APK par l'appli.
 */
object OnDeviceDetector {
    const val MODEL_FILE = "embedder.onnx"
    const val TOKENIZER_FILE = "tokenizer.bin"
    const val ANCHORS_FILE = "anchors.bin"
    val FILES = listOf(MODEL_FILE, TOKENIZER_FILE, ANCHORS_FILE)

    /** Le modèle reste ouvert pendant toute la vie de l'appli (environ 120 Mo de mémoire native). */
    fun load(directory: File, threads: Int = 1): AnchorClassifier {
        val tokenizer = File(directory, TOKENIZER_FILE).inputStream().use(BpeTokenizer::load)
        val anchors = File(directory, ANCHORS_FILE).inputStream().use(AnchorSet::load)
        val model = OnnxScoringModel.fromFile(File(directory, MODEL_FILE).path, threads)
        return AnchorClassifier(tokenizer, model, anchors)
    }
}
