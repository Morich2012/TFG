package es.upm.tfg.app.ui;

import java.util.function.BooleanSupplier;
import java.util.function.Consumer;
import java.util.function.Function;

import android.app.Activity;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.View;

import androidx.appcompat.app.AlertDialog;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.DialogoCantidadBinding;

/** Diálogos que se repiten en la tienda y las huchas. */
final class Dialogos {

    private Dialogos() {
    }

    static void informar(Activity a, String titulo, String mensaje) {
        Ayuda.marcar(new MaterialAlertDialogBuilder(a).setTitle(titulo).setMessage(mensaje)
                .setPositiveButton(R.string.aceptar, null).show());
    }

    static void confirmar(Activity a, String titulo, String mensaje, String textoSi, Runnable si) {
        Ayuda.marcar(new MaterialAlertDialogBuilder(a).setTitle(titulo).setMessage(mensaje)
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(textoSi, (d, w) -> si.run())
                .show());
    }

    /**
     * Pide una cantidad de monedas. {@code ayuda} explica en vivo lo que significa la cantidad
     * escrita (p. ej. cuántos euros son); puede ser null. El botón neutro es opcional.
     */
    static void pedirCantidad(Activity a, String titulo, String explicacion, Function<Long, String> ayuda,
            String textoSi, Consumer<Long> si, String textoNeutro, Runnable neutro) {
        DialogoCantidadBinding vista = DialogoCantidadBinding.inflate(a.getLayoutInflater());
        CampoEuros.poner(vista.campo);
        vista.explicacion.setVisibility(explicacion == null ? View.GONE : View.VISIBLE);
        Ayuda.marcar(vista.explicacion, explicacion);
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
                .setPositiveButton(textoSi, null);
        if (textoNeutro != null) {
            b.setNeutralButton(textoNeutro, (d, w) -> neutro.run());
        }
        aceptarSiValido(b.show(), () -> {
            long n = numero(vista.cantidad.getText());
            vista.campo.setError(n > 0 ? null : a.getString(R.string.falta_cantidad));
            if (n > 0) {
                si.accept(n);
            }
            return n > 0;
        });
    }

    /**
     * Sustituye el botón Aceptar de un diálogo ya mostrado para que no se cierre si los datos no son
     * válidos: {@code aceptar} marca los campos con error y devuelve false, y el diálogo sigue abierto.
     */
    static void aceptarSiValido(AlertDialog dialogo, BooleanSupplier aceptar) {
        dialogo.getButton(AlertDialog.BUTTON_POSITIVE).setOnClickListener(v -> {
            if (aceptar.getAsBoolean()) {
                dialogo.dismiss();
            }
        });
    }

    static long numero(CharSequence texto) {
        try {
            return texto == null ? 0 : Long.parseLong(texto.toString().trim());
        } catch (NumberFormatException e) {
            return 0;
        }
    }
}
