package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.util.AttributeSet;
import android.view.View;

import androidx.core.content.ContextCompat;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;

/**
 * Barra de la megahucha: un trozo por cada miembro que ha aportado, en su color y de largo según lo
 * que ha puesto sobre la meta, separados por una rayita blanca; lo que falta queda en naranja claro.
 */
public class BarraAportes extends View {

    private final Paint pintura = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final RectF caja = new RectF();
    private final Path recorte = new Path();
    private final List<long[]> trozos = new ArrayList<>();
    private long meta = 1;

    public BarraAportes(Context context, AttributeSet attrs) {
        super(context, attrs);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    void poner(Dto.Megahucha m) {
        trozos.clear();
        meta = Math.max(1, m.meta);
        for (Dto.AportacionMiembro a : m.aportaciones) {
            if (a.total > 0) {
                trozos.add(new long[] {a.miembroId, a.total});
            }
        }
        invalidate();
    }

    @Override
    protected void onDraw(Canvas canvas) {
        float ancho = getWidth();
        float alto = getHeight();
        float radio = alto / 2f;
        caja.set(0, 0, ancho, alto);
        recorte.reset();
        recorte.addRoundRect(caja, radio, radio, Path.Direction.CW);
        canvas.save();
        canvas.clipPath(recorte);
        pintura.setColor(ContextCompat.getColor(getContext(), R.color.acento_claro));
        canvas.drawRect(caja, pintura);
        float hueco = 2 * getResources().getDisplayMetrics().density;
        float x = 0;
        for (long[] t : trozos) {
            float largo = Math.min(ancho - x, ancho * t[1] / (float) meta);
            if (largo <= 0) {
                break;
            }
            pintura.setColor(ColoresMiembro.vivo(t[0]));
            canvas.drawRect(x, 0, x + largo, alto, pintura);
            x += largo;
            if (x < ancho) {
                pintura.setColor(0xFFFFFFFF);
                canvas.drawRect(x, 0, Math.min(ancho, x + hueco), alto, pintura);
                x += hueco;
            }
        }
        canvas.restore();
    }
}
