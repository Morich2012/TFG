package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;

import androidx.activity.OnBackPressedCallback;
import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;

import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.VistaGuiaBinding;

/**
 * Guía de bienvenida sobre la pantalla real: oscurece todo menos un elemento y la ardilla lo explica
 * en un bocadillo, paso a paso. Sale una vez por miembro y dispositivo; se puede repetir desde el menú.
 * Mientras está abierta, TalkBack solo ve la guía y «atrás» la cierra.
 */
final class Guia {

    private static final String PREFERENCIAS = "guia";
    private static final String ETIQUETA = "guia";

    /** Un paso: el texto y la vista que señala (la primera de la lista que esté visible). */
    static final class Paso {
        final int texto;
        final int[] vistas;

        Paso(int texto, int... vistas) {
            this.texto = texto;
            this.vistas = vistas;
        }
    }

    private Guia() {
    }

    /** Enseña la guía si este miembro aún no la ha visto en este móvil. */
    static void mostrarSiToca(AppCompatActivity a, String clave, int ardilla, Paso... pasos) {
        if (!preferencias(a).getBoolean(clave, false)) {
            mostrar(a, clave, ardilla, pasos);
        }
    }

    static void mostrar(AppCompatActivity a, String clave, int ardilla, Paso... pasos) {
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        if (decor.findViewWithTag(ETIQUETA) != null || a.isFinishing()) {
            return;
        }
        List<View> vistas = new ArrayList<>();
        List<Integer> textos = new ArrayList<>();
        for (Paso p : pasos) {
            for (int id : p.vistas) {
                View v = a.findViewById(id);
                if (v != null && v.isShown() && v.getWidth() > 0) {
                    vistas.add(v);
                    textos.add(p.texto);
                    break;
                }
            }
        }
        if (vistas.isEmpty()) {
            return;
        }
        Capa capa = new Capa(a, clave, ardilla, vistas, textos);
        decor.addView(capa, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        capa.empezar();
    }

    private static SharedPreferences preferencias(Context c) {
        return c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
    }

    /** La capa oscura con el hueco y el bocadillo. */
    @SuppressLint("ViewConstructor")
    private static final class Capa extends FrameLayout {

        private final AppCompatActivity actividad;
        private final String clave;
        private final List<View> vistas;
        private final List<Integer> textos;
        private final VistaGuiaBinding bocadillo;
        private final RectF hueco = new RectF();
        private final Path camino = new Path();
        private final Paint velo = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Paint aro = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final float dp;
        private final OnBackPressedCallback atras = new OnBackPressedCallback(true) {
            @Override
            public void handleOnBackPressed() {
                terminar();
            }
        };
        private int indice;

        Capa(AppCompatActivity a, String clave, int ardilla, List<View> vistas, List<Integer> textos) {
            super(a);
            this.actividad = a;
            this.clave = clave;
            this.vistas = vistas;
            this.textos = textos;
            dp = getResources().getDisplayMetrics().density;
            setTag(ETIQUETA);
            setWillNotDraw(false);
            setClickable(true);
            velo.setColor(Color.argb(190, 8, 20, 40));
            aro.setStyle(Paint.Style.STROKE);
            aro.setStrokeWidth(3 * dp);
            aro.setColor(ContextCompat.getColor(a, R.color.acento));
            bocadillo = VistaGuiaBinding.inflate(a.getLayoutInflater(), this, false);
            bocadillo.ardilla.setImageResource(ardilla);
            bocadillo.saltar.setOnClickListener(v -> terminar());
            bocadillo.siguiente.setOnClickListener(v -> ir(indice + 1));
            addView(bocadillo.getRoot());
        }

        void empezar() {
            actividad.findViewById(android.R.id.content)
                    .setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO_HIDE_DESCENDANTS);
            actividad.getOnBackPressedDispatcher().addCallback(actividad, atras);
            if (ValueAnimator.areAnimatorsEnabled()) {
                setAlpha(0f);
                animate().alpha(1f).setDuration(200);
            }
            ir(0);
        }

        private void ir(int i) {
            if (i >= vistas.size()) {
                terminar();
                return;
            }
            indice = i;
            View objetivo = vistas.get(i);
            // Si está dentro de una lista con desplazamiento, la trae a la vista antes de señalarla.
            objetivo.requestRectangleOnScreen(new Rect(0, 0, objetivo.getWidth(), objetivo.getHeight()), true);
            int ultimo = vistas.size() - 1;
            bocadillo.texto.setText(textos.get(i));
            bocadillo.contador.setText(getContext().getString(R.string.guia_paso, i + 1, vistas.size()));
            bocadillo.siguiente.setText(i == ultimo ? R.string.guia_fin : R.string.guia_siguiente);
            bocadillo.saltar.setVisibility(i == ultimo ? GONE : VISIBLE);
            post(() -> colocar(objetivo));
        }

        /** Sitio mínimo para el bocadillo; si no lo hay a ningún lado (una lista entera), va encima, abajo. */
        private static final int SITIO_MINIMO_DP = 220;

        private void colocar(View objetivo) {
            int[] o = new int[2];
            int[] yo = new int[2];
            objetivo.getLocationInWindow(o);
            getLocationInWindow(yo);
            float margen = 6 * dp;
            hueco.set(o[0] - yo[0] - margen, o[1] - yo[1] - margen,
                    o[0] - yo[0] + objetivo.getWidth() + margen, o[1] - yo[1] + objetivo.getHeight() + margen);
            // Dentro de la pantalla, para que el aro se vea entero.
            float borde = 3 * dp;
            hueco.set(Math.max(borde, hueco.left), Math.max(borde, hueco.top),
                    Math.min(getWidth() - borde, hueco.right), Math.min(getHeight() - borde, hueco.bottom));
            // El bocadillo va en el lado con más sitio.
            LayoutParams lp = (LayoutParams) bocadillo.getRoot().getLayoutParams();
            int separacion = Math.round(12 * dp);
            lp.leftMargin = lp.rightMargin = Math.round(16 * dp);
            float abajo = getHeight() - hueco.bottom;
            if (abajo < SITIO_MINIMO_DP * dp && hueco.top < SITIO_MINIMO_DP * dp) {
                lp.gravity = Gravity.BOTTOM;
                lp.bottomMargin = Math.round(24 * dp);
                lp.topMargin = 0;
            } else if (abajo >= hueco.top) {
                lp.gravity = Gravity.TOP;
                lp.topMargin = Math.round(hueco.bottom) + separacion;
                lp.bottomMargin = 0;
            } else {
                lp.gravity = Gravity.BOTTOM;
                lp.bottomMargin = getHeight() - Math.round(hueco.top) + separacion;
                lp.topMargin = 0;
            }
            bocadillo.getRoot().setLayoutParams(lp);
            invalidate();
        }

        private void terminar() {
            preferencias(getContext()).edit().putBoolean(clave, true).apply();
            atras.remove();
            actividad.findViewById(android.R.id.content)
                    .setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_AUTO);
            ViewGroup padre = (ViewGroup) getParent();
            if (padre != null) {
                padre.removeView(this);
            }
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float r = 16 * dp;
            camino.reset();
            camino.setFillType(Path.FillType.EVEN_ODD);
            camino.addRect(0, 0, getWidth(), getHeight(), Path.Direction.CW);
            camino.addRoundRect(hueco, r, r, Path.Direction.CW);
            canvas.drawPath(camino, velo);
            canvas.drawRoundRect(hueco, r, r, aro);
        }

        @Override
        @SuppressLint("ClickableViewAccessibility")
        public boolean onTouchEvent(MotionEvent e) {
            return true; // no deja tocar lo de debajo mientras se explica
        }
    }
}
