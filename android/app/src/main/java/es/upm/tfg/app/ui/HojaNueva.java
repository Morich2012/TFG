package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Context;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.TextView;

import androidx.annotation.DrawableRes;
import androidx.annotation.StringRes;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;
import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.DialogoPlantillaBinding;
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
        /** Al tocarla en «Editar mis plantillas» (V28): cambiar su nombre y su precio, o quitarla. */
        final Runnable alEditar;

        Opcion(String grupo, String nombre, String detalle, @DrawableRes int dibujo, int color, int fondo,
               Runnable alElegir, Runnable alEditar) {
            this.grupo = grupo;
            this.nombre = nombre;
            this.detalle = detalle;
            this.dibujo = dibujo;
            this.color = color;
            this.fondo = fondo;
            this.alElegir = alElegir;
            this.alEditar = alEditar;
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
        // «Editar mis plantillas»: tocar una ya no la usa, sino que la cambia o la quita.
        boolean[] editando = {false};
        v.editar.setOnClickListener(x -> {
            editando[0] = !editando[0];
            v.editar.setText(editando[0] ? R.string.plantillas_listo : R.string.plantillas_editar);
            v.editar.setIconResource(editando[0] ? R.drawable.ic_hecho : R.drawable.ic_editar);
            v.oElige.setText(editando[0] ? R.string.plantillas_editando : R.string.nueva_o_elige);
            v.comoAnadir.setVisibility(editando[0] ? View.VISIBLE : View.GONE);
            pintar(c, v, opciones, hoja, editando[0]);
        });
        pintar(c, v, opciones, hoja, false);
        hoja.setContentView(v.getRoot());
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.show();
    }

    private static void pintar(Context c, HojaNuevaBinding v, List<Opcion> opciones, BottomSheetDialog hoja,
                               boolean editando) {
        v.opciones.removeAllViews();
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
            f.lapiz.setVisibility(editando ? View.VISIBLE : View.GONE);
            f.getRoot().setContentDescription(editando ? c.getString(R.string.plantillas_cambiar, o.nombre)
                    : o.nombre + ", " + o.detalle);
            f.getRoot().setOnClickListener(x -> {
                hoja.dismiss();
                (editando ? o.alEditar : o.alElegir).run();
            });
            v.opciones.addView(f.getRoot());
        }
    }

    /**
     * Cambiar una de «Mis plantillas»: solo el nombre y el precio (en bellotas, o en euros si es
     * dinero real), o quitarla. {@code propia}: la ha añadido la familia y quitarla la borra; si es
     * del catálogo, solo deja de salir en esta familia.
     */
    static void editarPlantilla(Activity a, String nombre, long bellotas, Double euros, boolean propia,
                                java.util.function.Consumer<Dto.CambiosPlantilla> alGuardar, Runnable alQuitar) {
        DialogoPlantillaBinding d = DialogoPlantillaBinding.inflate(a.getLayoutInflater());
        d.explicacion.setText(propia ? R.string.plantilla_propia : R.string.plantilla_catalogo);
        d.nombre.setText(nombre);
        if (euros != null) {
            d.campoPrecio.setHint(R.string.plantilla_euros);
            d.tituloPrecio.setText(R.string.precio_cuanto_dinero);
            d.precio.setInputType(InputType.TYPE_CLASS_NUMBER | InputType.TYPE_NUMBER_FLAG_DECIMAL);
            d.precio.setText(String.format(Locale.ROOT, euros % 1 == 0 ? "%.0f" : "%.2f", euros));
        } else {
            d.campoPrecio.setHint(R.string.plantilla_bellotas);
            CampoEuros.titulo(d.tituloPrecio, R.string.precio_cuanto, R.string.precio_cuanto_euros);
            d.precio.setText(String.valueOf(bellotas));
            CampoEuros.poner(d.campoPrecio);
        }
        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(a)
                .setTitle(R.string.plantilla_titulo)
                .setView(d.getRoot())
                .setNeutralButton(R.string.plantilla_quitar, (x, y) -> Dialogos.confirmar(a,
                        a.getString(R.string.plantilla_quitar_pregunta, nombre),
                        a.getString(propia ? R.string.plantilla_quitar_propia : R.string.plantilla_quitar_catalogo),
                        a.getString(R.string.plantilla_quitar), alQuitar))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.guardar, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String nuevo = d.nombre.getText() == null ? "" : d.nombre.getText().toString().strip();
            d.campoNombre.setError(nuevo.isEmpty() ? a.getString(R.string.falta_nombre) : null);
            Dto.CambiosPlantilla c = new Dto.CambiosPlantilla();
            c.nombre = nuevo.equals(nombre) ? null : nuevo;
            if (euros != null) {
                double e = euros(d.precio.getText());
                d.campoPrecio.setError(e > 0 ? null : a.getString(R.string.falta_cantidad));
                if (nuevo.isEmpty() || e <= 0) {
                    return false;
                }
                c.precioEuros = e == euros ? null : e;
            } else {
                long b = Dialogos.numero(d.precio.getText());
                d.campoPrecio.setError(b > 0 ? null : a.getString(R.string.falta_cantidad));
                if (nuevo.isEmpty() || b <= 0) {
                    return false;
                }
                c.precio = b == bellotas ? null : b;
            }
            if (c.nombre != null || c.precio != null || c.precioEuros != null) {
                alGuardar.accept(c);
            }
            return true;
        });
    }

    private static double euros(CharSequence texto) {
        try {
            return texto == null ? 0 : Double.parseDouble(texto.toString().replace(',', '.').strip());
        } catch (NumberFormatException e) {
            return 0;
        }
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
