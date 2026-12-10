package eu.parentalcontrol.child.detection

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import java.nio.LongBuffer

/**
 * Exécute un modèle ONNX (`embedder.onnx` ou un classifieur) avec ONNX Runtime, hors ligne,
 * et renvoie le premier vecteur de sortie.
 *
 * Ce module ne dépend d'ONNX Runtime qu'à la compilation (`compileOnly`) :
 * l'appli Android fournit `onnxruntime-android`, les tests la version JVM. L'API est la même.
 */
class OnnxScoringModel private constructor(
    private val env: OrtEnvironment,
    private val session: OrtSession,
) : ScoringModel, AutoCloseable {

    override fun score(tokenIds: IntArray): FloatArray {
        val shape = longArrayOf(1, tokenIds.size.toLong())
        val ids = LongBuffer.wrap(LongArray(tokenIds.size) { tokenIds[it].toLong() })
        val mask = LongBuffer.wrap(LongArray(tokenIds.size) { 1L })
        OnnxTensor.createTensor(env, ids, shape).use { idsTensor ->
            OnnxTensor.createTensor(env, mask, shape).use { maskTensor ->
                session.run(mapOf(INPUT_IDS to idsTensor, ATTENTION_MASK to maskTensor)).use { result ->
                    @Suppress("UNCHECKED_CAST")
                    val output = result.get(0).value as Array<FloatArray>
                    return output[0]
                }
            }
        }
    }

    override fun close() = session.close()

    companion object {
        private const val INPUT_IDS = "input_ids"
        private const val ATTENTION_MASK = "attention_mask"

        /**
         * Charge le modèle depuis un fichier (à préférer sur téléphone : ~120 Mo qui ne passent
         * pas par le tas Java). Un seul thread par défaut : l'analyse tourne en arrière-plan.
         */
        fun fromFile(path: String, threads: Int = 1): OnnxScoringModel =
            create(threads) { env, options -> env.createSession(path, options) }

        fun fromBytes(modelBytes: ByteArray, threads: Int = 1): OnnxScoringModel =
            create(threads) { env, options -> env.createSession(modelBytes, options) }

        private fun create(
            threads: Int,
            open: (OrtEnvironment, OrtSession.SessionOptions) -> OrtSession,
        ): OnnxScoringModel {
            val env = OrtEnvironment.getEnvironment()
            val session = OrtSession.SessionOptions().use { options ->
                options.setIntraOpNumThreads(threads)
                options.setOptimizationLevel(OrtSession.SessionOptions.OptLevel.ALL_OPT)
                open(env, options)
            }
            return OnnxScoringModel(env, session)
        }
    }
}
