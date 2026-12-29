package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.TextView;

import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import es.upm.tfg.app.R;

/**
 * Al marcar una tarea como hecha: la ardilla salta y lanza bellotas, una a una y en arco, a un tarro
 * que se va llenando; al final, confeti, un aplauso corto y «Cuando la revisen, +5 bellotas» (aún no
 * son suyas: un adulto tiene que aprobarla). Va encima de la pantalla y se quita sola o al tocarla.
 * Con las animaciones del móvil desactivadas no se muestra (el aviso de la tarea ya lo dice), pero
 * el aplauso suena igual.
 */
@SuppressLint("ViewConstructor") // solo se crea desde código, con lanzar()
final class LanzaBellotas extends FrameLayout {

    /** Bellotas que se ven volar como mucho, aunque la tarea pague más. */
    static final int MAXIMO_VISIBLE = 6;
    private static final long INICIO_LANZAMIENTOS = 520;
    private static final long ENTRE_BELLOTAS = 190;
    private static final long VUELO = 560;
    private static final long AL_FINAL = 1500;

    private final float dp;
    private final View tarjeta;
    private final TextView titulo;
    private final ImageView ardilla;
    private final Tarro tarro;
    private final TextView mensaje;
    private final Vuelo vuelo;
    private final int bellotas;
    private int llegadas;

    /** Cuántas bellotas se dibujan para una recompensa (al menos 1). */
    static int visibles(long recompensa) {
        return (int) Math.max(1, Math.min(MAXIMO_VISIBLE, recompensa));
    }

    static void lanzar(Activity a, long recompensa, int dibujoArdilla) {
        if (a.isFinishing()) {
            return;
        }
        if (!ValueAnimator.areAnimatorsEnabled()) {
            Sonidos.tocar(a, Sonidos.APLAUSITO);
            return;
        }
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        LanzaBellotas l = new LanzaBellotas(a, recompensa, dibujoArdilla);
        decor.addView(l, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        l.empezar(a);
    }

    private LanzaBellotas(Context c, long recompensa, int dibujoArdilla) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        bellotas = visibles(recompensa);
        setBackgroundColor(Color.argb(170, 8, 20, 40));
        setAlpha(0f);
        setClickable(true);
        setOnClickListener(v -> quitar());
        setContentDescription(getResources().getQuantityString(R.plurals.tarea_hecha_animacion,
                (int) Math.min(recompensa, Integer.MAX_VALUE), recompensa));

        tarjeta = new View(c);
        GradientDrawable fondo = new GradientDrawable();
        fondo.setColor(Color.WHITE);
        fondo.setCornerRadius(28 * dp);
        tarjeta.setBackground(fondo);
        tarjeta.setElevation(8 * dp);
        addView(tarjeta, new LayoutParams(0, 0));

        titulo = new TextView(c);
        titulo.setText(R.string.tarea_hecha_titulo);
        titulo.setTextColor(ContextCompat.getColor(c, R.color.tinta));
        titulo.setTextSize(26);
        titulo.setGravity(Gravity.CENTER);
        titulo.setTypeface(ResourcesCompat.getFont(c, R.font.nunito_extrabold));
        titulo.setElevation(9 * dp);
        addView(titulo, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        tarro = new Tarro(c, null);
        tarro.setElevation(9 * dp);
        LayoutParams lt = new LayoutParams(px(118), ViewGroup.LayoutParams.WRAP_CONTENT);
        addView(tarro, lt);
        tarro.poner(12, false);

        ardilla = new ImageView(c);
        ardilla.setImageResource(dibujoArdilla);
        ardilla.setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        ardilla.setElevation(9 * dp);
        addView(ardilla, new LayoutParams(px(118), px(118)));

        mensaje = new TextView(c);
        mensaje.setTextColor(ContextCompat.getColor(c, R.color.primario));
        mensaje.setTextSize(20);
        mensaje.setElevation(9 * dp);
        mensaje.setGravity(Gravity.CENTER);
        mensaje.setTypeface(ResourcesCompat.getFont(c, R.font.nunito_extrabold));
        mensaje.setText(getResources().getQuantityString(R.plurals.tarea_hecha_mensaje,
                (int) Math.min(recompensa, Integer.MAX_VALUE), recompensa));
        mensaje.setAlpha(0f);
        mensaje.setPadding(px(24), 0, px(24), 0);
        addView(mensaje, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        vuelo = new Vuelo(c);
        vuelo.setElevation(10 * dp);
        addView(vuelo, new LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
    }

    private int px(float d) {
        return Math.round(d * dp);
    }

    @Override
    protected void onLayout(boolean cambio, int l, int t, int r, int b) {
        super.onLayout(cambio, l, t, r, b);
        int alto = b - t;
        int ancho = r - l;
        // Una tarjeta blanca en el centro: el título arriba, la ardilla abajo a la izquierda, el tarro a
        // la derecha (así las bellotas vuelan en arco hacia arriba) y el mensaje al pie.
        int w = Math.min(ancho - px(40), px(340));
        int h = px(410);
        int x = (ancho - w) / 2;
        int y = (alto - h) / 2;
        tarjeta.layout(x, y, x + w, y + h);
        titulo.layout(x, y + px(24), x + w, y + px(24) + titulo.getMeasuredHeight());
        int tx = x + w - px(36) - tarro.getMeasuredWidth();
        int ty = y + px(104);
        tarro.layout(tx, ty, tx + tarro.getMeasuredWidth(), ty + tarro.getMeasuredHeight());
        int ax = x + px(26);
        int ay = y + px(170);
        ardilla.layout(ax, ay, ax + ardilla.getMeasuredWidth(), ay + ardilla.getMeasuredHeight());
        mensaje.measure(MeasureSpec.makeMeasureSpec(w, MeasureSpec.EXACTLY), MeasureSpec.UNSPECIFIED);
        int my = y + h - px(26) - mensaje.getMeasuredHeight();
        mensaje.layout(x, my, x + w, my + mensaje.getMeasuredHeight());
    }

    private void empezar(Activity a) {
        animate().alpha(1f).setDuration(200).start();
        // La ardilla se agacha y salta; vuelve a saltar con cada bellota que lanza.
        for (int i = 0; i < bellotas; i++) {
            long cuando = INICIO_LANZAMIENTOS + i * ENTRE_BELLOTAS - 160;
            postDelayed(this::saltito, cuando);
        }
        long fin = INICIO_LANZAMIENTOS + (bellotas - 1) * ENTRE_BELLOTAS + VUELO;
        ValueAnimator reloj = ValueAnimator.ofFloat(0f, 1f);
        reloj.setDuration(fin);
        reloj.addUpdateListener(x -> vuelo.ahora(x.getCurrentPlayTime()));
        reloj.start();
        postDelayed(() -> {
            Confeti.lanzar(a);
            Sonidos.tocar(a, Sonidos.APLAUSITO);
            mensaje.setTranslationY(px(16));
            mensaje.animate().alpha(1f).translationY(0).setDuration(350)
                    .setInterpolator(new OvershootInterpolator(2f)).start();
            ardilla.animate().translationY(-px(46)).rotation(-8).setDuration(220)
                    .setInterpolator(new DecelerateInterpolator())
                    .withEndAction(() -> ardilla.animate().translationY(0).rotation(0).setDuration(380)
                            .setInterpolator(new OvershootInterpolator(2.5f)).start()).start();
        }, fin + 60);
        postDelayed(this::quitar, fin + AL_FINAL);
    }

    private void saltito() {
        ardilla.setPivotY(ardilla.getHeight());
        ardilla.animate().scaleY(0.86f).scaleX(1.06f).setDuration(110).withEndAction(() ->
                ardilla.animate().scaleY(1.06f).scaleX(0.96f).translationY(-px(30)).setDuration(170)
                        .setInterpolator(new DecelerateInterpolator()).withEndAction(() ->
                                ardilla.animate().scaleY(1f).scaleX(1f).translationY(0).setDuration(220)
                                        .setInterpolator(new OvershootInterpolator(2f)).start()).start()).start();
    }

    /** Una bellota ha caído en el tarro: sube un poco y bota. */
    private void llega() {
        llegadas++;
        Sonidos.tocar(getContext(), Sonidos.BELLOTA, 0.9f + (llegadas % 3) * 0.07f);
        tarro.poner(12 + Math.round(78f * llegadas / bellotas), false);
        tarro.setPivotY(tarro.getHeight());
        tarro.animate().scaleX(1.07f).scaleY(0.93f).setDuration(90).withEndAction(() ->
                tarro.animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new OvershootInterpolator(3f)).start()).start();
    }

    private void quitar() {
        if (getParent() == null) {
            return;
        }
        animate().alpha(0f).setDuration(250).withEndAction(() -> {
            ViewGroup padre = (ViewGroup) getParent();
            if (padre != null) {
                padre.removeView(this);
            }
        }).start();
    }

    /** Las bellotas en el aire: cada una sale de las manos de la ardilla y cae en la boca del tarro. */
    private final class Vuelo extends View {
        private final Bellota bellota = new Bellota();
        private final boolean[] llegada = new boolean[MAXIMO_VISIBLE];
        private long tiempo;

        Vuelo(Context c) {
            super(c);
            setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
        }

        void ahora(long ms) {
            tiempo = ms;
            invalidate();
        }

        @Override
        protected void onDraw(Canvas canvas) {
            float x0 = ardilla.getLeft() + ardilla.getWidth() * 0.62f;
            float y0 = ardilla.getTop() + ardilla.getHeight() * 0.45f + ardilla.getTranslationY();
            float x1 = tarro.getLeft() + tarro.getWidth() / 2f;
            float y1 = tarro.getTop() + tarro.getHeight() * 0.22f;
            float cimaY = tarro.getTop() - px(60);
            for (int i = 0; i < bellotas; i++) {
                long t = tiempo - (INICIO_LANZAMIENTOS + i * ENTRE_BELLOTAS);
                if (t < 0) {
                    continue;
                }
                if (t >= VUELO) {
                    if (!llegada[i]) {
                        llegada[i] = true;
                        post(LanzaBellotas.this::llega);
                    }
                    continue;
                }
                float p = t / (float) VUELO;
                // Curva de Bézier cuadrática: de la ardilla, por encima del tarro, a su boca.
                float cx = (x0 + x1) / 2f + (i % 2 == 0 ? -1 : 1) * px(14);
                float u = 1 - p;
                float x = u * u * x0 + 2 * u * p * cx + p * p * x1;
                float y = u * u * y0 + 2 * u * p * cimaY + p * p * y1;
                bellota.dibujar(canvas, x, y, dp * 1.1f, p * 540 + i * 40);
            }
        }
    }
}
