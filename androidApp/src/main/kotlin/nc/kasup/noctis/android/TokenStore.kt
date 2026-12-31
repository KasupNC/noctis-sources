package nc.kasup.noctis.android

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * L'accès GitHub, chiffré par une clé que le téléphone ne donne pas. Le fichier est hors de
 * toute sauvegarde et de tout transfert ; Noctis ne l'écrit jamais ailleurs.
 */
class TokenStore(context: Context) {
    private val file = File(context.noBackupFilesDir, "acces-github")

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(
                KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                    .setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build(),
            )
            generateKey()
        }
    }

    /** Rien si aucun accès n'est gardé, ou si la clé du téléphone a changé : il faut alors le saisir à nouveau. */
    fun read(): String? = runCatching {
        if (!file.exists()) return null
        val bytes = file.readBytes()
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 0, IV))
        cipher.doFinal(bytes, IV, bytes.size - IV).decodeToString()
    }.getOrNull()

    fun write(token: String) {
        val cipher = Cipher.getInstance(MODE)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        file.writeBytes(cipher.iv + cipher.doFinal(token.encodeToByteArray()))
    }

    fun clear() { file.delete() }

    private companion object {
        const val ALIAS = "acces-github"
        const val MODE = "AES/GCM/NoPadding"
        const val IV = 12
    }
}
