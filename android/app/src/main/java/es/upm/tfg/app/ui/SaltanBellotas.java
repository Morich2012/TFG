package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.annotation.SuppressLint;
import android.app.Activity;
import android.content.Context;
import android.content.ContextWrapper;
import android.graphics.Canvas;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;

/**
 * Al tocar un montón de bellotas: el montón se aplasta y rebota, y unas bellotas saltan por encima y
 * vuelven a caer en él. Las bellotas se dibujan en una capa encima de la pantalla que se quita sola,
 * así que pueden salirse de la tarjeta. Nada si el móvil tiene las animaciones desactivadas.
 */
@SuppressLint("ViewConstructor") // solo se crea desde código, con desde()
final class SaltanBellotas extends View {

    private static final long DURACION = 750;
    private static final int CUANTAS = 4;

    private final Bellota bellota = new Bellota();
    private final float dp;
    private final float x0;
    private final float y0;
    private float t;

    private SaltanBellotas(Context c, float x0, float y0) {
        super(c);
        dp = getResources().getDisplayMetrics().density;
        this.x0 = x0;
        this.y0 = y0;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    /** Hace saltar las bellotas del montón {@code monton}. */
    static void desde(View monton) {
        Sonidos.bellotas(monton.getContext(), 3);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        monton.setPivotX(monton.getWidth() / 2f);
        monton.setPivotY(monton.getHeight());
        monton.animate().cancel();
        monton.animate().scaleY(0.82f).scaleX(1.1f).setDuration(110).withEndAction(() ->
                monton.animate().scaleY(1f).scaleX(1f).setDuration(420)
                        .setInterpolator(new OvershootInterpolator(3.5f)).start()).start();
        Activity a = actividad(monton.getContext());
        if (a == null) {
            return;
        }
        ViewGroup decor = (ViewGroup) a.getWindow().getDecorView();
        int[] donde = new int[2];
        monton.getLocationInWindow(donde);
        SaltanBellotas capa = new SaltanBellotas(a, donde[0] + monton.getWidth() / 2f,
                donde[1] + monton.getHeight() * 0.35f);
        decor.addView(capa, new ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT));
        ValueAnimator reloj = ValueAnimator.ofFloat(0f, 1f);
        reloj.setDuration(DURACION);
        reloj.addUpdateListener(x -> {
            capa.t = (float) x.getAnimatedValue();
            capa.invalidate();
        });
        reloj.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator animacion) {
                decor.removeView(capa);
            }
        });
        reloj.setStartDelay(80);
        reloj.start();
    }

    private static Activity actividad(Context c) {
        while (c instanceof ContextWrapper) {
            if (c instanceof Activity) {
                return (Activity) c;
            }
            c = ((ContextWrapper) c).getBaseContext();
        }
        return null;
    }

    @Override
    protected void onDraw(Canvas canvas) {
        for (int i = 0; i < CUANTAS; i++) {
            // Cada una sale un poco después y hacia un lado; sube y vuelve a caer en el montón.
            float p = Math.max(0f, Math.min(1f, (t - i * 0.06f) / 0.76f));
            if (p <= 0f || p >= 1f) {
                continue;
            }
            float lado = (i - (CUANTAS - 1) / 2f) * 15 * dp;
            float altura = (46 + (i % 2) * 16) * dp;
            float x = x0 + lado * p;
            float y = y0 - altura * 4 * p * (1 - p);
            bellota.dibujar(canvas, x, y, dp * 0.9f, (i % 2 == 0 ? 1 : -1) * p * 300);
        }
    }
}
