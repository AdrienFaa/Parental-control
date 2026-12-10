package eu.parentalcontrol.server

import eu.parentalcontrol.core.sync.api.DeviceRole
import eu.parentalcontrol.core.sync.api.DeviceStatus
import eu.parentalcontrol.core.sync.api.InviteStatus
import java.io.File
import java.sql.Connection
import java.sql.DriverManager
import java.sql.ResultSet
import java.time.Instant

data class DeviceRow(
    val id: String,
    val accountId: String,
    val role: DeviceRole,
    val identity: String,
    val pushToken: String?,
    val status: DeviceStatus,
)

data class InviteRow(
    val id: String,
    val accountId: String,
    val parentDeviceId: String,
    val code: String,
    val expiresAt: Instant,
    val childDeviceId: String?,
    val status: InviteStatus,
)

data class MessageRow(val id: String, val fromDevice: String, val payload: String, val createdAt: Instant)

data class LoginCodeRow(val codeHash: String, val expiresAt: Instant, val attempts: Int, val lastSentAt: Instant)

/**
 * Base du relais. Ce qu'elle contient, et rien d'autre :
 * - l'e-mail du parent (pour la connexion) ;
 * - des appareils : identifiant aléatoire, rôle, clé publique, empreinte du jeton de session, jeton de push ;
 * - des codes d'appairage de courte durée ;
 * - des paquets chiffrés en attente de livraison, effacés à l'accusé de lecture ou au bout de 30 jours.
 *
 * SQLite en local (un simple fichier). Le SQL reste standard pour passer à PostgreSQL au déploiement.
 * Une seule connexion, protégée par un verrou : largement suffisant pour le MVP.
 */
class RelayStore private constructor(private val connection: Connection) : AutoCloseable {

    init {
        connection.createStatement().use { st ->
            st.execute("PRAGMA foreign_keys = ON")
            st.execute("PRAGMA journal_mode = WAL")
            SCHEMA.forEach(st::execute)
        }
    }

    // --- Comptes et connexion ---

    @Synchronized
    fun findAccountByEmail(email: String): String? =
        query("SELECT id FROM accounts WHERE email = ?", email) { it.getString(1) }.firstOrNull()

    @Synchronized
    fun createAccount(id: String, email: String, now: Instant) =
        update("INSERT INTO accounts(id, email, created_at) VALUES (?, ?, ?)", id, email, now.epochSecond)

    @Synchronized
    fun loginCode(email: String): LoginCodeRow? = query(
        "SELECT code_hash, expires_at, attempts, last_sent_at FROM login_codes WHERE email = ?", email,
    ) { LoginCodeRow(it.getString(1), Instant.ofEpochSecond(it.getLong(2)), it.getInt(3), Instant.ofEpochSecond(it.getLong(4))) }.firstOrNull()

    @Synchronized
    fun saveLoginCode(email: String, codeHash: String, expiresAt: Instant, now: Instant) {
        update("DELETE FROM login_codes WHERE email = ?", email)
        update(
            "INSERT INTO login_codes(email, code_hash, expires_at, attempts, last_sent_at) VALUES (?, ?, ?, 0, ?)",
            email, codeHash, expiresAt.epochSecond, now.epochSecond,
        )
    }

    @Synchronized
    fun incrementLoginAttempts(email: String) = update("UPDATE login_codes SET attempts = attempts + 1 WHERE email = ?", email)

    @Synchronized
    fun deleteLoginCode(email: String) = update("DELETE FROM login_codes WHERE email = ?", email)

    /** Efface le compte et tout ce qui s'y rattache (droit à l'effacement). */
    @Synchronized
    fun deleteAccount(accountId: String) = transaction {
        val email = query("SELECT email FROM accounts WHERE id = ?", accountId) { it.getString(1) }.firstOrNull()
        update("DELETE FROM messages WHERE account_id = ?", accountId)
        update("DELETE FROM invites WHERE account_id = ?", accountId)
        update("DELETE FROM devices WHERE account_id = ?", accountId)
        update("DELETE FROM accounts WHERE id = ?", accountId)
        if (email != null) update("DELETE FROM login_codes WHERE email = ?", email)
    }

    // --- Appareils ---

    @Synchronized
    fun createDevice(device: DeviceRow, tokenHash: String, now: Instant) = update(
        "INSERT INTO devices(id, account_id, role, identity, token_hash, push_token, status, created_at) VALUES (?, ?, ?, ?, ?, ?, ?, ?)",
        device.id, device.accountId, device.role.name, device.identity, tokenHash, device.pushToken, device.status.name, now.epochSecond,
    )

    @Synchronized
    fun findParentDevice(accountId: String, identity: String): DeviceRow? =
        query("$DEVICE_SELECT WHERE account_id = ? AND role = 'PARENT' AND identity = ?", accountId, identity, mapper = ::device).firstOrNull()

    @Synchronized
    fun rotateToken(deviceId: String, tokenHash: String) = update("UPDATE devices SET token_hash = ? WHERE id = ?", tokenHash, deviceId)

    @Synchronized
    fun deviceByToken(tokenHash: String): DeviceRow? =
        query("$DEVICE_SELECT WHERE token_hash = ?", tokenHash, mapper = ::device).firstOrNull()

    @Synchronized
    fun device(deviceId: String): DeviceRow? = query("$DEVICE_SELECT WHERE id = ?", deviceId, mapper = ::device).firstOrNull()

    @Synchronized
    fun devices(accountId: String): List<DeviceRow> = query("$DEVICE_SELECT WHERE account_id = ? ORDER BY created_at", accountId, mapper = ::device)

    @Synchronized
    fun setPushToken(deviceId: String, pushToken: String?) = transaction {
        // Un jeton FCM désigne un seul téléphone : on le retire d'un ancien appareil (appli réinstallée, etc.).
        if (pushToken != null) update("UPDATE devices SET push_token = NULL WHERE push_token = ? AND id <> ?", pushToken, deviceId)
        update("UPDATE devices SET push_token = ? WHERE id = ?", pushToken, deviceId)
    }

    /** Jeton refusé par Google (appli désinstallée, jeton périmé) : on cesse de l'utiliser. */
    @Synchronized
    fun clearPushToken(pushToken: String) = update("UPDATE devices SET push_token = NULL WHERE push_token = ?", pushToken)

    @Synchronized
    fun activateDevice(deviceId: String) = update("UPDATE devices SET status = 'ACTIVE' WHERE id = ?", deviceId)

    @Synchronized
    fun deleteDevice(deviceId: String) = transaction {
        update("DELETE FROM messages WHERE to_device = ? OR from_device = ?", deviceId, deviceId)
        update("UPDATE invites SET child_device_id = NULL, status = 'EXPIRED' WHERE child_device_id = ?", deviceId)
        update("DELETE FROM devices WHERE id = ?", deviceId)
    }

    // --- Appairage ---

    @Synchronized
    fun createInvite(invite: InviteRow) = update(
        "INSERT INTO invites(id, account_id, parent_device_id, code, expires_at, child_device_id, status) VALUES (?, ?, ?, ?, ?, ?, ?)",
        invite.id, invite.accountId, invite.parentDeviceId, invite.code, invite.expiresAt.epochSecond, invite.childDeviceId, invite.status.name,
    )

    @Synchronized
    fun invite(inviteId: String): InviteRow? = query("$INVITE_SELECT WHERE id = ?", inviteId, mapper = ::invite).firstOrNull()

    @Synchronized
    fun waitingInviteByCode(code: String, now: Instant): InviteRow? =
        query("$INVITE_SELECT WHERE code = ? AND status = 'WAITING' AND expires_at > ?", code, now.epochSecond, mapper = ::invite).firstOrNull()

    @Synchronized
    fun isCodeInUse(code: String, now: Instant): Boolean =
        query("SELECT 1 FROM invites WHERE code = ? AND expires_at > ?", code, now.epochSecond) { true }.isNotEmpty()

    /** Rattache l'appareil enfant à l'invitation, une seule fois (le code ne resert pas). */
    @Synchronized
    fun claimInvite(inviteId: String, child: DeviceRow, tokenHash: String, now: Instant): Boolean = transaction {
        val claimed = update(
            "UPDATE invites SET status = 'CLAIMED', child_device_id = ? WHERE id = ? AND status = 'WAITING' AND expires_at > ?",
            child.id, inviteId, now.epochSecond,
        ) == 1
        if (claimed) createDevice(child, tokenHash, now)
        claimed
    }

    @Synchronized
    fun confirmInvite(inviteId: String): Boolean = transaction {
        val invite = invite(inviteId)
        if (invite?.status != InviteStatus.CLAIMED || invite.childDeviceId == null) return@transaction false
        update("UPDATE invites SET status = 'CONFIRMED' WHERE id = ?", inviteId)
        activateDevice(invite.childDeviceId)
        true
    }

    @Synchronized
    fun countChildren(accountId: String): Int =
        query("SELECT COUNT(*) FROM devices WHERE account_id = ? AND role = 'CHILD'", accountId) { it.getInt(1) }.first()

    // --- Messages chiffrés ---

    @Synchronized
    fun countQueued(toDevice: String): Int =
        query("SELECT COUNT(*) FROM messages WHERE to_device = ?", toDevice) { it.getInt(1) }.first()

    @Synchronized
    fun insertMessage(id: String, accountId: String, from: String, to: String, payload: String, now: Instant, expiresAt: Instant) = update(
        "INSERT INTO messages(id, account_id, from_device, to_device, payload, created_at, expires_at) VALUES (?, ?, ?, ?, ?, ?, ?)",
        id, accountId, from, to, payload, now.epochSecond, expiresAt.epochSecond,
    )

    @Synchronized
    fun inbox(toDevice: String, limit: Int): List<MessageRow> = query(
        "SELECT id, from_device, payload, created_at FROM messages WHERE to_device = ? ORDER BY created_at, id LIMIT ?", toDevice, limit,
    ) { MessageRow(it.getString(1), it.getString(2), it.getString(3), Instant.ofEpochSecond(it.getLong(4))) }

    @Synchronized
    fun deleteMessages(toDevice: String, ids: List<String>): Int = transaction {
        ids.sumOf { update("DELETE FROM messages WHERE to_device = ? AND id = ?", toDevice, it) }
    }

    /** Efface ce qui a expiré : paquets de plus de 30 jours, codes et invitations périmés, enfants jamais confirmés. */
    @Synchronized
    fun purge(now: Instant): Int = transaction {
        val t = now.epochSecond
        var removed = update("DELETE FROM messages WHERE expires_at <= ?", t)
        removed += update("DELETE FROM login_codes WHERE expires_at <= ?", t)
        val abandoned = query("SELECT child_device_id FROM invites WHERE status = 'CLAIMED' AND expires_at <= ?", t) { it.getString(1) }
        abandoned.filterNotNull().forEach { deleteDevice(it) }
        removed += update("DELETE FROM invites WHERE expires_at <= ?", t)
        removed + abandoned.size
    }

    override fun close() = connection.close()

    // --- Outils ---

    private fun <T> transaction(block: () -> T): T {
        if (!connection.autoCommit) return block()
        connection.autoCommit = false
        try {
            return block().also { connection.commit() }
        } catch (e: Throwable) {
            connection.rollback()
            throw e
        } finally {
            connection.autoCommit = true
        }
    }

    private fun update(sql: String, vararg args: Any?): Int = connection.prepareStatement(sql).use { st ->
        args.forEachIndexed { i, arg -> st.setObject(i + 1, arg) }
        st.executeUpdate()
    }

    private fun <T> query(sql: String, vararg args: Any?, mapper: (ResultSet) -> T): List<T> = connection.prepareStatement(sql).use { st ->
        args.forEachIndexed { i, arg -> st.setObject(i + 1, arg) }
        st.executeQuery().use { rs -> buildList { while (rs.next()) add(mapper(rs)) } }
    }

    private fun device(rs: ResultSet) = DeviceRow(
        id = rs.getString("id"),
        accountId = rs.getString("account_id"),
        role = DeviceRole.valueOf(rs.getString("role")),
        identity = rs.getString("identity"),
        pushToken = rs.getString("push_token"),
        status = DeviceStatus.valueOf(rs.getString("status")),
    )

    private fun invite(rs: ResultSet) = InviteRow(
        id = rs.getString("id"),
        accountId = rs.getString("account_id"),
        parentDeviceId = rs.getString("parent_device_id"),
        code = rs.getString("code"),
        expiresAt = Instant.ofEpochSecond(rs.getLong("expires_at")),
        childDeviceId = rs.getString("child_device_id"),
        status = InviteStatus.valueOf(rs.getString("status")),
    )

    companion object {
        private const val DEVICE_SELECT = "SELECT id, account_id, role, identity, push_token, status FROM devices"
        private const val INVITE_SELECT = "SELECT id, account_id, parent_device_id, code, expires_at, child_device_id, status FROM invites"

        private val SCHEMA = listOf(
            """CREATE TABLE IF NOT EXISTS accounts (
                id TEXT PRIMARY KEY, email TEXT NOT NULL UNIQUE, created_at BIGINT NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS login_codes (
                email TEXT PRIMARY KEY, code_hash TEXT NOT NULL, expires_at BIGINT NOT NULL,
                attempts INTEGER NOT NULL, last_sent_at BIGINT NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS devices (
                id TEXT PRIMARY KEY, account_id TEXT NOT NULL REFERENCES accounts(id), role TEXT NOT NULL,
                identity TEXT NOT NULL, token_hash TEXT NOT NULL UNIQUE, push_token TEXT, status TEXT NOT NULL,
                created_at BIGINT NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS invites (
                id TEXT PRIMARY KEY, account_id TEXT NOT NULL REFERENCES accounts(id), parent_device_id TEXT NOT NULL,
                code TEXT NOT NULL, expires_at BIGINT NOT NULL, child_device_id TEXT, status TEXT NOT NULL)""",
            """CREATE TABLE IF NOT EXISTS messages (
                id TEXT PRIMARY KEY, account_id TEXT NOT NULL REFERENCES accounts(id), from_device TEXT NOT NULL,
                to_device TEXT NOT NULL, payload TEXT NOT NULL, created_at BIGINT NOT NULL, expires_at BIGINT NOT NULL)""",
            "CREATE INDEX IF NOT EXISTS messages_to ON messages(to_device, created_at)",
            "CREATE INDEX IF NOT EXISTS invites_code ON invites(code)",
        )

        /** Ouvre (ou crée) la base dans un fichier. */
        fun open(path: String): RelayStore {
            File(path).absoluteFile.parentFile?.mkdirs()
            return RelayStore(DriverManager.getConnection("jdbc:sqlite:$path"))
        }

        /** Base en mémoire, pour les tests. */
        fun inMemory(): RelayStore = RelayStore(DriverManager.getConnection("jdbc:sqlite::memory:"))
    }
}
