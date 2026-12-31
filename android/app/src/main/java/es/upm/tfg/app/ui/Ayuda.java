package es.upm.tfg.app.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.graphics.drawable.Drawable;
import android.text.Layout;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.TextPaint;
import android.text.style.ClickableSpan;
import android.text.style.ImageSpan;
import android.text.style.ReplacementSpan;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.view.LayoutInflater;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.CompoundButton;
import android.widget.EditText;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AlertDialog;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.bottomsheet.BottomSheetBehavior;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.HojaPalabraBinding;
import es.upm.tfg.app.datos.Glosario;
import es.upm.tfg.app.datos.Glosario.Termino;

/**
 * El «?» de las palabras difíciles. {@link #marcar} resalta en naranja claro la primera vez que sale
 * cada palabra del glosario en un texto y le pone un «?» naranja detrás; al tocarla, la ardilla la
 * explica en una hoja que sube desde abajo, con un ejemplo en bellotas. Fuera de las palabras, el texto sigue dejando pasar los toques a la
 * tarjeta o la fila que lo contiene.
 */
public final class Ayuda {

    private Ayuda() {
    }

    /**
     * Pone el texto en la vista con las palabras del glosario marcadas. Con TalkBack, las palabras
     * son enlaces (ClickableSpan) y se abren desde su menú de enlaces; el toque solo es para el dedo.
     */
    @SuppressLint("ClickableViewAccessibility")
    static void marcar(TextView vista, CharSequence texto) {
        List<Glosario.Coincidencia> palabras = Glosario.buscar(texto);
        if (palabras.isEmpty()) {
            vista.setText(texto);
            return;
        }
        Context c = vista.getContext();
        SpannableStringBuilder s = new SpannableStringBuilder(texto);
        // De atrás adelante, para que insertar el «?» no mueva las posiciones que faltan.
        for (int i = palabras.size() - 1; i >= 0; i--) {
            Glosario.Coincidencia p = palabras.get(i);
            s.insert(p.fin, "\u00A0?"); // espacio que no se parte: el «?» no se queda solo en otra línea
            s.setSpan(new ImageSpan(icono(c, vista.getTextSize()), ImageSpan.ALIGN_BASELINE),
                    p.fin + 1, p.fin + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new Resalte(c), p.inicio, p.fin, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
            s.setSpan(new Palabra(p.termino), p.inicio, p.fin + 2, Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        vista.setLinkTextColor(ContextCompat.getColor(c, R.color.primario));
        vista.setText(s);
        vista.setOnTouchListener(Ayuda::tocar);
    }

    static void marcar(Vacio vista, CharSequence texto) {
        vista.marcar(texto);
    }

    static void marcar(TextView vista, int texto) {
        marcar(vista, vista.getContext().getString(texto));
    }

    /** Textos fijos de menos letras que esto (títulos, etiquetas) no se marcan. */
    private static final int MINIMO_PARA_MARCAR = 40;

    /**
     * Marca los textos fijos de una pantalla (los que vienen del layout, como la explicación de
     * arriba). Se llama al abrir cada pantalla (TfgApp). Se salta botones, campos de texto, listas
     * (sus filas se marcan en su adaptador) y textos cortos o ya marcados.
     */
    public static void marcarPantalla(View v) {
        if (v instanceof RecyclerView || v instanceof EditText || v instanceof CompoundButton
                || v instanceof Button) {
            return;
        }
        if (v instanceof ViewGroup) {
            ViewGroup g = (ViewGroup) v;
            for (int i = 0; i < g.getChildCount(); i++) {
                marcarPantalla(g.getChildAt(i));
            }
        } else if (v instanceof TextView) {
            TextView t = (TextView) v;
            CharSequence texto = t.getText();
            boolean yaMarcado = texto instanceof Spanned
                    && ((Spanned) texto).getSpans(0, texto.length(), Palabra.class).length > 0;
            if (texto != null && texto.length() >= MINIMO_PARA_MARCAR && !yaMarcado) {
                marcar(t, texto.toString());
            }
        }
    }

    /** Marca el mensaje de un diálogo ya enseñado (p. ej., la confirmación de un adelanto). */
    static void marcar(AlertDialog dialogo) {
        TextView mensaje = dialogo.findViewById(android.R.id.message);
        if (mensaje != null && mensaje.getText() != null) {
            marcar(mensaje, mensaje.getText().toString());
        }
    }

    /** La explicación de una palabra, contada por la ardilla, con un botón al diccionario entero. */
    static void mostrar(Context c, Termino t) {
        int[] r = textos(t);
        BottomSheetDialog hoja = new BottomSheetDialog(c);
        HojaPalabraBinding v = HojaPalabraBinding.inflate(LayoutInflater.from(c));
        v.ardilla.setImageResource(Ardilla.dibujo());
        v.palabra.setText(mayuscula(c.getString(r[0])));
        v.texto.setText(c.getString(r[1]));
        v.ejemplo.setText(ejemplo(c, t));
        v.entendido.setOnClickListener(x -> hoja.dismiss());
        v.diccionario.setVisibility(c instanceof GlosarioActivity ? View.GONE : View.VISIBLE);
        v.diccionario.setOnClickListener(x -> {
            hoja.dismiss();
            abrirDiccionario(c);
        });
        hoja.setContentView(v.getRoot());
        hoja.getBehavior().setState(BottomSheetBehavior.STATE_EXPANDED);
        hoja.getBehavior().setSkipCollapsed(true);
        hoja.show();
    }

    static String mayuscula(String s) {
        return s.isEmpty() ? s : Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /** «Por ejemplo, con 100 monedas…»: el ejemplo está escrito como frase suelta. */
    static String ejemplo(Context c, Termino t) {
        String e = c.getString(textos(t)[2]);
        return c.getString(R.string.glosario_ejemplo, Character.toLowerCase(e.charAt(0)) + e.substring(1));
    }

    static void abrirDiccionario(Context c) {
        if (!(c instanceof GlosarioActivity)) {
            c.startActivity(new Intent(c, GlosarioActivity.class));
        }
    }

    /** Palabra, explicación y ejemplo (en strings.xml). */
    static int[] textos(Termino t) {
        switch (t) {
            case INTERES_COMPUESTO: return new int[]{R.string.glosario_interes_compuesto, R.string.glosario_interes_compuesto_texto, R.string.glosario_interes_compuesto_ejemplo};
            case INTERES_SIMPLE: return new int[]{R.string.glosario_interes_simple, R.string.glosario_interes_simple_texto, R.string.glosario_interes_simple_ejemplo};
            case INTERES: return new int[]{R.string.glosario_interes, R.string.glosario_interes_texto, R.string.glosario_interes_ejemplo};
            case PORCENTAJE: return new int[]{R.string.glosario_porcentaje, R.string.glosario_porcentaje_texto, R.string.glosario_porcentaje_ejemplo};
            case AHORRAR: return new int[]{R.string.glosario_ahorrar, R.string.glosario_ahorrar_texto, R.string.glosario_ahorrar_ejemplo};
            case PAGA: return new int[]{R.string.glosario_paga, R.string.glosario_paga_texto, R.string.glosario_paga_ejemplo};
            case MONEDA: return new int[]{R.string.glosario_moneda, R.string.glosario_moneda_texto, R.string.glosario_moneda_ejemplo};
            case MONEDERO: return new int[]{R.string.glosario_monedero, R.string.glosario_monedero_texto, R.string.glosario_monedero_ejemplo};
            case META: return new int[]{R.string.glosario_meta, R.string.glosario_meta_texto, R.string.glosario_meta_ejemplo};
            case HUCHA_BLOQUEADA: return new int[]{R.string.glosario_hucha_bloqueada, R.string.glosario_hucha_bloqueada_texto, R.string.glosario_hucha_bloqueada_ejemplo};
            case INFLACION: return new int[]{R.string.glosario_inflacion, R.string.glosario_inflacion_texto, R.string.glosario_inflacion_ejemplo};
            case PRESUPUESTO: return new int[]{R.string.glosario_presupuesto, R.string.glosario_presupuesto_texto, R.string.glosario_presupuesto_ejemplo};
            case PRECIO_UNIDAD: return new int[]{R.string.glosario_precio_unidad, R.string.glosario_precio_unidad_texto, R.string.glosario_precio_unidad_ejemplo};
            case OFERTA_DEMANDA: return new int[]{R.string.glosario_oferta_demanda, R.string.glosario_oferta_demanda_texto, R.string.glosario_oferta_demanda_ejemplo};
            case SUSCRIPCION: return new int[]{R.string.glosario_suscripcion, R.string.glosario_suscripcion_texto, R.string.glosario_suscripcion_ejemplo};
            case PRESTAMO: return new int[]{R.string.glosario_prestamo, R.string.glosario_prestamo_texto, R.string.glosario_prestamo_ejemplo};
            case DEUDA: return new int[]{R.string.glosario_deuda, R.string.glosario_deuda_texto, R.string.glosario_deuda_ejemplo};
            case PLAZO: return new int[]{R.string.glosario_plazo, R.string.glosario_plazo_texto, R.string.glosario_plazo_ejemplo};
            case COMISION: return new int[]{R.string.glosario_comision, R.string.glosario_comision_texto, R.string.glosario_comision_ejemplo};
            case ADELANTO: return new int[]{R.string.glosario_adelanto, R.string.glosario_adelanto_texto, R.string.glosario_adelanto_ejemplo};
            case IMPUESTO: return new int[]{R.string.glosario_impuesto, R.string.glosario_impuesto_texto, R.string.glosario_impuesto_ejemplo};
            case BIEN_COMUN: return new int[]{R.string.glosario_bien_comun, R.string.glosario_bien_comun_texto, R.string.glosario_bien_comun_ejemplo};
            case RESPALDO: return new int[]{R.string.glosario_respaldo, R.string.glosario_respaldo_texto, R.string.glosario_respaldo_ejemplo};
            case DONACION: return new int[]{R.string.glosario_donacion, R.string.glosario_donacion_texto, R.string.glosario_donacion_ejemplo};
            case SERVICIO: return new int[]{R.string.glosario_servicio, R.string.glosario_servicio_texto, R.string.glosario_servicio_ejemplo};
            case COMPRA_IMPULSIVA: return new int[]{R.string.glosario_compra_impulsiva, R.string.glosario_compra_impulsiva_texto, R.string.glosario_compra_impulsiva_ejemplo};
            case TRANSFERENCIA: return new int[]{R.string.glosario_transferencia, R.string.glosario_transferencia_texto, R.string.glosario_transferencia_ejemplo};
            case TIPO_CAMBIO: return new int[]{R.string.glosario_tipo_cambio, R.string.glosario_tipo_cambio_texto, R.string.glosario_tipo_cambio_ejemplo};
            case COSTE_OPORTUNIDAD: return new int[]{R.string.glosario_coste_oportunidad, R.string.glosario_coste_oportunidad_texto, R.string.glosario_coste_oportunidad_ejemplo};
            case GRATIFICACION_DIFERIDA: return new int[]{R.string.glosario_gratificacion_diferida, R.string.glosario_gratificacion_diferida_texto, R.string.glosario_gratificacion_diferida_ejemplo};
            case PODER_ADQUISITIVO: return new int[]{R.string.glosario_poder_adquisitivo, R.string.glosario_poder_adquisitivo_texto, R.string.glosario_poder_adquisitivo_ejemplo};
            case EMPRENDER: return new int[]{R.string.glosario_emprender, R.string.glosario_emprender_texto, R.string.glosario_emprender_ejemplo};
            default: throw new IllegalArgumentException(t.name());
        }
    }

    private static Drawable icono(Context c, float tamano) {
        Drawable d = ContextCompat.getDrawable(c, R.drawable.ic_ayuda_palabra).mutate();
        int lado = Math.round(tamano * 0.95f);
        d.setBounds(0, 0, lado, lado);
        return d;
    }

    /**
     * Solo se queda el toque si cae en una palabra marcada; si no, lo deja pasar (como haría el
     * texto sin enlaces), para que pulsar la tarjeta siga funcionando.
     */
    private static boolean tocar(View v, MotionEvent e) {
        TextView t = (TextView) v;
        if (!(t.getText() instanceof Spanned) || t.getLayout() == null) {
            return false;
        }
        int accion = e.getActionMasked();
        if (accion != MotionEvent.ACTION_DOWN && accion != MotionEvent.ACTION_UP) {
            return false;
        }
        Layout l = t.getLayout();
        int x = (int) e.getX() - t.getTotalPaddingLeft() + t.getScrollX();
        int y = (int) e.getY() - t.getTotalPaddingTop() + t.getScrollY();
        int linea = l.getLineForVertical(y);
        if (x < l.getLineLeft(linea) || x > l.getLineRight(linea)) {
            return false;
        }
        int pos = l.getOffsetForHorizontal(linea, x);
        Palabra[] p = ((Spanned) t.getText()).getSpans(pos, pos, Palabra.class);
        if (p.length == 0) {
            return false;
        }
        if (accion == MotionEvent.ACTION_UP) {
            p[0].onClick(t);
            t.performClick();
        }
        return true;
    }

    /** Una palabra marcada y su «?»: abren la explicación (y son un enlace para TalkBack). */
    private static final class Palabra extends ClickableSpan {
        private final Termino termino;

        Palabra(Termino termino) {
            this.termino = termino;
        }

        @Override
        public void onClick(@NonNull View v) {
            mostrar(v.getContext(), termino);
        }

        @Override
        public void updateDrawState(@NonNull TextPaint p) {
            // Sin subrayado ni color de enlace: la palabra la dibuja Resalte.
            p.setUnderlineText(false);
        }
    }

    /**
     * La palabra sobre un fondo naranja claro redondeado y en negrita, como las etiquetas de la app.
     * Una palabra resaltada no se parte entre dos líneas (las del diccionario son cortas).
     */
    static final class Resalte extends ReplacementSpan {
        private final int fondo;
        private final int tinta;
        private final float margen;
        private final float radio;

        Resalte(Context c) {
            fondo = ContextCompat.getColor(c, R.color.acento_claro);
            tinta = ContextCompat.getColor(c, R.color.resalte_tinta);
            float dp = c.getResources().getDisplayMetrics().density;
            margen = 4 * dp;
            radio = 8 * dp;
        }

        private static Paint negrita(Paint p) {
            Paint n = new Paint(p);
            n.setTypeface(Typeface.create(p.getTypeface(), Typeface.BOLD));
            return n;
        }

        @Override
        public int getSize(@NonNull Paint p, CharSequence texto, int inicio, int fin, Paint.FontMetricsInt fm) {
            if (fm != null) {
                p.getFontMetricsInt(fm);
            }
            return Math.round(negrita(p).measureText(texto, inicio, fin) + 2 * margen);
        }

        @Override
        public void draw(@NonNull Canvas canvas, CharSequence texto, int inicio, int fin, float x, int arriba, int y,
                int abajo, @NonNull Paint p) {
            Paint n = negrita(p);
            Paint.FontMetrics fm = n.getFontMetrics();
            float ancho = n.measureText(texto, inicio, fin) + 2 * margen;
            n.setColor(fondo);
            canvas.drawRoundRect(new RectF(x, y + fm.ascent - margen / 2, x + ancho, y + fm.descent + margen / 2),
                    radio, radio, n);
            n.setColor(tinta);
            canvas.drawText(texto, inicio, fin, x + margen, y, n);
        }
    }
}
