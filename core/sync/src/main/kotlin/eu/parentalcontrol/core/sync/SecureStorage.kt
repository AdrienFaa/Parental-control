package eu.parentalcontrol.core.sync

/**
 * Petit stockage clé/valeur pour l'état de liaison (jeton, clés privées, enfants appairés, alertes reçues).
 * L'implémentation Android chiffre chaque valeur avec une clé de l'Android Keystore.
 */
interface SecureStorage {
    fun read(key: String): String?

    /** null supprime la clé. */
    fun write(key: String, value: String?)
}

/** Pour les tests uniquement : rien n'est chiffré. */
class InMemorySecureStorage : SecureStorage {
    private val values = mutableMapOf<String, String>()

    @Synchronized
    override fun read(key: String): String? = values[key]

    @Synchronized
    override fun write(key: String, value: String?) {
        if (value == null) values.remove(key) else values[key] = value
    }
}
