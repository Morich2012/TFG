package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.util.AttributeSet;
import android.view.View;
import android.view.animation.DecelerateInterpolator;

/**
 * Bellotas apiladas en pirámide (5 abajo, 4, 3, 2 y 1 arriba): una por bellota hasta 15; con más,
 * la pila está llena y el número de al lado dice cuántas son. Es lo que se ve en cada apartado del
 * presupuesto y en lo que sobra. Al subir la cantidad, la bellota nueva cae encima con un rebote;
 * al bajarla, la de arriba se encoge. Nada se anima si el móvil tiene las animaciones desactivadas.
 */
public class PilaBellotas extends View {

    /** Bellotas que caben en la pirámide (5 + 4 + 3 + 2 + 1). */
    static final int MAXIMO = 15;
    private static final int BASE = 5;
    /** La bellota de {@link Bellota} mide unos 22 × 33 en su rejilla. */
    private static final float ANCHO_BELLOTA = 22f;
    private static final float ALTO_BELLOTA = 30f;

    private final Bellota bellota = new Bellota();
    private int visibles;
    /** Índice de la bellota que está cayendo (o encogiéndose) y cuánto le falta, de 0 a 1. */
    private int moviendo = -1;
    private float avance = 1f;
    private boolean saliendo;
    private ValueAnimator animacion;

    public PilaBellotas(Context c) {
        super(c);
    }

    public PilaBellotas(Context c, AttributeSet a) {
        super(c, a);
    }

    /** Cuántas bellotas dibuja para una cantidad (como mucho {@link #MAXIMO}). */
    static int visibles(long cantidad) {
        return (int) Math.max(0, Math.min(MAXIMO, cantidad));
    }

    /** Fila (0 = abajo) y columna de la bellota {@code i} en la pirámide. */
    static int[] posicion(int i) {
        int fila = 0;
        int enFila = BASE;
        while (i >= enFila && enFila > 1) {
            i -= enFila;
            fila++;
            enFila--;
        }
        return new int[] {fila, i};
    }

    void cantidad(long cantidad, boolean animar) {
        int nuevas = visibles(cantidad);
        if (nuevas == visibles) {
            return;
        }
        boolean sube = nuevas > visibles;
        int antes = visibles;
        visibles = nuevas;
        if (animacion != null) {
            animacion.cancel();
        }
        if (!animar || !ValueAnimator.areAnimatorsEnabled()) {
            moviendo = -1;
            invalidate();
            return;
        }
        saliendo = !sube;
        moviendo = sube ? nuevas - 1 : antes - 1;
        animacion = ValueAnimator.ofFloat(0f, 1f);
        animacion.setDuration(sube ? 320 : 200);
        animacion.setInterpolator(new DecelerateInterpolator());
        animacion.addUpdateListener(x -> {
            avance = (float) x.getAnimatedValue();
            invalidate();
        });
        animacion.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                moviendo = -1;
                invalidate();
            }
        });
        animacion.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animacion != null) {
            animacion.cancel();
        }
        super.onDetachedFromWindow();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float ancho = getWidth() - getPaddingLeft() - getPaddingRight();
        float alto = getHeight() - getPaddingTop() - getPaddingBottom();
        // Escala para que quepan 5 de ancho y 5 filas (que se solapan un poco) de alto.
        float s = Math.min(ancho / (BASE * ANCHO_BELLOTA * 0.92f), alto / (ALTO_BELLOTA * (1 + (BASE - 1) * 0.62f)));
        float paso = ANCHO_BELLOTA * 0.92f * s;
        float subir = ALTO_BELLOTA * 0.62f * s;
        float centro = getPaddingLeft() + ancho / 2f;
        float suelo = getPaddingTop() + alto - ALTO_BELLOTA * s * 0.55f;
        int total = saliendo && moviendo >= 0 ? moviendo + 1 : visibles;
        for (int i = 0; i < total; i++) {
            int[] p = posicion(i);
            int enFila = BASE - p[0];
            float x = centro + (p[1] - (enFila - 1) / 2f) * paso;
            float y = suelo - p[0] * subir;
            float escala = s;
            if (i == moviendo) {
                if (saliendo) {
                    escala = s * (1 - avance);
                } else {
                    y -= (1 - avance) * subir * 3;
                }
            }
            if (escala > 0.01f) {
                // Un poco torcidas, siempre igual, para que no parezca una rejilla.
                bellota.dibujar(canvas, x, y, escala, ((i * 37) % 21) - 10);
            }
        }
    }
}
