package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.os.SystemClock;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import java.util.Random;

/**
 * Lluvia de papelitos y bellotas. Dos usos: {@link #lanzar} pone unos segundos de confeti encima de
 * la pantalla (momentos pequeños: nivel, reto, logro) sin tapar ni bloquear nada; en la pantalla de
 * celebración va de fondo y cae sin parar. Si el móvil tiene las animaciones desactivadas, en la
 * celebración se dibuja quieto y {@link #lanzar} no hace nada.
 */
public class Confeti extends View {

    private static final int[] COLORES = {0xFFFFCE3D, 0xFFF7922B, 0xFFFFFFFF, 0xFF8CC1FF, 0xFF1A66CC};
    /** Tope de seguridad: normalmente se quita antes, cuando todo ha caído. */
    private static final long DURACION_MAXIMA = 5000;

    private final Random azar = new Random();
    private final Paint pintura = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Bellota bellota = new Bellota();
    private final float dp;
    private float[] x;
    private float[] y;
    private float[] vy;
    private float[] vx;
    private float[] giro;
    private float[] vGiro;
    private int[] color;
    private boolean[] esBellota;
    private float[] ancho;
    private float[] alto;
    /** true: cae sin parar (fondo de la celebración); false: una sola caída y se quita. */
    private boolean sinFin = true;
    private long inicio;
    private long ultimo;

    public Confeti(Context context, AttributeSet attrs) {
        super(context, attrs);
        dp = getResources().getDisplayMetrics().density;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Unos segundos de confeti sobre la actividad, sin bloquear los toques. */
    static void lanzar(Activity a) {
        if (!ValueAnimator.areAnimatorsEnabled() || a.isFinishing()) {
            return;
        }
        Confeti c = new Confeti(a, null);
        c.sinFin = false;
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        decor.addView(c, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
    }

    @Override
    protected void onSizeChanged(int w, int h, int ow, int oh) {
        int n = sinFin ? 70 : 90;
        x = new float[n];
        y = new float[n];
        vx = new float[n];
        vy = new float[n];
        giro = new float[n];
        vGiro = new float[n];
        color = new int[n];
        esBellota = new boolean[n];
        ancho = new float[n];
        alto = new float[n];
        for (int i = 0; i < n; i++) {
            esBellota[i] = i % 7 == 0; // mezcla: casi todo papelitos y alguna bellota
            x[i] = azar.nextFloat() * w;
            // Quieto: repartidos por toda la pantalla. Cayendo: empiezan por encima, escalonados.
            y[i] = !ValueAnimator.areAnimatorsEnabled() && sinFin ? azar.nextFloat() * h
                    : -azar.nextFloat() * h * (sinFin ? 1f : .35f) - 20 * dp;
            vy[i] = (sinFin ? 140 + azar.nextFloat() * 160 : 300 + azar.nextFloat() * 260) * dp;
            vx[i] = (azar.nextFloat() - .5f) * 50 * dp;
            giro[i] = azar.nextFloat() * 360;
            vGiro[i] = (azar.nextFloat() - .5f) * 360;
            color[i] = COLORES[azar.nextInt(COLORES.length)];
            ancho[i] = (6 + azar.nextInt(4)) * dp;
            alto[i] = (azar.nextBoolean() ? 5 : 11) * dp;
        }
        inicio = ultimo = SystemClock.uptimeMillis();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        if (x == null) {
            return;
        }
        long ahora = SystemClock.uptimeMillis();
        boolean mueve = ValueAnimator.areAnimatorsEnabled();
        float dt = mueve ? Math.min(50, ahora - ultimo) / 1000f : 0;
        ultimo = ahora;
        boolean quedan = false;
        for (int i = 0; i < x.length; i++) {
            y[i] += vy[i] * dt;
            quedan |= y[i] < getHeight() + 20 * dp;
            x[i] += vx[i] * dt;
            giro[i] += vGiro[i] * dt;
            if (sinFin && y[i] > getHeight() + 20 * dp) {
                y[i] = -20 * dp;
                x[i] = azar.nextFloat() * getWidth();
            }
            if (esBellota[i]) {
                bellota.dibujar(canvas, x[i], y[i], .55f * dp, giro[i]);
            } else {
                pintura.setColor(color[i]);
                canvas.save();
                canvas.rotate(giro[i], x[i], y[i]);
                canvas.drawRect(x[i] - ancho[i] / 2, y[i] - alto[i] / 2, x[i] + ancho[i] / 2, y[i] + alto[i] / 2,
                        pintura);
                canvas.restore();
            }
        }
        if (!mueve) {
            return;
        }
        if (!sinFin && (!quedan || ahora - inicio > DURACION_MAXIMA)) {
            ViewGroup padre = (ViewGroup) getParent();
            if (padre != null) {
                padre.post(() -> padre.removeView(this));
            }
            return;
        }
        postInvalidateOnAnimation();
    }
}
