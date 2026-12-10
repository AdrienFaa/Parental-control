package eu.parentalcontrol.core.sync.android

import android.content.Context
import android.util.Log
import com.google.android.gms.tasks.Tasks
import com.google.firebase.FirebaseApp
import com.google.firebase.FirebaseOptions
import com.google.firebase.messaging.FirebaseMessaging
import org.json.JSONObject
import java.util.concurrent.TimeUnit

/**
 * Notifications Google (Firebase Cloud Messaging), et rien d'autre de Firebase : ni Analytics, ni Crashlytics,
 * ni Auth. Le relais n'envoie par FCM qu'un signal de réveil vide ; le contenu reste chiffré sur le relais.
 *
 * La configuration vient du fichier `firebase/google-services.json` du dépôt (copié dans les assets des deux
 * applis). Ce fichier n'est pas secret : il ne contient que des identifiants publics, lisibles dans tout APK.
 * Sans lui, [init] renvoie faux et les applis gardent l'attente en direct (« long polling »).
 */
object PushSupport {
    private const val TAG = "Push"
    private const val CONFIG_ASSET = "google-services.json"

    /** Initialise Firebase pour cette appli. À appeler dans Application.onCreate. */
    fun init(context: Context): Boolean {
        val app = context.applicationContext
        if (FirebaseApp.getApps(app).isNotEmpty()) return true
        val options = try {
            val text = app.assets.open(CONFIG_ASSET).use { it.readBytes().decodeToString() }
            optionsFor(text, app.packageName)
        } catch (e: java.io.IOException) {
            null
        } catch (e: org.json.JSONException) {
            Log.w(TAG, "Configuration Firebase illisible")
            null
        }
        if (options == null) {
            Log.i(TAG, "Firebase non configuré : attente des messages en direct")
            return false
        }
        return runCatching { FirebaseApp.initializeApp(app, options) }.isSuccess
    }

    fun isAvailable(context: Context): Boolean = FirebaseApp.getApps(context.applicationContext).isNotEmpty()

    /** Jeton FCM de ce téléphone, ou null (pas de Firebase, pas de services Google, réseau). Bloquant. */
    fun fetchToken(context: Context): String? {
        if (!isAvailable(context)) return null
        return try {
            Tasks.await(FirebaseMessaging.getInstance().token, 20, TimeUnit.SECONDS)
        } catch (e: Exception) {
            Log.w(TAG, "Jeton de notification indisponible : ${e.javaClass.simpleName}")
            null
        }
    }

    /** Lit dans google-services.json les identifiants de l'appli [packageName] (une seule config pour les deux applis). */
    internal fun optionsFor(googleServicesJson: String, packageName: String): FirebaseOptions? {
        val root = JSONObject(googleServicesJson)
        val project = root.getJSONObject("project_info")
        val clients = root.getJSONArray("client")
        for (i in 0 until clients.length()) {
            val client = clients.getJSONObject(i)
            val info = client.getJSONObject("client_info")
            if (info.getJSONObject("android_client_info").optString("package_name") != packageName) continue
            val apiKey = client.optJSONArray("api_key")?.optJSONObject(0)?.optString("current_key").orEmpty()
            return FirebaseOptions.Builder()
                .setApplicationId(info.getString("mobilesdk_app_id"))
                .setApiKey(apiKey)
                .setProjectId(project.getString("project_id"))
                .setGcmSenderId(project.getString("project_number"))
                .build()
        }
        Log.w(TAG, "Aucune appli $packageName dans la configuration Firebase")
        return null
    }
}
