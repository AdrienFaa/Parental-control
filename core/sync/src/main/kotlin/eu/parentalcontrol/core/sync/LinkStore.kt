package eu.parentalcontrol.core.sync

import eu.parentalcontrol.core.crypto.DeviceKeys
import kotlinx.serialization.KSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.json.Json
import java.util.Base64

/** Appareil de confiance de la famille : identifiant chez le relais + identité publique vérifiée. */
@Serializable
data class TrustedDevice(val deviceId: String, val identity: String, val name: String? = null)

/** Accès typé au [SecureStorage], commun à l'appli Parent et à l'appli Enfant. */
internal class LinkStore(private val storage: SecureStorage) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }

    /** Clés de l'appareil, créées au premier usage et gardées tant que l'appli est installée. */
    fun deviceKeys(): DeviceKeys = synchronized(this) {
        storage.read(KEYS)?.let { return DeviceKeys.importSecret(Base64.getDecoder().decode(it)) }
        DeviceKeys.generate().also { storage.write(KEYS, Base64.getEncoder().encodeToString(it.exportSecret())) }
    }

    var deviceId: String?
        get() = storage.read(DEVICE_ID)
        set(value) = storage.write(DEVICE_ID, value)

    var token: String?
        get() = storage.read(TOKEN)
        set(value) = storage.write(TOKEN, value)

    fun <T> readList(key: String, serializer: KSerializer<T>): List<T> =
        storage.read(key)?.let { runCatching { json.decodeFromString(ListSerializer(serializer), it) }.getOrNull() }.orEmpty()

    fun <T> writeList(key: String, serializer: KSerializer<T>, values: List<T>) =
        storage.write(key, if (values.isEmpty()) null else json.encodeToString(ListSerializer(serializer), values))

    fun <T> readValue(key: String, serializer: KSerializer<T>): T? =
        storage.read(key)?.let { runCatching { json.decodeFromString(serializer, it) }.getOrNull() }

    fun <T : Any> writeValue(key: String, serializer: KSerializer<T>, value: T?) =
        storage.write(key, value?.let { json.encodeToString(serializer, it) })

    fun raw(key: String): String? = storage.read(key)

    fun raw(key: String, value: String?) = storage.write(key, value)

    /** Oublie tout sauf les clés de l'appareil. */
    fun clear(vararg keys: String) {
        storage.write(DEVICE_ID, null)
        storage.write(TOKEN, null)
        keys.forEach { storage.write(it, null) }
    }

    companion object {
        const val KEYS = "device_keys"
        const val DEVICE_ID = "device_id"
        const val TOKEN = "token"
    }
}
