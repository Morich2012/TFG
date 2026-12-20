package es.upm.tfg.app.ui;

import androidx.appcompat.app.AppCompatActivity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.DialogoHijoBinding;

/**
 * Diálogo de alta de un hijo, desde el inicio o desde Familia: nombre, año de nacimiento
 * (opcional; no se guarda la fecha completa), su animal y el consentimiento del adulto para tratar
 * los datos del menor, que el servidor exige.
 */
final class AltaHijo {

    /** Los mismos límites que valida el servidor (AltaHijoPeticion). */
    private static final int ANIO_MINIMO = 2005;
    private static final int ANIO_MAXIMO = 2022;

    interface AlAnadir {
        void anadir(String nombre, Integer anio, String avatar);
    }

    private AltaHijo() {
    }

    static void pedir(AppCompatActivity a, AlAnadir alAnadir) {
        DialogoHijoBinding d = DialogoHijoBinding.inflate(a.getLayoutInflater());
        SelectorAvatar avatar = new SelectorAvatar(d.avatares.rejilla, Avatares.POR_DEFECTO);
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.anadir_hijo)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.anadir, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nombre = AccesoAdultoActivity.texto(d.nombre.getText());
            String textoAnio = AccesoAdultoActivity.texto(d.anio.getText());
            Integer anio = textoAnio.isEmpty() ? null : (int) Dialogos.numero(textoAnio);
            boolean anioValido = anio == null || (anio >= ANIO_MINIMO && anio <= ANIO_MAXIMO);
            d.campoNombre.setError(nombre.isEmpty() ? a.getString(R.string.falta_nombre) : null);
            d.campoAnio.setError(anioValido ? null : a.getString(R.string.anio_nacimiento_ayuda));
            d.consentimiento.setError(d.consentimiento.isChecked() ? null : a.getString(R.string.falta_consentimiento));
            if (nombre.isEmpty() || !anioValido || !d.consentimiento.isChecked()) {
                return false;
            }
            alAnadir.anadir(nombre, anio, avatar.codigo());
            return true;
        });
    }
}
