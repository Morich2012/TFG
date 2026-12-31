package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

/**
 * Para que la ardilla no esté quieta: de vez en cuando da un saltito y, si se la toca, salta y mueve
 * la cabeza. Entre salto y salto no se anima nada (una animación continua gastaría batería y
 * redibujaría la pantalla sin parar). Solo mientras se ve y nunca si el móvil tiene las animaciones
 * desactivadas.
 */
final class ArdillaViva {

    /** Cada cuánto da un saltito por su cuenta. */
    private static final long CADA = 8000;

    private ArdillaViva() {
    }

    /**
     * Da vida a la ardilla de {@code v}. Si {@code alTocar} es true, también salta al tocarla (si ya
     * hace otra cosa al tocarla, como abrir «Yo», se deja en false).
     */
    static void dar(View v, boolean alTocar) {
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        Runnable[] saltito = new Runnable[1];
        saltito[0] = () -> {
            saltar(v);
            v.postDelayed(saltito[0], CADA);
        };
        v.addOnAttachStateChangeListener(new View.OnAttachStateChangeListener() {
            @Override
            public void onViewAttachedToWindow(View x) {
                x.removeCallbacks(saltito[0]);
                x.postDelayed(saltito[0], CADA / 2 + (long) (Math.random() * CADA / 2));
            }

            @Override
            public void onViewDetachedFromWindow(View x) {
                x.removeCallbacks(saltito[0]);
            }
        });
        if (v.isAttachedToWindow()) {
            v.postDelayed(saltito[0], CADA / 2);
        }
        if (alTocar) {
            v.setOnClickListener(x -> {
                Sonidos.tocar(x.getContext(), Sonidos.MORDISCO);
                saltar(x);
            });
        }
    }

    /** Se agacha, salta, mueve la cabeza a un lado y al otro y cae botando. */
    static void saltar(View v) {
        float dp = v.getResources().getDisplayMetrics().density;
        v.setPivotX(v.getWidth() / 2f);
        v.setPivotY(v.getHeight());
        v.animate().cancel();
        v.animate().scaleY(0.88f).scaleX(1.05f).translationY(0).rotation(0).setDuration(110).withEndAction(() ->
                v.animate().scaleY(1.05f).scaleX(0.97f).translationY(-14 * dp).rotation(-7).setDuration(180)
                        .setInterpolator(new DecelerateInterpolator()).withEndAction(() ->
                                v.animate().rotation(7).setDuration(130).withEndAction(() ->
                                        v.animate().scaleY(1f).scaleX(1f).translationY(0).rotation(0).setDuration(260)
                                                .setInterpolator(new OvershootInterpolator(2.2f)).start()).start()).start()).start();
    }
}
