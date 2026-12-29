package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.res.ColorStateList;
import android.graphics.drawable.GradientDrawable;
import android.view.LayoutInflater;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

import androidx.core.content.ContextCompat;
import androidx.core.view.ViewCompat;
import androidx.core.view.WindowInsetsCompat;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.HojaCompraBinding;
import es.upm.tfg.app.databinding.ItemMontonBinding;
import es.upm.tfg.app.databinding.ItemPegatinaBinding;

/**
 * La pausa antes de comprar, de suscribirse o de darse de baja en la tienda del hijo, en una hoja que sube desde abajo y
 * se entiende de un vistazo: el premio en grande con su precio, unos montones de bellotas (lo que tiene
 * ahora y lo que le quedaría, o lo que suma una suscripción a la semana, al mes y al año; los números
 * se mueven hasta su valor y el montón bota; al darse de baja, lo que se ahorra), una pegatina de color por cada cosa que conviene pensar y
 * la pregunta («¿lo necesitas o solo te apetece?», compra impulsiva) con el botón para seguir y el de
 * pensárselo. También sirve de aviso con un solo botón (recién suscrito).
 */
final class HojaCompra {

    /** Un aviso: icono, color de fondo, frase corta y otra más pequeña debajo (o null). */
    static final class Pegatina {
        final int icono;
        final int color;
        final String titulo;
        final String detalle;

        Pegatina(int icono, int color, String titulo, String detalle) {
            this.icono = icono;
            this.color = color;
            this.titulo = titulo;
            this.detalle = detalle;
        }
    }

    /** Un montón de la hoja: su número va de {@code desde} a {@code hasta} al abrir la hoja (iguales, quieto). */
    static final class Columna {
        final long desde;
        final long hasta;
        final String etiqueta;
        /** Color del número: R.color.tinta, o acento/bien para el que importa. */
        final int color;

        Columna(long desde, long hasta, String etiqueta, int color) {
            this.desde = desde;
            this.hasta = hasta;
            this.etiqueta = etiqueta;
            this.color = color;
        }
    }

    /** Lo que se enseña; {@code pensar} null si no puede apuntarlo en su lista (el botón solo cierra). */
    static final class Datos {
        String nombre;
        int icono;
        String precio;
        /** Encima de los montones (p. ej. «Lo que te ahorras»), o null. */
        String tituloMontones;
        final List<Columna> montones = new ArrayList<>();
        String descripcionMontones;
        final List<Pegatina> pegatinas = new ArrayList<>();
        String pregunta;
        String textoSi;
        /** Texto del botón de no seguir; null = «Me lo pienso» o «Ahora no». */
        String textoNo;
        /** Solo un botón (un aviso, no una pregunta): sin montones ni pregunta si no se ponen. */
        boolean unBoton;
        Runnable si;
        Runnable pensar;
    }

    private HojaCompra() {
    }

    static void mostrar(Activity a, Datos d) {
        BottomSheetDialog hoja = new BottomSheetDialog(a);
        HojaCompraBinding v = HojaCompraBinding.inflate(LayoutInflater.from(a));
        v.icono.setImageResource(d.icono);
        v.nombre.setText(d.nombre);
        v.precio.setText(d.precio);
        List<ItemMontonBinding> montones = new ArrayList<>();
        for (int i = 0; i < d.montones.size(); i++) {
            if (i > 0) {
                LayoutInflater.from(a).inflate(R.layout.item_flecha_monton, v.montones, true);
            }
            Columna m = d.montones.get(i);
            ItemMontonBinding b = ItemMontonBinding.inflate(LayoutInflater.from(a), v.montones, false);
            b.etiqueta.setText(m.etiqueta);
            b.numero.setTextColor(ContextCompat.getColor(a, m.color));
            b.numero.setTextSize(d.montones.size() > 2 ? 22 : 26);
            poner(b, m.desde);
            v.montones.addView(b.getRoot());
            montones.add(b);
        }
        v.montones.setContentDescription(d.descripcionMontones);
        v.montones.setVisibility(d.montones.isEmpty() ? View.GONE : View.VISIBLE);
        if (d.tituloMontones != null) {
            v.tituloMontones.setText(d.tituloMontones);
            v.tituloMontones.setVisibility(View.VISIBLE);
        }
        for (Pegatina p : d.pegatinas) {
            ItemPegatinaBinding b = ItemPegatinaBinding.inflate(LayoutInflater.from(a), v.pegatinas, false);
            b.icono.setImageResource(p.icono);
            b.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(a, R.color.tinta)));
            b.titulo.setText(p.titulo);
            b.detalle.setText(p.detalle);
            b.detalle.setVisibility(p.detalle == null ? View.GONE : View.VISIBLE);
            GradientDrawable fondo = new GradientDrawable();
            fondo.setColor(ContextCompat.getColor(a, p.color));
            fondo.setCornerRadius(16 * a.getResources().getDisplayMetrics().density);
            b.getRoot().setBackground(fondo);
            b.getRoot().setContentDescription(p.detalle == null ? p.titulo : p.titulo + ". " + p.detalle);
            v.pegatinas.addView(b.getRoot());
        }
        v.ardilla.setImageResource(Ardilla.dibujo());
        v.pregunta.setText(d.pregunta);
        v.filaPregunta.setVisibility(d.pregunta == null ? View.GONE : View.VISIBLE);
        v.pensar.setVisibility(d.unBoton ? View.GONE : View.VISIBLE);
        if (d.unBoton) { // solo, centrado: sin el hueco que lo separaba del otro
            android.view.ViewGroup.MarginLayoutParams lp =
                    (android.view.ViewGroup.MarginLayoutParams) v.comprar.getLayoutParams();
            lp.setMarginStart(0);
            v.comprar.setLayoutParams(lp);
        }
        v.comprar.setText(d.textoSi);
        if (d.textoNo != null) {
            v.pensar.setText(d.textoNo);
        } else {
            v.pensar.setText(d.pensar == null ? R.string.compra_ahora_no : R.string.compra_pensar);
        }
        if (d.pensar != null && d.textoNo == null) {
            v.pensar.setContentDescription(a.getString(R.string.compra_pensar) + ". "
                    + a.getString(R.string.compra_pensar_detalle));
        }
        v.pensar.setOnClickListener(x -> {
            hoja.dismiss();
            if (d.pensar != null) {
                d.pensar.run();
            }
        });
        v.comprar.setOnClickListener(x -> {
            hoja.dismiss();
            d.si.run();
        });
        // La hoja llega hasta abajo del todo: se deja el hueco de la barra de gestos del sistema para
        // que los botones no queden tapados (si no cabe todo, la hoja se desliza).
        int abajo = v.cuerpo.getPaddingBottom();
        ViewCompat.setOnApplyWindowInsetsListener(v.cuerpo, (vista, bordes) -> {
            int barra = bordes.getInsets(WindowInsetsCompat.Type.navigationBars()).bottom;
            vista.setPadding(vista.getPaddingLeft(), vista.getPaddingTop(), vista.getPaddingRight(), abajo + barra);
            return bordes;
        });
        hoja.setContentView(v.getRoot());
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.setOnShowListener(x -> {
            for (int i = 0; i < montones.size(); i++) {
                mover(montones.get(i), d.montones.get(i), i);
            }
        });
        hoja.show();
    }

    private static void poner(ItemMontonBinding b, long n) {
        b.numero.setText(Textos.numero(n));
        b.monton.setImageResource(Monton.dibujo(Monton.etapa(n)));
    }

    /** El número va hasta su valor (el montón cambia con él) y, al llegar, el montón bota. */
    private static void mover(ItemMontonBinding b, Columna m, int orden) {
        if (m.desde == m.hasta) {
            return;
        }
        if (!Animar.activas()) {
            poner(b, m.hasta);
            return;
        }
        ValueAnimator cuenta = ValueAnimator.ofFloat(m.desde, m.hasta);
        cuenta.setStartDelay(250 + orden * 120L);
        cuenta.setDuration(700);
        cuenta.setInterpolator(new DecelerateInterpolator());
        cuenta.addUpdateListener(x -> poner(b, Math.round((float) x.getAnimatedValue())));
        cuenta.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator x) {
                Animar.botar(b.monton);
            }
        });
        cuenta.start();
    }
}
