package es.upm.tfg.app.ui;

import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;

/** La bellota de la maqueta, dibujada con Canvas en una rejilla centrada en (0, 0) de unos 22 × 33. */
final class Bellota {

    private final Path cuerpo = new Path();
    private final Path capucha = new Path();
    private final Path brillo = new Path();
    private final Paint relleno = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Paint trazo = new Paint(Paint.ANTI_ALIAS_FLAG);

    Bellota() {
        cuerpo.moveTo(-9, -2);
        cuerpo.quadTo(-9, 12, 0, 17);
        cuerpo.quadTo(9, 12, 9, -2);
        cuerpo.close();
        capucha.moveTo(-11, -1);
        capucha.quadTo(-11, -11, 0, -11);
        capucha.quadTo(11, -11, 11, -1);
        capucha.close();
        brillo.moveTo(-6, 0);
        brillo.quadTo(-6, 8, -2, 12);
        trazo.setStyle(Paint.Style.STROKE);
        trazo.setStrokeCap(Paint.Cap.ROUND);
    }

    /** Dibuja una bellota en ({@code x}, {@code y}) con escala {@code s} y giro en grados. */
    void dibujar(Canvas canvas, float x, float y, float s, float giro) {
        canvas.save();
        canvas.translate(x, y);
        canvas.rotate(giro);
        canvas.scale(s, s);
        relleno.setColor(0xFFE39A45);
        canvas.drawPath(cuerpo, relleno);
        trazo.setColor(0xFFF8C98B);
        trazo.setStrokeWidth(2.5f);
        canvas.drawPath(brillo, trazo);
        relleno.setColor(0xFF8A4B1E);
        canvas.drawPath(capucha, relleno);
        trazo.setColor(0xFF8A4B1E);
        trazo.setStrokeWidth(3);
        canvas.drawLine(0, -11, 0, -16, trazo);
        canvas.restore();
    }
}
