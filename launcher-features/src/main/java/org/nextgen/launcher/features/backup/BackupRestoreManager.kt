package org.nextgen.launcher.features.backup

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec

data class LauncherBackupSnapshot(
    val version: Int = 1,
    val timestamp: Long = System.currentTimeMillis(),
    val deviceModel: String = "${Build.MANUFACTURER} ${Build.MODEL}",
    val workspaceLayoutJson: String,
    val preferencesJson: String,
    val profilesJson: String
) {
    fun toJson(): String {
        val root = JSONObject()
        root.put("version", version)
        root.put("timestamp", timestamp)
        root.put("deviceModel", deviceModel)
        root.put("workspace", workspaceLayoutJson)
        root.put("preferences", preferencesJson)
        root.put("profiles", profilesJson)
        return root.toString(2)
    }

    companion object {
        fun fromJson(jsonString: String): LauncherBackupSnapshot {
            val root = JSONObject(jsonString)
            return LauncherBackupSnapshot(
                version = root.getInt("version"),
                timestamp = root.getLong("timestamp"),
                deviceModel = root.optString("deviceModel", "Unknown"),
                workspaceLayoutJson = root.getString("workspace"),
                preferencesJson = root.getString("preferences"),
                profilesJson = root.getString("profiles")
            )
        }
    }
}

/**
 * Enterprise-grade backup & restoration engine with optional AES-256-GCM encryption.
 */
class BackupRestoreManager(private val context: Context) {

    companion object {
        private const val ALGORITHM = "AES/GCM/NoPadding"
        private const val KEY_DERIVATION_ALGORITHM = "PBKDF2WithHmacSHA256"
        private const val ITERATIONS = 65536
        private const val KEY_LENGTH = 256
        private const val GCM_TAG_LENGTH = 128
    }

    /**
     * Exports a complete encrypted backup payload protected by user passphrase.
     */
    fun exportEncryptedBackup(snapshot: LauncherBackupSnapshot, passphrase: CharArray): String {
        val rawJson = snapshot.toJson()

        val salt = ByteArray(16)
        SecureRandom().nextBytes(salt)

        val iv = ByteArray(12)
        SecureRandom().nextBytes(iv)

        val keyFactory = SecretKeyFactory.getInstance(KEY_DERIVATION_ALGORITHM)
        val keySpec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_LENGTH)
        val secretKey = SecretKeySpec(keyFactory.generateSecret(keySpec).encoded, "AES")

        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
        val cipherText = cipher.doFinal(rawJson.toByteArray(Charsets.UTF_8))

        val exportObj = JSONObject()
        exportObj.put("encrypted", true)
        exportObj.put("salt", Base64.getEncoder().encodeToString(salt))
        exportObj.put("iv", Base64.getEncoder().encodeToString(iv))
        exportObj.put("data", Base64.getEncoder().encodeToString(cipherText))

        return exportObj.toString(2)
    }

    /**
     * Imports and decrypts an encrypted backup payload.
     */
    fun importEncryptedBackup(encryptedPayload: String, passphrase: CharArray): LauncherBackupSnapshot {
        val root = JSONObject(encryptedPayload)
        val salt = Base64.getDecoder().decode(root.getString("salt"))
        val iv = Base64.getDecoder().decode(root.getString("iv"))
        val cipherBytes = Base64.getDecoder().decode(root.getString("data"))

        val keyFactory = SecretKeyFactory.getInstance(KEY_DERIVATION_ALGORITHM)
        val keySpec = PBEKeySpec(passphrase, salt, ITERATIONS, KEY_LENGTH)
        val secretKey = SecretKeySpec(keyFactory.generateSecret(keySpec).encoded, "AES")

        val cipher = Cipher.getInstance(ALGORITHM)
        cipher.init(Cipher.DECRYPT_MODE, secretKey, GCMParameterSpec(GCM_TAG_LENGTH, iv))
        val decryptedJson = String(cipher.doFinal(cipherBytes), Charsets.UTF_8)

        return LauncherBackupSnapshot.fromJson(decryptedJson)
    }
}
