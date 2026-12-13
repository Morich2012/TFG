package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntConsumer;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.res.TypedArray;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.util.TypedValue;
import android.view.MotionEvent;
import android.view.View;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.core.content.ContextCompat;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;

/**
 * Saldo al final de cada periodo en barras apiladas: el monedero abajo y las huchas encima, para
 * ver de un vistazo cuánto de su dinero tiene guardado. Barras finas con un hueco de 2 dp entre
 * los dos tramos y el extremo redondeado; los colores son los dos primeros de una paleta probada
 * para daltonismo, y nunca van solos: hay leyenda y, al tocar una barra, sus cifras en texto.
 */
public class GraficaSaldo extends View {

    private final Paint monedero = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint huchas = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint seleccion = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint eje = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint texto = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float dp;
    private final List<Dto.PuntoSaldo> puntos = new ArrayList<>();
    private List<String> etiquetas = new ArrayList<>();
    private int elegido = -1;
    private IntConsumer alElegir;

    public GraficaSaldo(Context c, @Nullable AttributeSet a) {
        super(c, a);
        dp = getResources().getDisplayMetrics().density;
        monedero.setColor(ContextCompat.getColor(c, R.color.serie_monedero));
        huchas.setColor(ContextCompat.getColor(c, R.color.serie_huchas));
        TypedArray t = c.obtainStyledAttributes(new int[] {android.R.attr.textColorSecondary});
        int gris = t.getColor(0, 0xFF757575);
        t.recycle();
        eje.setColor(gris);
        eje.setStrokeWidth(dp);
        texto.setColor(gris);
        texto.setTextSize(TypedValue.applyDimension(TypedValue.COMPLEX_UNIT_SP, 11, getResources().getDisplayMetrics()));
        seleccion.setColor(gris);
        seleccion.setAlpha(40);
    }

    /** {@code etiquetas}: el nombre corto de cada periodo, en el mismo orden que los puntos. */
    void mostrar(List<Dto.PuntoSaldo> datos, List<String> etiquetas) {
        puntos.clear();
        if (datos != null) {
            puntos.addAll(datos);
        }
        this.etiquetas = etiquetas;
        elegido = puntos.isEmpty() ? -1 : puntos.size() - 1;
        invalidate();
    }

    /** Se llama con el índice del periodo que toca el usuario. */
    void alElegir(IntConsumer accion) {
        alElegir = accion;
    }

    private long maximo() {
        long max = 1;
        for (Dto.PuntoSaldo p : puntos) {
            max = Math.max(max, Math.max(0, p.monedero) + Math.max(0, p.huchas));
        }
        return max;
    }

    private float abajo() {
        return getHeight() - getPaddingBottom() - 18 * dp;
    }

    private float arriba() {
        return getPaddingTop() + 16 * dp;
    }

    private float ancho() {
        return (getWidth() - getPaddingLeft() - getPaddingRight()) / (float) Math.max(1, puntos.size());
    }

    @Override
    protected void onDraw(@NonNull Canvas c) {
        super.onDraw(c);
        if (puntos.isEmpty()) {
            return;
        }
        float base = abajo();
        float alto = base - arriba();
        float hueco = ancho();
        float barra = Math.min(hueco * 0.6f, 24 * dp);
        long max = maximo();
        c.drawText(Textos.numero(max), getPaddingLeft(), arriba() - 4 * dp, texto);
        for (int i = 0; i < puntos.size(); i++) {
            Dto.PuntoSaldo p = puntos.get(i);
            float centro = getPaddingLeft() + hueco * (i + 0.5f);
            if (i == elegido) {
                c.drawRect(centro - hueco / 2, arriba(), centro + hueco / 2, base, seleccion);
            }
            float hMonedero = alto * Math.max(0, p.monedero) / max;
            float hHuchas = alto * Math.max(0, p.huchas) / max;
            float izq = centro - barra / 2;
            float der = centro + barra / 2;
            boolean conHuchas = hHuchas > 0;
            tramo(c, izq, base - hMonedero, der, base, !conHuchas, monedero);
            if (conHuchas) {
                float inicio = base - hMonedero - (hMonedero > 0 ? 2 * dp : 0);
                tramo(c, izq, inicio - hHuchas, der, inicio, true, huchas);
            }
        }
        c.drawLine(getPaddingLeft(), base, getWidth() - getPaddingRight(), base, eje);
        // Solo la primera y la última etiqueta: con más se pisan.
        if (!etiquetas.isEmpty()) {
            float y = base + 14 * dp;
            c.drawText(etiquetas.get(0), getPaddingLeft(), y, texto);
            String ultima = etiquetas.get(etiquetas.size() - 1);
            c.drawText(ultima, getWidth() - getPaddingRight() - texto.measureText(ultima), y, texto);
        }
    }

    /** Un rectángulo con las esquinas de arriba redondeadas (4 dp) si es el tramo final. */
    private void tramo(Canvas c, float izq, float sup, float der, float inf, boolean redondo, Paint p) {
        if (inf - sup <= 0) {
            return;
        }
        if (!redondo) {
            c.drawRect(izq, sup, der, inf, p);
            return;
        }
        float r = Math.min(4 * dp, inf - sup);
        Path camino = new Path();
        camino.addRoundRect(new RectF(izq, sup, der, inf), new float[] {r, r, r, r, 0, 0, 0, 0}, Path.Direction.CW);
        c.drawPath(camino, p);
    }

    @SuppressLint("ClickableViewAccessibility")
    @Override
    public boolean onTouchEvent(MotionEvent e) {
        if (puntos.isEmpty()) {
            return false;
        }
        // Toda la columna del periodo es zona táctil, no solo la barra.
        int i = (int) ((e.getX() - getPaddingLeft()) / ancho());
        i = Math.max(0, Math.min(puntos.size() - 1, i));
        if (i != elegido) {
            elegido = i;
            invalidate();
            if (alElegir != null) {
                alElegir.accept(i);
            }
        }
        return true;
    }
}
