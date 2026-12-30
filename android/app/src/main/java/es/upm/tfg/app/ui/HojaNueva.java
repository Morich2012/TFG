package es.upm.tfg.app.ui;

import android.content.Context;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.FilaSugerenciaBinding;
import es.upm.tfg.app.databinding.HojaNuevaBinding;

/**
 * La hoja de «Nueva tarea» y «Nuevo premio»: un botón grande para hacer la propia y, debajo, las
 * que ya vienen hechas, por grupos, con lo que pagan o cuestan. Sustituye al botón aparte «Desde
 * plantilla», que en la prueba con una familia no se entendía.
 */
final class HojaNueva {

    /** Una opción ya hecha: el grupo (título de sección), su dibujo y lo que pasa al tocarla. */
    static final class Opcion {
        final String grupo;
        final String nombre;
        final String detalle;
        @DrawableRes
        final int dibujo;
        /** Colores del icono y de su círculo; 0 si el dibujo ya tiene sus colores. */
        final int color;
        final int fondo;
        final Runnable alElegir;

        Opcion(String grupo, String nombre, String detalle, @DrawableRes int dibujo, int color, int fondo,
               Runnable alElegir) {
            this.grupo = grupo;
            this.nombre = nombre;
            this.detalle = detalle;
            this.dibujo = dibujo;
            this.color = color;
            this.fondo = fondo;
            this.alElegir = alElegir;
        }
    }

    private HojaNueva() {
    }

    static void mostrar(Context c, @StringRes int titulo, @StringRes int propia, List<Opcion> opciones,
                        Runnable alHacerPropia) {
        BottomSheetDialog hoja = new BottomSheetDialog(c);
        HojaNuevaBinding v = HojaNuevaBinding.inflate(LayoutInflater.from(c));
        v.titulo.setText(titulo);
        v.propia.setText(propia);
        v.propia.setOnClickListener(x -> {
            hoja.dismiss();
            alHacerPropia.run();
        });
        v.oElige.setText(R.string.nueva_o_elige);
        v.oElige.setVisibility(opciones.isEmpty() ? View.GONE : View.VISIBLE);
        String grupo = null;
        for (Opcion o : opciones) {
            if (o.grupo != null && !o.grupo.equals(grupo)) {
                grupo = o.grupo;
                TextView t = new TextView(c);
                t.setText(grupo);
                t.setTextAppearance(com.google.android.material.R.style.TextAppearance_Material3_TitleSmall);
                androidx.core.view.ViewCompat.setAccessibilityHeading(t, true);
                t.setPadding(0, Math.round(14 * c.getResources().getDisplayMetrics().density), 0, 0);
                v.opciones.addView(t);
            }
            FilaSugerenciaBinding f = FilaSugerenciaBinding.inflate(LayoutInflater.from(c), v.opciones, false);
            f.icono.setImageResource(o.dibujo);
            if (o.color != 0) {
                f.icono.setBackgroundResource(R.drawable.fondo_circulo_blanco);
                f.icono.setImageTintList(android.content.res.ColorStateList.valueOf(c.getColor(o.color)));
                f.icono.setBackgroundTintList(android.content.res.ColorStateList.valueOf(c.getColor(o.fondo)));
            }
            f.nombre.setText(o.nombre);
            f.detalle.setText(o.detalle);
            f.getRoot().setContentDescription(o.nombre + ", " + o.detalle);
            f.getRoot().setOnClickListener(x -> {
                hoja.dismiss();
                o.alElegir.run();
            });
            v.opciones.addView(f.getRoot());
        }
        hoja.setContentView(v.getRoot());
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.show();
    }

    /** Ordena por grupo conservando el orden de dentro de cada uno (el del servidor). */
    static List<Opcion> agrupadas(List<Opcion> opciones) {
        List<String> grupos = new ArrayList<>();
        for (Opcion o : opciones) {
            if (!grupos.contains(o.grupo)) {
                grupos.add(o.grupo);
            }
        }
        List<Opcion> r = new ArrayList<>();
        for (String g : grupos) {
            for (Opcion o : opciones) {
                if (g == null ? o.grupo == null : g.equals(o.grupo)) {
                    r.add(o);
                }
            }
        }
        return r;
    }
}
