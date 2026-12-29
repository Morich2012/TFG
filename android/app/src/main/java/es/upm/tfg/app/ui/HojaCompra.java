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

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.HojaCompraBinding;
import es.upm.tfg.app.databinding.ItemPegatinaBinding;

/**
 * La pausa antes de comprar en la tienda del hijo, en una hoja que sube desde abajo y se entiende de
 * un vistazo: el premio en grande con su precio, el montón de bellotas de ahora y el de después (el
 * número baja hasta lo que le quedaría), una pegatina de color por cada cosa que conviene pensar
 * (cuánto se retrasa su hucha, su presupuesto, la inflación, el pack) y la pregunta de siempre,
 * «¿lo necesitas o solo te apetece?» (compra impulsiva), con «¡Comprar!» y «Me lo pienso».
 */
final class HojaCompra {

    /** Un aviso: icono, color de fondo, frase corta y otra más pequeña debajo. */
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

    /** Lo que se enseña; {@code pensar} null si no puede apuntarlo en su lista (el botón solo cierra). */
    static final class Datos {
        String nombre;
        int icono;
        long precio;
        long saldo;
        final List<Pegatina> pegatinas = new ArrayList<>();
        Runnable comprar;
        Runnable pensar;
    }

    private HojaCompra() {
    }

    static void mostrar(Activity a, Datos d) {
        BottomSheetDialog hoja = new BottomSheetDialog(a);
        HojaCompraBinding v = HojaCompraBinding.inflate(LayoutInflater.from(a));
        v.icono.setImageResource(d.icono);
        v.nombre.setText(d.nombre);
        v.precio.setText(Textos.monedas(a, d.precio));
        long despues = d.saldo - d.precio;
        v.montonAhora.setImageResource(Monton.dibujo(Monton.etapa(d.saldo)));
        v.ahora.setText(Textos.numero(d.saldo));
        v.monedero.setContentDescription(a.getString(R.string.compra_monedero_descripcion,
                Textos.monedas(a, d.saldo), Textos.monedas(a, despues)));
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
        v.pensar.setText(d.pensar == null ? R.string.compra_ahora_no : R.string.compra_pensar);
        if (d.pensar != null) {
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
            d.comprar.run();
        });
        hoja.setContentView(v.getRoot());
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.setOnShowListener(x -> restar(v, d.saldo, despues));
        hoja.show();
    }

    /** El número de «después» baja desde lo que tiene ahora y su montón bota al llegar. */
    private static void restar(HojaCompraBinding v, long ahora, long despues) {
        v.montonDespues.setImageResource(Monton.dibujo(Monton.etapa(despues)));
        if (!Animar.activas()) {
            v.despues.setText(Textos.numero(despues));
            return;
        }
        v.despues.setText(Textos.numero(ahora));
        ValueAnimator cuenta = ValueAnimator.ofFloat(ahora, despues);
        cuenta.setStartDelay(250);
        cuenta.setDuration(700);
        cuenta.setInterpolator(new DecelerateInterpolator());
        cuenta.addUpdateListener(x -> v.despues.setText(Textos.numero(Math.round((float) x.getAnimatedValue()))));
        cuenta.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator x) {
                Animar.botar(v.montonDespues);
            }
        });
        cuenta.start();
    }
}
