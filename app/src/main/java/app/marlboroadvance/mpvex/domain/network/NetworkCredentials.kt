package app.marlboroadvance.mpvex.domain.network

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import android.util.Log
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts network share passwords before they reach the database.
 *
 * The key lives in the Android keystore and never leaves it, so a copy of the
 * database file is useless on its own. Values written before this existed, or by a
 * path that does not encrypt, are stored as plain text; [decrypt] returns those
 * unchanged so an old row still connects instead of silently failing.
 */
object NetworkCredentials {
  private const val TAG = "NetworkCredentials"
  private const val PREFIX = "enc:v1:"
  private const val KEY_ALIAS = "mpvex_network_credentials"
  private const val TRANSFORMATION = "AES/GCM/NoPadding"
  private const val GCM_TAG_BITS = 128

  fun isEncrypted(stored: String): Boolean = stored.startsWith(PREFIX)

  fun encrypt(plain: String): String {
    if (plain.isEmpty() || isEncrypted(plain)) return plain
    return try {
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.ENCRYPT_MODE, secretKey())
      val body = cipher.doFinal(plain.toByteArray(Charsets.UTF_8))
      PREFIX +
        Base64.encodeToString(cipher.iv, Base64.NO_WRAP) +
        ":" +
        Base64.encodeToString(body, Base64.NO_WRAP)
    } catch (e: Exception) {
      // Storing the password in the clear is bad, but losing it breaks the share.
      Log.e(TAG, "Could not encrypt a network password", e)
      plain
    }
  }

  fun decrypt(stored: String): String {
    if (stored.isEmpty() || !isEncrypted(stored)) return stored
    return try {
      val parts = stored.removePrefix(PREFIX).split(":")
      if (parts.size != 2) return stored
      val iv = Base64.decode(parts[0], Base64.NO_WRAP)
      val body = Base64.decode(parts[1], Base64.NO_WRAP)
      val cipher = Cipher.getInstance(TRANSFORMATION)
      cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(GCM_TAG_BITS, iv))
      String(cipher.doFinal(body), Charsets.UTF_8)
    } catch (e: Exception) {
      // A keystore reset (restore to a new device, for example) makes old values
      // unreadable. Return them untouched so the user sees a failed login, not a crash.
      Log.e(TAG, "Could not decrypt a network password", e)
      stored
    }
  }

  private fun secretKey(): SecretKey {
    val keyStore = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
    (keyStore.getEntry(KEY_ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

    val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore")
    generator.init(
      KeyGenParameterSpec
        .Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
        .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
        .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
        .build(),
    )
    return generator.generateKey()
  }
}
