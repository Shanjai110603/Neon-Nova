package org.nextgen.launcher.features.backup

import java.security.GeneralSecurityException
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.AEADBadTagException
import javax.crypto.Cipher
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.GCMParameterSpec
import javax.crypto.spec.PBEKeySpec
import javax.crypto.spec.SecretKeySpec
import org.json.JSONException
import org.json.JSONObject
import org.nextgen.launcher.core.data.LauncherSettings
import org.nextgen.launcher.features.workspace.LayoutKey
import org.nextgen.launcher.features.workspace.LayoutState

/** Everything a backup contains. */
class LauncherBackup(
    val settings: LauncherSettings,
    val layouts: Map<LayoutKey, LayoutState>,
    /** As produced by AppRepository.exportState. */
    val appState: JSONObject
) {
    sealed class ReadResult {
        class Success(val backup: LauncherBackup) : ReadResult()
        object WrongPassphrase : ReadResult()
        object NotABackup : ReadResult()
    }

    /** Encrypts with AES-256-GCM under a key derived from [passphrase]. Slow on purpose; call off the main thread. */
    fun encrypt(passphrase: CharArray): String {
        val body = JSONObject()
            .put("settings", settings.toJson())
            .put("layouts", JSONObject().also { for ((key, layout) in layouts) it.put(key.id, layout.toJson()) })
            .put("appState", appState)
        val random = SecureRandom()
        val salt = ByteArray(16).also(random::nextBytes)
        val iv = ByteArray(12).also(random::nextBytes)
        val cipher = Cipher.getInstance(CIPHER)
        cipher.init(Cipher.ENCRYPT_MODE, key(passphrase, salt, ITERATIONS), GCMParameterSpec(TAG_BITS, iv))
        val base64 = Base64.getEncoder()
        return JSONObject()
            .put("format", FORMAT)
            .put("version", 1)
            .put("iterations", ITERATIONS)
            .put("salt", base64.encodeToString(salt))
            .put("iv", base64.encodeToString(iv))
            .put("data", base64.encodeToString(cipher.doFinal(body.toString().toByteArray())))
            .toString()
    }

    companion object {
        const val MIN_PASSPHRASE = 8
        private const val FORMAT = "nextgen-launcher-backup"
        private const val CIPHER = "AES/GCM/NoPadding"
        private const val ITERATIONS = 310_000
        private const val TAG_BITS = 128

        fun decrypt(text: String, passphrase: CharArray): ReadResult = try {
            val root = JSONObject(text)
            val iterations = root.getInt("iterations")
            if (root.getString("format") != FORMAT || root.getInt("version") != 1 || iterations !in 1..2_000_000) {
                ReadResult.NotABackup
            } else {
                val base64 = Base64.getDecoder()
                val cipher = Cipher.getInstance(CIPHER)
                cipher.init(
                    Cipher.DECRYPT_MODE,
                    key(passphrase, base64.decode(root.getString("salt")), iterations),
                    GCMParameterSpec(TAG_BITS, base64.decode(root.getString("iv")))
                )
                val body = JSONObject(String(cipher.doFinal(base64.decode(root.getString("data")))))
                val layouts = body.getJSONObject("layouts")
                ReadResult.Success(
                    LauncherBackup(
                        LauncherSettings.fromJson(body.getJSONObject("settings")),
                        LayoutKey.entries.filter { layouts.has(it.id) }
                            .associateWith { LayoutState.fromJson(layouts.getJSONObject(it.id)) },
                        body.getJSONObject("appState")
                    )
                )
            }
        } catch (_: AEADBadTagException) {
            ReadResult.WrongPassphrase
        } catch (_: JSONException) {
            ReadResult.NotABackup
        } catch (_: IllegalArgumentException) {
            ReadResult.NotABackup
        } catch (_: GeneralSecurityException) {
            ReadResult.NotABackup
        }

        private fun key(passphrase: CharArray, salt: ByteArray, iterations: Int) = SecretKeySpec(
            SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256")
                .generateSecret(PBEKeySpec(passphrase, salt, iterations, 256)).encoded,
            "AES"
        )
    }
}
