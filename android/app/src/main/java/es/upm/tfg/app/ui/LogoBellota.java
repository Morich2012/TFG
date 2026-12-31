package es.upm.tfg.app.ui;

import android.graphics.drawable.Drawable;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;

import com.google.android.material.button.MaterialButton;

import es.upm.tfg.app.R;

/**
 * El logo de la bellota al lado de un número que son bellotas («+5», «40 / 100») y en los botones que
 * las mueven («Meter», «Sacar», «Aportar», «Enviar»): sin él, un «+5» suelto no dice qué es.
 */
final class LogoBellota {

    private LogoBellota() {
    }

    /** Pone (o quita) la bellota detrás del texto, del tamaño de la letra. */
    static void alLado(TextView v, boolean poner) {
        if (!poner) {
            v.setCompoundDrawablesRelative(null, null, null, null);
            return;
        }
        Drawable d = AppCompatResources.getDrawable(v.getContext(), R.drawable.ic_bellota);
        if (d == null) {
            return;
        }
        int lado = Math.round(v.getTextSize() * 1.05f);
        d.setBounds(0, 0, lado, lado);
        v.setCompoundDrawablesRelative(null, null, d, null);
        v.setCompoundDrawablePadding(Math.round(v.getTextSize() * 0.2f));
    }

    /** La bellota detrás del texto del botón, con su color (sin teñir). */
    static void enBoton(MaterialButton b, boolean poner) {
        if (!poner) {
            b.setIcon(null);
            return;
        }
        b.setIconResource(R.drawable.ic_bellota);
        b.setIconTint(null);
        b.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_END);
        b.setIconSize(Math.round(b.getTextSize() * 1.2f));
    }
}
