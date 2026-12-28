package es.upm.tfg.app.ui;

import java.util.function.Consumer;

import android.app.Activity;

import com.google.android.material.chip.Chip;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.DialogoFelicitarBinding;

/**
 * «Felicítale»: el adulto elige una frase hecha (orgullo, esfuerzo, ánimo, plan juntos) o escribe la
 * suya, de hasta 140 caracteres. Tocar una frase la copia al campo, para poder retocarla. Lo usan la
 * tarjeta «Para celebrar» del inicio y la ficha del hijo.
 */
final class Felicitar {

    private Felicitar() {
    }

    static void pedir(Activity a, String nombre, Consumer<String> enviar) {
        DialogoFelicitarBinding d = DialogoFelicitarBinding.inflate(a.getLayoutInflater());
        Ayuda.marcar(d.explicacion, a.getString(R.string.felicitar_explicacion, nombre));
        for (String frase : a.getResources().getStringArray(R.array.frases_felicitar)) {
            Chip chip = new Chip(a);
            chip.setText(frase);
            chip.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_LabelLarge);
            chip.setEnsureMinTouchTargetSize(true); // 48 dp para tocarla bien aunque se vea más baja
            chip.setCheckable(true);
            chip.setOnClickListener(v -> {
                d.texto.setText(frase);
                d.texto.setSelection(frase.length());
                d.campo.setError(null);
            });
            d.frases.addView(chip);
        }
        MaterialAlertDialogBuilder constructor = new MaterialAlertDialogBuilder(a)
                .setTitle(a.getString(R.string.felicitar_titulo, nombre))
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.felicitar_enviar, null);
        Dialogos.aceptarSiValido(constructor.show(), () -> {
            String texto = AccesoAdultoActivity.texto(d.texto.getText());
            d.campo.setError(texto.isEmpty() ? a.getString(R.string.felicitar_falta) : null);
            if (texto.isEmpty()) {
                return false;
            }
            enviar.accept(texto);
            return true;
        });
    }

    /** Al enviar una felicitación, el adulto también lo celebra: confeti y la misma fiesta que oirá el hijo. */
    static void celebrarEnvio(Activity a) {
        Sonidos.tocar(a, Sonidos.APLAUSO);
        Confeti.lanzar(a);
    }
}
