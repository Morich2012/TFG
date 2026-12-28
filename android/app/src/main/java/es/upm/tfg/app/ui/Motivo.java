package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.app.Activity;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.DialogoMotivoBinding;

/** Al devolver una tarea el servidor exige un motivo, que el hijo verá en su lista. */
final class Motivo {

    private Motivo() {
    }

    static void pedir(Activity actividad, Consumer<String> alDevolver) {
        DialogoMotivoBinding dialogo = DialogoMotivoBinding.inflate(actividad.getLayoutInflater());
        MaterialAlertDialogBuilder constructor = new MaterialAlertDialogBuilder(actividad)
                .setTitle(R.string.motivo_titulo)
                .setView(dialogo.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.devolver, null);
        Dialogos.aceptarSiValido(constructor.show(), () -> {
            String motivo = AccesoAdultoActivity.texto(dialogo.motivo.getText());
            dialogo.motivo.setError(motivo.isEmpty() ? actividad.getString(R.string.falta_motivo) : null);
            if (motivo.isEmpty()) {
                return false;
            }
            alDevolver.accept(motivo);
            return true;
        });
    }
}
