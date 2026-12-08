package es.upm.tfg.app.ui;

import java.util.function.Consumer;
import java.util.function.Function;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.DialogoCantidadBinding;

/** Diálogos que se repiten en la tienda y las huchas. */
final class Dialogos {

    private Dialogos() {
    }

    static void informar(Activity a, String titulo, String mensaje) {
        new MaterialAlertDialogBuilder(a).setTitle(titulo).setMessage(mensaje)
                .setPositiveButton(R.string.aceptar, null).show();
    }

    static void confirmar(Activity a, String titulo, String mensaje, String textoSi, Runnable si) {
        new MaterialAlertDialogBuilder(a).setTitle(titulo).setMessage(mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(textoSi, (d, w) -> si.run())
                .show();
    }

    /**
     * Pide una cantidad de monedas. {@code ayuda} explica en vivo lo que significa la cantidad
     * escrita (p. ej. cuántos euros son); puede ser null. El botón neutro es opcional.
     */
    static void pedirCantidad(Activity a, String titulo, String explicacion, Function<Long, String> ayuda,
            String textoSi, Consumer<Long> si, String textoNeutro, Runnable neutro) {
        DialogoCantidadBinding vista = DialogoCantidadBinding.inflate(a.getLayoutInflater());
        vista.explicacion.setVisibility(explicacion == null ? View.GONE : View.VISIBLE);
        vista.explicacion.setText(explicacion);
        if (ayuda != null) {
            vista.cantidad.addTextChangedListener(new TextWatcher() {
                @Override
                public void beforeTextChanged(CharSequence s, int i, int c, int d) {
                }

                @Override
                public void onTextChanged(CharSequence s, int i, int c, int d) {
                }

                @Override
                public void afterTextChanged(Editable s) {
                    long n = numero(s);
                    vista.campo.setHelperText(n > 0 ? ayuda.apply(n) : null);
                }
            });
        }
        MaterialAlertDialogBuilder b = new MaterialAlertDialogBuilder(a).setTitle(titulo).setView(vista.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(textoSi, (d, w) -> {
                    long n = numero(vista.cantidad.getText());
                    if (n > 0) {
                        si.accept(n);
                    }
                });
        if (textoNeutro != null) {
            b.setNeutralButton(textoNeutro, (d, w) -> neutro.run());
        }
        b.show();
    }

    static long numero(CharSequence texto) {
        try {
            return texto == null ? 0 : Long.parseLong(texto.toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
