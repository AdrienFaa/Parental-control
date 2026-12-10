package eu.parentalcontrol.core.sync.android

import android.content.Context
import com.google.crypto.tink.Aead
import com.google.crypto.tink.KeyTemplates
import com.google.crypto.tink.RegistryConfiguration
import com.google.crypto.tink.aead.AeadConfig
import com.google.crypto.tink.integration.android.AndroidKeysetManager
import eu.parentalcontrol.core.sync.SecureStorage
import android.util.Base64

/**
 * [SecureStorage] chiffré au repos : chaque valeur est chiffrée (AES-256-GCM) avant d'aller dans les
 * SharedPreferences. La clé AES est elle-même protégée par une clé maîtresse de l'Android Keystore,
 * qui ne peut pas être extraite du téléphone.
 *
 * Contient le jeton de session, les clés privées de l'appareil, les appareils de confiance et, côté parent,
 * les alertes reçues. Exclu des sauvegardes (android:allowBackup="false" dans les applis).
 */
class KeystoreSecureStorage(context: Context, private val name: String) : SecureStorage {
    private val prefs = context.applicationContext.getSharedPreferences("${name}_data", Context.MODE_PRIVATE)

    private val aead: Aead by lazy {
        AeadConfig.register()
        AndroidKeysetManager.Builder()
            .withSharedPref(context.applicationContext, "keyset", "${name}_keyset")
            .withKeyTemplate(KeyTemplates.get("AES256_GCM"))
            .withMasterKeyUri("android-keystore://${name}_master_key")
            .build()
            .keysetHandle
            .getPrimitive(RegistryConfiguration.get(), Aead::class.java)
    }

    @Synchronized
    override fun read(key: String): String? {
        val stored = prefs.getString(key, null) ?: return null
        return try {
            aead.decrypt(Base64.decode(stored, Base64.NO_WRAP), key.encodeToByteArray()).decodeToString()
        } catch (e: java.security.GeneralSecurityException) {
            // Clé du Keystore perdue (ex. restauration sur un autre téléphone) : la valeur est inutilisable.
            prefs.edit().remove(key).apply()
            null
        }
    }

    @Synchronized
    override fun write(key: String, value: String?) {
        val editor = prefs.edit()
        if (value == null) {
            editor.remove(key)
        } else {
            val encrypted = aead.encrypt(value.encodeToByteArray(), key.encodeToByteArray())
            editor.putString(key, Base64.encodeToString(encrypted, Base64.NO_WRAP))
        }
        editor.commit()
    }
}
