package com.example.vault

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

interface VaultKeyWrapper {
    fun wrapDek(dek: ByteArray): Pair<String, String>
    fun unwrapDek(wrappedBase64: String, ivBase64: String): ByteArray
}

/**
 * Protects the Vault's 256-bit Data Encryption Key (DEK) using a hardware-backed
 * Android Keystore AES-256-GCM Key Encryption Key (KEK).
 * Keystore keys never leave the device and do not survive app uninstall or factory reset.
 */
class AndroidKeystoreKeyWrapper(
    private val keyAlias: String = "backups_masters_vault_kek_v1"
) : VaultKeyWrapper {

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val TRANSFORMATION = "AES/GCM/NoPadding"
    }

    private fun getOrCreateKeystoreKey(): SecretKey {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val existing = keyStore.getKey(keyAlias, null) as? SecretKey
        if (existing != null) return existing

        val keyGenerator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        val spec = KeyGenParameterSpec.Builder(
            keyAlias,
            KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
        )
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .setRandomizedEncryptionRequired(true)
            .build()
        keyGenerator.init(spec)
        return keyGenerator.generateKey()
    }

    override fun wrapDek(dek: ByteArray): Pair<String, String> {
        val kek = getOrCreateKeystoreKey()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, kek)
        val ciphertext = cipher.doFinal(dek)
        val iv = cipher.iv
        return Base64.encodeToString(ciphertext, Base64.NO_WRAP) to
            Base64.encodeToString(iv, Base64.NO_WRAP)
    }

    override fun unwrapDek(wrappedBase64: String, ivBase64: String): ByteArray {
        val kek = getOrCreateKeystoreKey()
        val ciphertext = Base64.decode(wrappedBase64, Base64.NO_WRAP)
        val iv = Base64.decode(ivBase64, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, kek, GCMParameterSpec(128, iv))
        return cipher.doFinal(ciphertext)
    }
}
