package es.upm.tfg.app.ui;

import android.app.Activity;
import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.drawable.Drawable;
import android.util.TypedValue;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.TextView;

import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.content.res.ResourcesCompat;

import es.upm.tfg.app.R;

/**
 * Los puntos de nivel (la experiencia) con su propio icono, la estrella en el círculo azul, igual que
 * la bellota con el dinero. Y el aviso flotante «+10 ⭐ Tarea: hacer la cama» cuando se ganan: si no,
 * el niño no relaciona lo que ha hecho con la barra de nivel.
 */
final class PuntosNivel {

    private static final String PREFERENCIAS = "puntos-nivel";

    private PuntosNivel() {
    }

    /** Pone (o quita) la estrella de los puntos de nivel delante del texto, del tamaño de la letra. */
    static void alLado(TextView v, boolean poner) {
        if (!poner) {
            v.setCompoundDrawablesRelative(null, null, null, null);
            return;
        }
        Drawable d = AppCompatResources.getDrawable(v.getContext(), R.drawable.ic_xp);
        if (d == null) {
            return;
        }
        int lado = Math.round(v.getTextSize() * 1.1f);
        d.setBounds(0, 0, lado, lado);
        v.setCompoundDrawablesRelative(d, null, null, null);
        v.setCompoundDrawablePadding(Math.round(v.getTextSize() * 0.3f));
    }

    /** La experiencia que tenía la última vez que se pintó su nivel; -1 si es la primera vez. */
    static int anterior(Context c, String miembro) {
        return c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getInt(miembro, -1);
    }

    static void recordar(Context c, String miembro, int experiencia) {
        c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit().putInt(miembro, experiencia).apply();
    }

    /**
     * Aviso que sube y se desvanece en la parte de abajo de la pantalla: «+15 ⭐» y, debajo, por qué. No tapa
     * nada que se pueda tocar y se lee entero en TalkBack.
     */
    static void ganados(Activity a, int puntos, String motivo) {
        if (puntos <= 0 || a.isFinishing()) {
            return;
        }
        ViewGroup raiz = a.findViewById(android.R.id.content);
        if (raiz == null) {
            return;
        }
        float dp = a.getResources().getDisplayMetrics().density;
        TextView aviso = new TextView(a);
        String cifra = a.getResources().getQuantityString(R.plurals.mas_puntos_nivel, puntos, puntos);
        aviso.setText(motivo == null || motivo.isEmpty() ? cifra : cifra + "\n" + motivo);
        aviso.setTextColor(ContextCompat.getColor(a, R.color.tinta));
        aviso.setTextSize(TypedValue.COMPLEX_UNIT_SP, 17);
        aviso.setTypeface(ResourcesCompat.getFont(a, R.font.nunito_extrabold));
        aviso.setGravity(Gravity.CENTER_VERTICAL);
        aviso.setMaxLines(3);
        aviso.setBackgroundResource(R.drawable.fondo_aviso_puntos);
        aviso.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(a, R.color.primario_claro)));
        int px = Math.round(16 * dp);
        aviso.setPadding(px, Math.round(10 * dp), Math.round(20 * dp), Math.round(10 * dp));
        aviso.setElevation(6 * dp);
        alLado(aviso, true);
        aviso.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        FrameLayout.LayoutParams lp = new FrameLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, Gravity.BOTTOM | Gravity.CENTER_HORIZONTAL);
        // Abajo, encima de la barra de pestañas: arriba taparía la barra de nivel, que crece a la vez.
        lp.bottomMargin = Math.round(128 * dp);
        lp.leftMargin = px;
        lp.rightMargin = px;
        raiz.addView(aviso, lp);
        raiz.announceForAccessibility(aviso.getText());
        Sonidos.tocar(a, Sonidos.LOGRO);
        if (!android.animation.ValueAnimator.areAnimatorsEnabled()) {
            raiz.postDelayed(() -> raiz.removeView(aviso), 3500);
            return;
        }
        aviso.setAlpha(0f);
        aviso.setTranslationY(24 * dp);
        aviso.setScaleX(0.8f);
        aviso.setScaleY(0.8f);
        aviso.animate().alpha(1f).translationY(0f).scaleX(1f).scaleY(1f).setDuration(320)
                .setInterpolator(new android.view.animation.OvershootInterpolator(2f))
                .withEndAction(() -> aviso.animate().alpha(0f).translationY(-30 * dp).setStartDelay(2600)
                        .setDuration(500).withEndAction(() -> raiz.removeView(aviso)).start())
                .start();
    }
}
