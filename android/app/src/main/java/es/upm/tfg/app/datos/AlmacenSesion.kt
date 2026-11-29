package es.upm.tfg.app.datos

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Guarda la sesión entre aperturas de la app. El token de refresco va cifrado con una clave AES
 * del Android Keystore, que no sale del dispositivo (RNF-01). El token de acceso no se guarda:
 * dura 15 minutos y se renueva con el de refresco.
 *
 * Pendiente (según el diseño): exigir la huella o el PIN para usar la clave en el móvil del hijo.
 */
class AlmacenSesion(contexto: Context) {

    data class Guardada(val tokenRefresco: String, val familiaId: Long, val miembroId: Long)

    private val preferencias = contexto.getSharedPreferences("sesion", Context.MODE_PRIVATE)

    fun leer(): Guardada? {
        val cifrado = preferencias.getString(CLAVE_TOKEN, null) ?: return null
        val token = runCatching { descifrar(cifrado) }.getOrNull()
        if (token == null) {
            // La clave del Keystore ya no sirve (por ejemplo, tras reinstalar): se descarta.
            borrar()
            return null
        }
        return Guardada(token, preferencias.getLong("familiaId", 0), preferencias.getLong("miembroId", 0))
    }

    fun guardar(sesion: Sesion) {
        preferencias.edit()
            .putString(CLAVE_TOKEN, cifrar(sesion.tokenRefresco))
            .putLong("familiaId", sesion.familiaId)
            .putLong("miembroId", sesion.miembro.id)
            .apply()
    }

    fun borrar() {
        preferencias.edit().clear().apply()
    }

    private fun clave(): SecretKey {
        val almacen = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (almacen.getEntry(ALIAS, null) as? KeyStore.SecretKeyEntry)?.let { return it.secretKey }
        val generador = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generador.init(
            KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build(),
        )
        return generador.generateKey()
    }

    private fun cifrar(texto: String): String {
        val cifrador = Cipher.getInstance(TRANSFORMACION).apply { init(Cipher.ENCRYPT_MODE, clave()) }
        val datos = cifrador.iv + cifrador.doFinal(texto.toByteArray(Charsets.UTF_8))
        return Base64.encodeToString(datos, Base64.NO_WRAP)
    }

    private fun descifrar(base64: String): String {
        val datos = Base64.decode(base64, Base64.NO_WRAP)
        val cifrador = Cipher.getInstance(TRANSFORMACION)
        cifrador.init(Cipher.DECRYPT_MODE, clave(), GCMParameterSpec(128, datos, 0, IV))
        return String(cifrador.doFinal(datos, IV, datos.size - IV), Charsets.UTF_8)
    }

    private companion object {
        const val KEYSTORE = "AndroidKeyStore"
        const val ALIAS = "tfg-sesion"
        const val TRANSFORMACION = "AES/GCM/NoPadding"
        const val IV = 12
        const val CLAVE_TOKEN = "tokenRefresco"
    }
}
