package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.LayoutInflater;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import es.upm.tfg.app.R;

/**
 * Pantalla vacía: la ardilla explica, en un bocadillo, por qué no hay nada y qué se puede hacer.
 * Se usa en los layouts en lugar de un TextView suelto, con el mismo {@code android:text}.
 */
public class Vacio extends LinearLayout {

    private final ImageView ardilla;
    private final TextView texto;

    public Vacio(Context context, AttributeSet attrs) {
        super(context, attrs);
        LayoutInflater.from(context).inflate(R.layout.vista_vacio, this, true);
        ardilla = findViewById(R.id.vacio_ardilla);
        texto = findViewById(R.id.vacio_texto);
        if (!isInEditMode()) {
            ardilla.setImageResource(Ardilla.dibujo());
            ArdillaViva.dar(ardilla, true);
        }
        TypedArray a = context.obtainStyledAttributes(attrs, new int[]{android.R.attr.text});
        try {
            texto.setText(a.getText(0));
        } finally {
            a.recycle();
        }
    }

    public void setText(CharSequence t) {
        texto.setText(t);
    }

    /** El texto con las palabras del glosario marcadas con «?» (ver {@link Ayuda}). */
    void marcar(CharSequence t) {
        Ayuda.marcar(texto, t);
    }

    public void setText(int recurso) {
        texto.setText(recurso);
    }

    /** Dibuja la ardilla de la etapa del hijo (sin dato, la primera). */
    public void setEtapa(Integer etapa) {
        ardilla.setImageResource(Ardilla.dibujo(etapa));
    }
}
