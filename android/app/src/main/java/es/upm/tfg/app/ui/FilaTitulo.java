package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.res.TypedArray;
import android.util.AttributeSet;
import android.view.View;
import android.view.ViewGroup;

import es.upm.tfg.app.R;

/**
 * Título a la izquierda y cifra a la derecha, pero sin que la cifra aplaste el título: si los dos
 * caben, van en la misma línea; si no, el título se parte en líneas mientras la cifra ocupe poco
 * (hasta el 40 % del ancho); y si la cifra es larga («40 monedas de 120 monedas» con letra grande),
 * baja debajo del título. Espera dos hijos: el título y la cifra (que puede estar oculta). La
 * «cifra» puede ser también un grupo, como la recompensa y el botón «¡Hecha!» de las tareas; con
 * {@code app:centrarCifra="true"} se centra en vertical cuando va al lado del título.
 */
public class FilaTitulo extends ViewGroup {

    private static final float CIFRA_MAXIMA = 0.4f;
    private final int separacion;
    private final boolean centrarCifra;
    private boolean apilada;

    public FilaTitulo(Context context) {
        this(context, null);
    }

    public FilaTitulo(Context context, AttributeSet attrs) {
        super(context, attrs);
        separacion = Math.round(12 * getResources().getDisplayMetrics().density);
        TypedArray a = context.obtainStyledAttributes(attrs, R.styleable.FilaTitulo);
        centrarCifra = a.getBoolean(R.styleable.FilaTitulo_centrarCifra, false);
        a.recycle();
    }

    @Override
    protected void onMeasure(int anchoSpec, int altoSpec) {
        View titulo = getChildAt(0);
        View cifra = getChildAt(1);
        int ancho = MeasureSpec.getSize(anchoSpec) - getPaddingLeft() - getPaddingRight();
        int libre = MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.AT_MOST);
        int alto = MeasureSpec.makeMeasureSpec(0, MeasureSpec.UNSPECIFIED);
        boolean conCifra = cifra != null && cifra.getVisibility() != GONE;
        apilada = false;
        if (!conCifra) {
            titulo.measure(MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.EXACTLY), alto);
            setMeasuredDimension(MeasureSpec.getSize(anchoSpec),
                    titulo.getMeasuredHeight() + getPaddingTop() + getPaddingBottom());
            return;
        }
        cifra.measure(libre, alto);
        titulo.measure(libre, alto);
        int cifraAncho = cifra.getMeasuredWidth();
        if (!apilar(titulo.getMeasuredWidth(), cifraAncho, ancho, separacion)) {
            int resto = Math.max(0, ancho - separacion - cifraAncho);
            titulo.measure(MeasureSpec.makeMeasureSpec(resto, MeasureSpec.EXACTLY), alto);
            int h = Math.max(titulo.getMeasuredHeight(), cifra.getMeasuredHeight());
            setMeasuredDimension(MeasureSpec.getSize(anchoSpec), h + getPaddingTop() + getPaddingBottom());
        } else {
            apilada = true;
            titulo.measure(MeasureSpec.makeMeasureSpec(ancho, MeasureSpec.EXACTLY), alto);
            setMeasuredDimension(MeasureSpec.getSize(anchoSpec),
                    titulo.getMeasuredHeight() + cifra.getMeasuredHeight() + getPaddingTop() + getPaddingBottom());
        }
    }

    /**
     * Si la cifra tiene que bajar debajo del título: solo cuando no caben en la misma línea y además
     * la cifra ocupa más del 40 % del ancho (si es corta, es mejor que el título se parta en líneas).
     */
    static boolean apilar(int tituloAncho, int cifraAncho, int ancho, int separacion) {
        boolean cabenJuntos = tituloAncho + separacion + cifraAncho <= ancho;
        return !cabenJuntos && cifraAncho > ancho * CIFRA_MAXIMA;
    }

    @Override
    protected void onLayout(boolean cambio, int l, int t, int r, int b) {
        View titulo = getChildAt(0);
        View cifra = getChildAt(1);
        int x = getPaddingLeft();
        int y = getPaddingTop();
        int ancho = r - l - getPaddingLeft() - getPaddingRight();
        boolean rtl = getLayoutDirection() == LAYOUT_DIRECTION_RTL;
        int tx = rtl ? x + ancho - titulo.getMeasuredWidth() : x;
        titulo.layout(tx, y, tx + titulo.getMeasuredWidth(), y + titulo.getMeasuredHeight());
        if (cifra == null || cifra.getVisibility() == GONE) {
            return;
        }
        int cw = cifra.getMeasuredWidth();
        int ch = cifra.getMeasuredHeight();
        if (apilada) {
            int cy = y + titulo.getMeasuredHeight();
            int cx = rtl ? x + ancho - cw : x;
            cifra.layout(cx, cy, cx + cw, cy + ch);
        } else {
            int cx = rtl ? x : x + ancho - cw;
            int cy = centrarCifra ? y + Math.max(0, (titulo.getMeasuredHeight() - ch) / 2) : y;
            cifra.layout(cx, cy, cx + cw, cy + ch);
        }
    }
}
