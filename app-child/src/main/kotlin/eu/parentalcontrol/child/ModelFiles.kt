package eu.parentalcontrol.child

import android.content.Context
import eu.parentalcontrol.child.detection.OnDeviceDetector
import java.io.File
import java.io.FileNotFoundException

/**
 * Le modèle IA est embarqué dans les assets (`assets/ml/`, ajoutés par `ml/install_model.sh` ou la CI).
 * ONNX Runtime le lit depuis un fichier : on le copie une fois dans le stockage privé de l'appli
 * (exclu des sauvegardes), en recopiant si la version de l'appli change.
 */
object ModelFiles {
    private const val ASSET_DIR = "ml"

    /** Dossier contenant les fichiers du modèle, ou null si l'APK n'en contient pas. */
    fun extract(context: Context): File? {
        val target = File(context.noBackupFilesDir, ASSET_DIR)
        val stamp = File(target, "version")
        val version = context.packageManager.getPackageInfo(context.packageName, 0).lastUpdateTime.toString()
        if (stamp.exists() && stamp.readText() == version && OnDeviceDetector.FILES.all { File(target, it).exists() }) {
            return target
        }
        target.mkdirs()
        for (name in OnDeviceDetector.FILES) {
            val out = File(target, "$name.tmp")
            try {
                context.assets.open("$ASSET_DIR/$name").use { input -> out.outputStream().use { input.copyTo(it, 1 shl 20) } }
            } catch (_: FileNotFoundException) {
                out.delete()
                return null
            }
            check(out.renameTo(File(target, name))) { "Copie du modèle impossible" }
        }
        stamp.writeText(version)
        return target
    }
}
