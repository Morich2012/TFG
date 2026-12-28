package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.view.View;
import android.view.animation.DecelerateInterpolator;
import android.view.animation.OvershootInterpolator;

import es.upm.tfg.app.R;

/**
 * Animaciones cortas de los iconos de las listas: aparecer con un saltito la primera vez que se ven,
 * menearse al tocarlos y botar cuando cambia su estado. Todas duran menos de medio segundo, ninguna se
 * repite sola (no gastan batería) y no hacen nada si el móvil tiene las animaciones desactivadas.
 */
final class Animar {

    /** Retraso entre un icono y el siguiente al aparecer una lista, y el máximo, para no hacer esperar. */
    private static final long ESCALON_MS = 60;
    private static final long RETRASO_MAXIMO_MS = 360;

    private Animar() {
    }

    static boolean activas() {
        return ValueAnimator.areAnimatorsEnabled();
    }

    /** Crece desde la nada con un pequeño rebote; {@code orden} escalona los iconos de una lista. */
    static void aparecer(View v, int orden) {
        v.animate().cancel();
        if (!activas()) {
            v.setScaleX(1f);
            v.setScaleY(1f);
            v.setAlpha(1f);
            return;
        }
        v.setScaleX(0.3f);
        v.setScaleY(0.3f);
        v.setAlpha(0f);
        v.animate().scaleX(1f).scaleY(1f).alpha(1f)
                .setStartDelay(Math.min(RETRASO_MAXIMO_MS, orden * ESCALON_MS))
                .setDuration(320).setInterpolator(new OvershootInterpolator(2.6f))
                .withEndAction(() -> v.animate().setStartDelay(0)).start();
    }

    /**
     * Enseña de una vez todo el contenido de una pantalla cuando llegan sus datos (sube un poco
     * mientras aparece), en vez de ir apareciendo a trozos. Si ya había datos al abrirla (la pantalla
     * los recuerda de la vez anterior) no se anima nada: se ve directamente.
     */
    static void revelar(View contenido, boolean listo) {
        Object marca = contenido.getTag(R.id.revelado);
        if (Boolean.TRUE.equals(marca)) {
            return;
        }
        if (!listo) {
            contenido.setTag(R.id.revelado, Boolean.FALSE);
            contenido.setAlpha(0f);
            return;
        }
        contenido.setTag(R.id.revelado, Boolean.TRUE);
        if (marca == null || !activas()) {
            contenido.setAlpha(1f);
            return;
        }
        contenido.setTranslationY(12 * contenido.getResources().getDisplayMetrics().density);
        contenido.animate().alpha(1f).translationY(0f).setStartDelay(0).setDuration(260)
                .setInterpolator(new DecelerateInterpolator()).start();
    }

    /** Se menea a un lado y a otro, como diciendo «¡aquí estoy!». */
    static void menear(View v) {
        Sonidos.tocar(v.getContext(), Sonidos.POP, 1.1f);
        if (!activas()) {
            return;
        }
        v.animate().cancel();
        v.setRotation(0f);
        v.animate().rotation(-14f).setStartDelay(0).setDuration(70).withEndAction(() ->
                v.animate().rotation(12f).setDuration(110).withEndAction(() ->
                        v.animate().rotation(-6f).setDuration(90).withEndAction(() ->
                                v.animate().rotation(0f).setDuration(120).start()).start()).start()).start();
    }

    /** Se encoge y crece de golpe: para cuando algo cambia (una tarea pasa a hecha o a cobrada). */
    static void botar(View v) {
        if (!activas()) {
            return;
        }
        v.animate().cancel();
        v.animate().scaleX(1.25f).scaleY(1.25f).setStartDelay(0).setDuration(140).withEndAction(() ->
                v.animate().scaleX(1f).scaleY(1f).setDuration(260)
                        .setInterpolator(new OvershootInterpolator(3f)).start()).start();
    }
}
