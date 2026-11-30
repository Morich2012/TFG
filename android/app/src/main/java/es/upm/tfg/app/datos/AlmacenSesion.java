package es.upm.tfg.app.datos;

import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.KeyStore;

import javax.crypto.Cipher;
import javax.crypto.KeyGenerator;
import javax.crypto.SecretKey;
import javax.crypto.spec.GCMParameterSpec;

import android.content.Context;
import android.content.SharedPreferences;
import android.security.keystore.KeyGenParameterSpec;
import android.security.keystore.KeyProperties;
import android.util.Base64;

/**
 * Guarda la sesión en el móvil. El token de refresco da acceso a la cuenta, así que se cifra con
 * AES-GCM y una clave que vive en el Android Keystore: la clave no sale nunca del sistema, y
 * copiar el fichero de preferencias a otro móvil no sirve. El token de acceso no se guarda.
 *
 * <p>Pendiente: pedir la huella o el PIN para usar la clave (setUserAuthenticationRequired).</p>
 */
public class AlmacenSesion implements AlmacenTokens {

    private static final String ALIAS = "tfg-sesion";
    private static final String KEYSTORE = "AndroidKeyStore";

    private final SharedPreferences prefs;

    public AlmacenSesion(Context contexto) {
        this.prefs = contexto.getSharedPreferences("sesion", Context.MODE_PRIVATE);
    }

    @Override
    public String tokenRefresco() {
        String cifrado = prefs.getString("refresco", null);
        String iv = prefs.getString("iv", null);
        if (cifrado == null || iv == null) {
            return null;
        }
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, clave(), new GCMParameterSpec(128, Base64.decode(iv, Base64.NO_WRAP)));
            return new String(c.doFinal(Base64.decode(cifrado, Base64.NO_WRAP)), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException | IllegalArgumentException e) {
            borrar(); // clave borrada o datos dañados: se vuelve a entrar
            return null;
        }
    }

    @Override
    public SesionGuardada sesion() {
        if (!prefs.contains("familiaId")) {
            return null;
        }
        return new SesionGuardada(prefs.getLong("familiaId", 0), prefs.getLong("miembroId", 0),
                prefs.getString("rol", null), prefs.getString("nombre", ""));
    }

    @Override
    public void guardar(Dto.Sesion s) {
        try {
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, clave());
            byte[] cifrado = c.doFinal(s.tokenRefresco.getBytes(StandardCharsets.UTF_8));
            prefs.edit()
                    .putString("refresco", Base64.encodeToString(cifrado, Base64.NO_WRAP))
                    .putString("iv", Base64.encodeToString(c.getIV(), Base64.NO_WRAP))
                    .putLong("familiaId", s.familiaId)
                    .putLong("miembroId", s.miembro.id)
                    .putString("rol", s.miembro.rol)
                    .putString("nombre", s.miembro.nombre)
                    .apply();
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("No se pudo cifrar la sesión", e);
        }
    }

    @Override
    public void borrar() {
        prefs.edit().clear().apply();
    }

    private static SecretKey clave() throws GeneralSecurityException {
        try {
            KeyStore ks = KeyStore.getInstance(KEYSTORE);
            ks.load(null);
            if (ks.containsAlias(ALIAS)) {
                return ((KeyStore.SecretKeyEntry) ks.getEntry(ALIAS, null)).getSecretKey();
            }
        } catch (java.io.IOException e) {
            throw new GeneralSecurityException(e);
        }
        KeyGenerator g = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE);
        g.init(new KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT | KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build());
        return g.generateKey();
    }
}
