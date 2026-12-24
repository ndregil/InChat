package com.ndregil.inchat.data.local.backup

import android.content.Context
import android.net.Uri
import android.util.Base64
import android.util.Log
import androidx.room.withTransaction
import com.ndregil.inchat.data.local.AppDatabase
import com.ndregil.inchat.data.local.entity.AccountEntity
import com.ndregil.inchat.data.local.entity.MessageEntity
import com.ndregil.inchat.data.local.entity.RoomConfigEntity
import com.ndregil.inchat.data.local.entity.RoomEntity
import com.ndregil.inchat.data.local.security.LocalSecretCipher
import com.squareup.moshi.Moshi
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class ChatBackupPayload(
    val exportTimestamp: Long = System.currentTimeMillis(),
    val appVersion: String = com.ndregil.inchat.core.AppBuildInfo.versionName,
    val accounts: List<AccountEntity> = emptyList(),
    val rooms: List<RoomEntity> = emptyList(),
    val roomConfigs: List<RoomConfigEntity> = emptyList(),
    val messages: List<MessageEntity> = emptyList()
)

data class EncryptedBackupEnvelope(
    val salt: String,
    val iv: String,
    val ciphertext: String,
    val algorithm: String = "AES/GCM/NoPadding",
    val keyDerivation: String = "PBKDF2WithHmacSHA256",
    val iterations: Int = 10000
)

/**
 * Manages AES-256 GCM encrypted JSON backups for chat history, rooms, and account configurations.
 */
class ChatBackupManager(
    private val context: Context,
    private val database: AppDatabase
) {
    companion object {
        private const val TAG = "ChatBackupManager"
        private const val KEY_LENGTH_BITS = 256
        private const val PBKDF2_ITERATIONS = 600000
        private const val MIN_PBKDF2_ITERATIONS = 10_000
        private const val MAX_PBKDF2_ITERATIONS = 1_000_000
        private const val GCM_TAG_LENGTH_BITS = 128
        private const val GCM_IV_LENGTH_BYTES = 12
        private const val SALT_LENGTH_BYTES = 16
        private const val EXPECTED_ALGORITHM = "AES/GCM/NoPadding"
        private const val EXPECTED_KDF = "PBKDF2WithHmacSHA256"
    }

    private val moshi: Moshi = Moshi.Builder()
        .add(KotlinJsonAdapterFactory())
        .build()

    private val payloadAdapter = moshi.adapter(ChatBackupPayload::class.java)
    private val envelopeAdapter = moshi.adapter(EncryptedBackupEnvelope::class.java)

    /**
     * Exports all local accounts, rooms, configurations, and messages into an AES-256 encrypted JSON file.
     */
    suspend fun exportBackup(
        targetUri: Uri? = null,
        passphraseInput: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (passphraseInput.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Kata sandi cadangan wajib diisi."))
            }
            val passphrase = passphraseInput

            // 1. Fetch data from Room DB
            val accounts = database.accountDao().getAllAccountsList().map { it.copy(password = "") }
            val rooms = database.roomDao().getAllRoomsList().map { it.copy(password = "") }
            val roomConfigs = database.roomConfigDao().getAllRoomConfigsList().map { it.copy(password = "") }
            val messages = database.messageDao().getAllMessagesList()

            val payload = ChatBackupPayload(
                exportTimestamp = System.currentTimeMillis(),
                appVersion = com.ndregil.inchat.core.AppBuildInfo.resolveVersionName(context),
                accounts = accounts,
                rooms = rooms,
                roomConfigs = roomConfigs,
                messages = messages
            )

            val jsonPayload = payloadAdapter.toJson(payload)

            // 2. Encrypt JSON payload using AES-256 GCM
            val envelope = encryptPayload(jsonPayload, passphrase)
            val encryptedJson = envelopeAdapter.toJson(envelope)

            // 3. Save to target Uri or internal storage
            if (targetUri != null) {
                context.contentResolver.openOutputStream(targetUri, "wt")?.use { outStream ->
                    outStream.write(encryptedJson.toByteArray(Charsets.UTF_8))
                }
                Log.i(TAG, "Backup exported successfully to Uri: $targetUri (${messages.size} messages)")
                Result.success("Cadangan terenkripsi berhasil diekspor! Terdiri dari ${messages.size} pesan, ${rooms.size} ruangan, dan ${accounts.size} akun.")
            } else {
                val backupDir = File(context.filesDir, "backups").apply { mkdirs() }
                val backupFile = File(backupDir, "inchat_backup_${System.currentTimeMillis()}.enc")
                backupFile.writeText(encryptedJson, Charsets.UTF_8)
                Log.i(TAG, "Backup stored in internal storage: ${backupFile.absolutePath}")
                Result.success("Cadangan otomatis tersimpan di penyimpanan internal: ${backupFile.name}")
            }
        } catch (e: Exception) {
            Log.e(TAG, "Failed to export chat backup: ${e.message}", e)
            Result.failure(e)
        }
    }

    /**
     * Reads, decrypts, and restores a backup file from sourceUri into Room DB.
     */
    suspend fun importBackup(
        sourceUri: Uri,
        passphraseInput: String = ""
    ): Result<String> = withContext(Dispatchers.IO) {
        try {
            if (passphraseInput.isBlank()) {
                return@withContext Result.failure(IllegalArgumentException("Kata sandi enkripsi diperlukan untuk memulihkan cadangan."))
            }
            val passphrase = passphraseInput

            // 1. Read envelope JSON from Uri
            val encryptedJson = context.contentResolver.openInputStream(sourceUri)?.use { inputStream ->
                inputStream.bufferedReader(Charsets.UTF_8).readText()
            } ?: return@withContext Result.failure(IllegalStateException("Gagal membaca file cadangan"))

            val envelope = envelopeAdapter.fromJson(encryptedJson)
                ?: return@withContext Result.failure(IllegalStateException("Format file cadangan tidak valid"))

            // 2. Decrypt envelope
            val jsonPayload = decryptPayload(envelope, passphrase)
            val payload = payloadAdapter.fromJson(jsonPayload)
                ?: return@withContext Result.failure(IllegalStateException("Format isi cadangan tidak dapat diproses"))

            // 3. Restore data into Room DB
            database.withTransaction {
                val normalizeJid: (String?) -> String = { raw ->
                    raw?.trim()?.substringBefore("/")?.lowercase().orEmpty()
                }
                val existingActiveJid = normalizeJid(database.accountDao().getActiveAccountSync()?.jid)
                val fallbackAccountJid = normalizeJid(
                    payload.accounts.firstOrNull { it.isActive }?.jid
                        ?: payload.accounts.firstOrNull()?.jid
                ).ifBlank { existingActiveJid }

                if (payload.accounts.isNotEmpty()) {
                    val existingAccounts = database.accountDao().getAllAccountsList()
                        .associateBy { normalizeJid(it.jid) }
                    val hasAnyActiveLocally = existingAccounts.values.any { it.isActive }
                    payload.accounts.forEach { rawAccount ->
                        val normJid = normalizeJid(rawAccount.jid).ifBlank { rawAccount.jid.trim().lowercase() }
                        val local = existingAccounts[normJid]
                        val restoredAccount = rawAccount.copy(
                            jid = normJid,
                            password = if (rawAccount.password.isEmpty() && !local?.password.isNullOrEmpty()) {
                                LocalSecretCipher.encrypt(local?.password.orEmpty())
                            } else {
                                LocalSecretCipher.encrypt(rawAccount.password)
                            },
                            isActive = if (hasAnyActiveLocally) (local?.isActive == true) else rawAccount.isActive
                        )
                        database.accountDao().saveAccount(restoredAccount)
                    }
                }
                if (payload.rooms.isNotEmpty()) {
                    val existingRooms = database.roomDao().getAllRoomsList()
                        .associateBy { normalizeJid(it.accountJid) to it.jid.lowercase() }
                    val restoredRooms = payload.rooms.map { room ->
                        val acct = normalizeJid(room.accountJid).ifBlank { fallbackAccountJid }
                        val normalizedRoom = room.copy(accountJid = acct)
                        if (normalizedRoom.password.isNullOrEmpty()) {
                            val localPassword = existingRooms[acct to normalizedRoom.jid.lowercase()]?.password
                            if (!localPassword.isNullOrEmpty()) {
                                normalizedRoom.copy(password = LocalSecretCipher.encryptNullable(localPassword))
                            } else {
                                normalizedRoom
                            }
                        } else {
                            normalizedRoom.copy(password = LocalSecretCipher.encryptNullable(normalizedRoom.password))
                        }
                    }
                    database.roomDao().insertRooms(restoredRooms)
                }
                if (payload.roomConfigs.isNotEmpty()) {
                    val existingConfigs = database.roomConfigDao().getAllRoomConfigsList()
                        .associateBy { normalizeJid(it.accountJid) to it.roomJid.lowercase() }
                    val restoredConfigs = payload.roomConfigs.map { config ->
                        val acct = normalizeJid(config.accountJid).ifBlank { fallbackAccountJid }
                        val normalizedConfig = config.copy(accountJid = acct)
                        if (normalizedConfig.password.isNullOrEmpty()) {
                            val localPassword = existingConfigs[acct to normalizedConfig.roomJid.lowercase()]?.password
                            if (!localPassword.isNullOrEmpty()) {
                                normalizedConfig.copy(password = LocalSecretCipher.encryptNullable(localPassword))
                            } else {
                                normalizedConfig
                            }
                        } else {
                            normalizedConfig.copy(password = LocalSecretCipher.encryptNullable(normalizedConfig.password))
                        }
                    }
                    database.roomConfigDao().insertOrUpdateConfigs(restoredConfigs)
                }
                if (payload.messages.isNotEmpty()) {
                    val restoredMessages = payload.messages.map { msg ->
                        val acct = normalizeJid(msg.accountJid).ifBlank { fallbackAccountJid }
                        if (msg.accountJid == acct) msg else msg.copy(accountJid = acct)
                    }
                    database.messageDao().insertMessages(restoredMessages)
                }
            }

            val summary = "Pemulihan berhasil! Berhasil memulihkan ${payload.messages.size} pesan, ${payload.rooms.size} ruangan, dan ${payload.accounts.size} akun."
            Log.i(TAG, summary)
            Result.success(summary)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to import chat backup: ${e.message}", e)
            Result.failure(Exception("Gagal memulihkan cadangan. Pastikan kata sandi enkripsi benar dan file tidak rusak."))
        }
    }

    private fun encryptPayload(plainText: String, passphrase: String): EncryptedBackupEnvelope {
        val random = SecureRandom()
        val salt = ByteArray(SALT_LENGTH_BYTES)
        random.nextBytes(salt)

        val iv = ByteArray(GCM_IV_LENGTH_BYTES)
        random.nextBytes(iv)

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, PBKDF2_ITERATIONS, KEY_LENGTH_BITS)
        val keyFactory = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
        val secretKey = SecretKeySpec(keyFactory.generateSecret(keySpec).encoded, "AES")

        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, gcmSpec)

        val cipherBytes = cipher.doFinal(plainText.toByteArray(Charsets.UTF_8))

        return EncryptedBackupEnvelope(
            salt = Base64.encodeToString(salt, Base64.NO_WRAP),
            iv = Base64.encodeToString(iv, Base64.NO_WRAP),
            ciphertext = Base64.encodeToString(cipherBytes, Base64.NO_WRAP),
            iterations = PBKDF2_ITERATIONS
        )
    }

    private fun decryptPayload(envelope: EncryptedBackupEnvelope, passphrase: String): String {
        require(envelope.algorithm == EXPECTED_ALGORITHM) { "Algoritma enkripsi cadangan tidak didukung." }
        require(envelope.keyDerivation == EXPECTED_KDF) { "Fungsi derivasi kunci cadangan tidak didukung." }
        require(envelope.iterations in MIN_PBKDF2_ITERATIONS..MAX_PBKDF2_ITERATIONS) {
            "Jumlah iterasi enkripsi cadangan berada di luar batas aman."
        }
        val salt = Base64.decode(envelope.salt, Base64.NO_WRAP)
        val iv = Base64.decode(envelope.iv, Base64.NO_WRAP)
        val cipherBytes = Base64.decode(envelope.ciphertext, Base64.NO_WRAP)
        require(salt.size in SALT_LENGTH_BYTES..64) { "Ukuran salt cadangan tidak valid." }
        require(iv.size in GCM_IV_LENGTH_BYTES..16) { "Ukuran IV cadangan tidak valid." }
        require(cipherBytes.size > GCM_TAG_LENGTH_BITS / 8) { "Data cadangan terenkripsi tidak valid." }

        val keySpec = PBEKeySpec(passphrase.toCharArray(), salt, envelope.iterations, KEY_LENGTH_BITS)
        val keyFactory = SecretKeyFactory.getInstance(EXPECTED_KDF)
        val secretKey = SecretKeySpec(keyFactory.generateSecret(keySpec).encoded, "AES")

        val cipher = Cipher.getInstance(EXPECTED_ALGORITHM)
        val gcmSpec = GCMParameterSpec(GCM_TAG_LENGTH_BITS, iv)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, gcmSpec)

        val plainBytes = cipher.doFinal(cipherBytes)
        return String(plainBytes, Charsets.UTF_8)
    }
}
