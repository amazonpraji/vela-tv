package dev.velatv.app.data

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Encrypts the small pieces of sensitive local data Vela TV keeps on the device (playlist URLs,
 * Xtream usernames and passwords, favourites and recent channels, which are stream URLs that can
 * embed credentials) with an AES-256-GCM key stored in the Android Keystore.
 *
 * The key never leaves the Keystore and cannot be exported, so the SharedPreferences files are
 * useless to anyone who copies them off the device. A fresh random IV is used for every value.
 * Sealed values look like "v1:<base64 iv>:<base64 ciphertext+tag>".
 */
object KeystoreCipher {

    const val PREFIX = "v1:"

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "vela_secure_store"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"
    private const val TAG_BITS = 128

    @Synchronized
    private fun secretKey(): SecretKey {
        val keyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (keyStore.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build(),
        )
        return generator.generateKey()
    }

    /** Encrypts [plaintext] and returns a self-describing "v1:<iv>:<ciphertext>" token. */
    fun seal(plaintext: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, secretKey())
        val ciphertext = cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8))
        val iv = Base64.encodeToString(cipher.iv, Base64.NO_WRAP)
        val body = Base64.encodeToString(ciphertext, Base64.NO_WRAP)
        return "$PREFIX$iv:$body"
    }

    /**
     * Decrypts a token created by [seal]. Returns null when the value is missing, was not sealed
     * by this helper, was tampered with, or the Keystore key no longer exists.
     */
    fun open(sealed: String?): String? {
        if (sealed.isNullOrEmpty() || !sealed.startsWith(PREFIX)) return null
        return try {
            val parts = sealed.removePrefix(PREFIX).split(':')
            if (parts.size != 2) return null
            val iv = Base64.decode(parts[0], Base64.NO_WRAP)
            val body = Base64.decode(parts[1], Base64.NO_WRAP)
            val cipher = Cipher.getInstance(TRANSFORMATION)
            cipher.init(Cipher.DECRYPT_MODE, secretKey(), GCMParameterSpec(TAG_BITS, iv))
            String(cipher.doFinal(body), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }
}
