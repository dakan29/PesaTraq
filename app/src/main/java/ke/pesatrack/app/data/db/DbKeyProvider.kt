package ke.pesatrack.app.data.db

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import java.security.KeyStore
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

private val Context.databaseKeyStore by preferencesDataStore(name = "database_key")

class DbKeyProvider(private val context: Context) {
    private val mutex = Mutex()

    suspend fun passphrase(): ByteArray = mutex.withLock {
        val key = stringPreferencesKey(WRAPPED_KEY)
        val preferences = context.databaseKeyStore.data.first()
        val saved = preferences[key]
        if (saved != null) return@withLock unwrap(Base64.decode(saved, Base64.NO_WRAP))

        val generated = ByteArray(32).also(SecureRandom()::nextBytes)
        val wrapped = Base64.encodeToString(wrap(generated), Base64.NO_WRAP)
        context.databaseKeyStore.edit { values ->
            val existing = values[key]
            if (existing == null) values[key] = wrapped
        }
        val stored = context.databaseKeyStore.data.first()[key]
            ?: error("Unable to persist the encrypted database key")
        generated.fill(0)
        unwrap(Base64.decode(stored, Base64.NO_WRAP))
    }

    private fun wrap(value: ByteArray): ByteArray {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, keystoreKey())
        val encrypted = cipher.doFinal(value)
        return cipher.iv + encrypted
    }

    private fun unwrap(value: ByteArray): ByteArray {
        require(value.size > IV_LENGTH) { "Encrypted database key is invalid" }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        val iv = value.copyOfRange(0, IV_LENGTH)
        cipher.init(Cipher.DECRYPT_MODE, keystoreKey(), GCMParameterSpec(TAG_BITS, iv))
        return cipher.doFinal(value, IV_LENGTH, value.size - IV_LENGTH)
    }

    @Synchronized
    private fun keystoreKey(): SecretKey {
        val store = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (store.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private companion object {
        const val WRAPPED_KEY = "wrapped_database_key"
        const val KEY_ALIAS = "pesatrack_database_key"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val IV_LENGTH = 12
        const val TAG_BITS = 128
    }
}
