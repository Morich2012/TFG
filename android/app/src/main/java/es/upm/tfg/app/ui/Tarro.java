package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import es.upm.tfg.app.R;

/**
 * Una hucha dibujada como un tarro que se llena de bellotas (maqueta del bloque 8). Se dibuja con
 * Canvas sobre una rejilla de 120 × 140, como el SVG de la maqueta, y se escala al tamaño de la vista.
 * Al cambiar de nivel sube poco a poco, salvo que el móvil tenga las animaciones desactivadas.
 */
public class Tarro extends View {

    private static final float ANCHO = 120f;
    private static final float ALTO = 140f;

    private final Path forma = new Path();
    private final Bellota bellota = new Bellota();
    private final Path arco = new Path();
    private final RectF tapa = new RectF(22, 8, 98, 26);
    private final RectF caja = new RectF(50, 74, 70, 89);
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);
    private int azul;
    /** Emoji que ha elegido el hijo para su hucha, o null. */
    private String dibujo;
    private final Paint letra = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int azulOscuro;
    /** Porcentaje dibujado ahora (puede ir animándose hacia el real). */
    private float dibujado = -1;
    private boolean bloqueado;
    private ValueAnimator animacion;
    /** 0-1 mientras las bellotas botan al tocar el tarro; -1 si están quietas. */
    private float bote = -1;
    private ValueAnimator botando;

    public Tarro(Context context, AttributeSet attrs) {
        super(context, attrs);
        azul = ContextCompat.getColor(context, R.color.primario);
        azulOscuro = ContextCompat.getColor(context, R.color.primario_oscuro);
        forma.moveTo(28, 24);
        forma.lineTo(92, 24);
        forma.quadTo(92, 34, 102, 40);
        forma.quadTo(110, 45, 110, 56);
        forma.lineTo(110, 112);
        forma.quadTo(110, 132, 90, 132);
        forma.lineTo(30, 132);
        forma.quadTo(10, 132, 10, 112);
        forma.lineTo(10, 56);
        forma.quadTo(10, 45, 18, 40);
        forma.quadTo(28, 34, 28, 24);
        forma.close();
        arco.moveTo(54, 74);
        arco.lineTo(54, 69);
        arco.arcTo(new RectF(54, 63, 66, 75), 180, 180);
        arco.lineTo(66, 74);
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeCap(Paint.Cap.ROUND);
        letra.setTextAlign(Paint.Align.CENTER);
        letra.setTextSize(26);
    }

    /** El dibujo y el color de tapa que ha elegido el hijo (campo {@code icono} de la hucha). */
    public void estilo(@androidx.annotation.Nullable String icono) {
        EstiloHucha e = EstiloHucha.de(icono);
        azul = e.colorTapa();
        dibujo = e.dibujo == null || e.dibujo.isEmpty() ? null : e.dibujo;
        invalidate();
    }

    /** Lo lleno que está (0-100) y si la hucha está bloqueada (se dibuja un candado). */
    public void poner(int porcentaje, boolean bloqueado) {
        float objetivo = Math.max(0, Math.min(100, porcentaje));
        this.bloqueado = bloqueado;
        if (animacion != null) {
            animacion.cancel();
        }
        if (dibujado < 0 || !ValueAnimator.areAnimatorsEnabled() || !isAttachedToWindow()) {
            dibujado = objetivo;
            invalidate();
            return;
        }
        animacion = ValueAnimator.ofFloat(dibujado, objetivo);
        animacion.setDuration(700);
        animacion.addUpdateListener(a -> {
            dibujado = (float) a.getAnimatedValue();
            invalidate();
        });
        animacion.start();
    }

    @Override
    protected void onDetachedFromWindow() {
        if (animacion != null) {
            animacion.end();
        }
        super.onDetachedFromWindow();
    }

    /** Al tocarlo: las bellotas de dentro botan en ola y el tarro se aplasta un poco y rebota. */
    void agitar() {
        Sonidos.bellotas(getContext(), 3);
        if (!ValueAnimator.areAnimatorsEnabled()) {
            return;
        }
        if (botando != null) {
            botando.cancel();
        }
        botando = ValueAnimator.ofFloat(0f, 1f);
        botando.setDuration(900);
        botando.addUpdateListener(x -> {
            bote = (float) x.getAnimatedValue();
            invalidate();
        });
        botando.addListener(new android.animation.AnimatorListenerAdapter() {
            @Override
            public void onAnimationEnd(android.animation.Animator a) {
                bote = -1;
                invalidate();
            }
        });
        botando.start();
        setPivotX(getWidth() / 2f);
        setPivotY(getHeight());
        animate().cancel();
        animate().scaleX(1.06f).scaleY(0.94f).setDuration(100).withEndAction(() ->
                animate().scaleX(1f).scaleY(1f).setDuration(380)
                        .setInterpolator(new android.view.animation.OvershootInterpolator(3f)).start()).start();
    }

    @Override
    protected void onMeasure(int anchoSpec, int altoSpec) {
        // Mantiene la proporción del dibujo a partir del ancho.
        int ancho = MeasureSpec.getSize(anchoSpec);
        setMeasuredDimension(ancho, resolveSize(Math.round(ancho * ALTO / ANCHO), altoSpec));
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float escala = Math.min(getWidth() / ANCHO, getHeight() / ALTO);
        canvas.save();
        canvas.translate((getWidth() - ANCHO * escala) / 2, (getHeight() - ALTO * escala) / 2);
        canvas.scale(escala, escala);

        relleno.setColor(0xFFDCEBFF);
        canvas.drawPath(forma, relleno);
        float p = Math.max(0, dibujado);
        float arriba = 126 - 96 * p / 100;
        canvas.save();
        canvas.clipPath(forma);
        if (p > 0) {
            relleno.setColor(0xFFFFD9A8);
            canvas.drawRect(10, arriba, 110, 136, relleno);
            int fila = 0;
            for (float y = 118; y > arriba + 6; y -= 20, fila++) {
                for (int i = 0; i < 5; i++) {
                    float dy = 0;
                    float giro = 0;
                    if (bote >= 0) {
                        // Una ola: botan de izquierda a derecha y de abajo arriba, una detrás de otra.
                        float q = (bote - i * 0.07f - fila * 0.05f) / 0.5f;
                        if (q > 0 && q < 1) {
                            dy = -(float) Math.sin(Math.PI * q) * 9;
                            giro = (float) Math.sin(Math.PI * 2 * q) * 14;
                        }
                    }
                    bellota.dibujar(canvas, 22 + i * 19 + (fila % 2 == 1 ? 9 : 0), y + dy, .85f, giro);
                }
            }
        }
        canvas.restore();

        trazo.setColor(0xFF7FAEE8);
        trazo.setStrokeWidth(4);
        canvas.drawPath(forma, trazo);
        trazo.setColor(0xCCFFFFFF);
        trazo.setStrokeWidth(6);
        canvas.drawLine(22, 60, 22, 96, trazo);
        relleno.setColor(azul);
        canvas.drawRoundRect(tapa, 6, 6, relleno);
        if (bloqueado) {
            dibujarCandado(canvas);
        } else if (dibujo != null) {
            // Como una etiqueta pegada al cristal, con el dibujo que ha elegido.
            relleno.setColor(0xFFFFFFFF);
            canvas.drawCircle(60, 74, 19, relleno);
            trazo.setColor(azul);
            trazo.setStrokeWidth(3);
            canvas.drawCircle(60, 74, 19, trazo);
            Paint.FontMetrics m = letra.getFontMetrics();
            canvas.drawText(dibujo, 60, 74 - (m.ascent + m.descent) / 2, letra);
        }
        canvas.restore();
    }

    private void dibujarCandado(Canvas canvas) {
        relleno.setColor(0xFFFFFFFF);
        canvas.drawCircle(60, 76, 20, relleno);
        trazo.setColor(azulOscuro);
        trazo.setStrokeWidth(3);
        canvas.drawCircle(60, 76, 20, trazo);
        relleno.setColor(azulOscuro);
        canvas.drawRoundRect(caja, 3, 3, relleno);
        trazo.setStrokeWidth(3.5f);
        canvas.drawPath(arco, trazo);
    }
}
