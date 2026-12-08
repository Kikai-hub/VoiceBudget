package com.voicebudget.presentation.security

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyPermanentlyInvalidatedException
import android.security.keystore.KeyProperties
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey

/**
 * Keystore key that only works right after a strong biometric check. Unlock requires the
 * prompt's CryptoObject to actually use this key, so a hooked/forged "success" callback without
 * a real authentication can't open the app. Enrolling a new fingerprint/face invalidates the key
 * ([setInvalidatedByBiometricEnrollment]); the user then has to unlock with the PIN and turn
 * biometrics on again.
 */
object BiometricKeyManager {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val KEY_ALIAS = "voicebudget_biometric_unlock"
    private const val TRANSFORMATION = "AES/GCM/NoPadding"

    sealed interface CipherResult {
        data class Ready(val cipher: Cipher) : CipherResult

        /** Biometric enrollment changed since the key was made; the key has been deleted. */
        data object Invalidated : CipherResult
        data object Unavailable : CipherResult
    }

    fun isStrongBiometricAvailable(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_SUCCESS

    /** Sensor is fine but no fingerprint/face is enrolled yet — the user can fix that in system settings. */
    fun needsEnrollment(context: Context): Boolean =
        BiometricManager.from(context).canAuthenticate(BIOMETRIC_STRONG) == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED

    /** Creates the key if needed; call when the user turns biometric unlock on. */
    fun ensureKey(): Boolean = runCatching { getOrCreateKey() }.isSuccess

    fun deleteKey() {
        runCatching { keyStore().deleteEntry(KEY_ALIAS) }
    }

    fun createCipher(): CipherResult = try {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, getOrCreateKey())
        CipherResult.Ready(cipher)
    } catch (e: KeyPermanentlyInvalidatedException) {
        deleteKey()
        CipherResult.Invalidated
    } catch (e: Exception) {
        CipherResult.Unavailable
    }

    /** True if the authenticated cipher really works — i.e. a genuine biometric check happened. */
    fun verifyAuthenticatedCipher(cipher: Cipher?): Boolean =
        cipher != null && runCatching { cipher.doFinal(ByteArray(16)) }.isSuccess

    private fun keyStore(): KeyStore = KeyStore.getInstance(KEYSTORE).apply { load(null) }

    private fun getOrCreateKey(): SecretKey {
        (keyStore().getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(KEY_ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setUserAuthenticationRequired(true)
                .setInvalidatedByBiometricEnrollment(true)
                .build(),
        )
        return generator.generateKey()
    }
}
