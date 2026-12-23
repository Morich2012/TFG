package es.upm.tfg.app.ui;

import android.app.Activity;
import android.text.InputType;
import android.widget.Toast;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;
import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Política de privacidad (RNF-05/06) y derecho de supresión (RGPD art. 17). Se abre desde el
 * registro y desde el menú de las pantallas principales. Al administrador de la familia le añade
 * «Borrar la familia», que pide escribir BORRAR para que no se haga por error.
 */
final class Privacidad {

    private Privacidad() {
    }

    static void mostrar(Activity a) {
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.privacidad_titulo)
                .setMessage(a.getText(R.string.privacidad_texto))
                .setPositiveButton(R.string.aceptar, null);
        AlmacenTokens.SesionGuardada s = Navegacion.app(a).almacen().sesion();
        if (s != null && "ADULTO_ADMIN".equals(s.rol)) {
            dialogo.setNeutralButton(R.string.privacidad_borrar, (d, w) -> confirmarBorrado(a, s.familiaId));
        }
        dialogo.show();
    }

    private static void confirmarBorrado(Activity a, long familiaId) {
        TextInputLayout campo = new TextInputLayout(a);
        TextInputEditText texto = new TextInputEditText(campo.getContext());
        texto.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS);
        campo.setHint(R.string.borrar_familia_pista);
        campo.addView(texto);
        int margen = Math.round(24 * a.getResources().getDisplayMetrics().density);
        campo.setPadding(margen, 0, margen, 0);
        AlertDialog d = new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.borrar_familia_titulo)
                .setMessage(R.string.borrar_familia_texto)
                .setView(campo)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.privacidad_borrar, null)
                .show();
        Dialogos.aceptarSiValido(d, () -> {
            String escrito = texto.getText() == null ? "" : texto.getText().toString().strip();
            if (!a.getString(R.string.borrar_familia_palabra).equals(escrito)) {
                campo.setError(a.getString(R.string.borrar_familia_no_coincide));
                return false;
            }
            borrar(a, familiaId);
            return true;
        });
    }

    private static void borrar(Activity a, long familiaId) {
        ClienteApi cliente = Navegacion.app(a).cliente();
        cliente.enviar(cliente.api().borrarFamilia(familiaId), new ClienteApi.Resultado<Void>() {
            @Override
            public void ok(Void nada) {
                Toast.makeText(a, R.string.familia_borrada, Toast.LENGTH_LONG).show();
                Navegacion.volverAlInicio(a, false);
            }

            @Override
            public void error(ErrorApi e) {
                Toast.makeText(a, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
    }
}
