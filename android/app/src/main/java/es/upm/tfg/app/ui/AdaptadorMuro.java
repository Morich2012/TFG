package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.ZonedDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.graphics.Typeface;
import android.graphics.drawable.Drawable;
import android.text.SpannableStringBuilder;
import android.text.Spanned;
import android.text.style.StyleSpan;
import android.view.Gravity;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.appcompat.content.res.AppCompatResources;
import androidx.core.content.ContextCompat;
import androidx.core.graphics.drawable.DrawableCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemMuroAvisoBinding;
import es.upm.tfg.app.databinding.ItemMuroDiaBinding;
import es.upm.tfg.app.databinding.ItemMuroMioBinding;
import es.upm.tfg.app.databinding.ItemMuroOtroBinding;
import es.upm.tfg.app.databinding.PopupReaccionesBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * El muro del Clan como un chat: del más antiguo arriba al más nuevo abajo, con un separador por
 * día. Los mensajes propios van a la derecha en azul; los de los demás, a la izquierda con su cara
 * y su nombre en su color; los avisos automáticos (logros, aportaciones, megahucha llena), en el
 * centro. Debajo de cada uno, las reacciones que tiene (la propia resaltada; tocarla la quita). Al
 * tocar un mensaje salen las cuatro reacciones y, si se puede, la papelera; al mantenerlo pulsado se
 * borra (tras confirmar) si se puede.
 */
final class AdaptadorMuro extends ListAdapter<AdaptadorMuro.Elemento, RecyclerView.ViewHolder> {

    /** Los cuatro emojis fijos, en el orden en que salen, con su nombre para TalkBack. */
    static final String[] EMOJIS = {"APLAUSO", "CORAZON", "RISA", "FUERZA"};
    private static final String[] DIBUJOS = {"👏", "❤️", "😄", "💪"};
    private static final int[] NOMBRES = {R.string.reaccion_aplauso, R.string.reaccion_corazon,
            R.string.reaccion_risa, R.string.reaccion_fuerza};

    private static final int DIA = 0;
    private static final int AVISO = 1;
    private static final int OTRO = 2;
    private static final int MIO = 3;

    /** Un separador de día (mensaje null) o un mensaje. */
    static final class Elemento {
        final String dia;
        final Dto.MensajeMuro mensaje;

        private Elemento(String dia, Dto.MensajeMuro mensaje) {
            this.dia = dia;
            this.mensaje = mensaje;
        }
    }

    private final long yo;
    private final BiConsumer<Dto.MensajeMuro, String> alReaccionar;
    private final Consumer<Dto.MensajeMuro> alBorrar;

    AdaptadorMuro(long yo, BiConsumer<Dto.MensajeMuro, String> alReaccionar, Consumer<Dto.MensajeMuro> alBorrar) {
        super(new DiffUtil.ItemCallback<Elemento>() {
            @Override
            public boolean areItemsTheSame(@NonNull Elemento a, @NonNull Elemento b) {
                return a.mensaje == null ? b.mensaje == null && a.dia.equals(b.dia)
                        : b.mensaje != null && a.mensaje.id == b.mensaje.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Elemento a, @NonNull Elemento b) {
                if (a.mensaje == null) {
                    return true;
                }
                Dto.MensajeMuro x = a.mensaje;
                Dto.MensajeMuro y = b.mensaje;
                return Objects.equals(x.reacciones, y.reacciones) && Objects.equals(x.miReaccion, y.miReaccion)
                        && Objects.equals(x.texto, y.texto) && x.puedoBorrar == y.puedoBorrar
                        && Objects.equals(x.autorNombre, y.autorNombre) && Objects.equals(x.autorAvatar, y.autorAvatar);
            }
        });
        this.yo = yo;
        this.alReaccionar = alReaccionar;
        this.alBorrar = alBorrar;
    }

    /**
     * Pone los mensajes (el servidor los da del más nuevo al más antiguo) en orden de chat, con el
     * separador de cada día delante de su primer mensaje.
     */
    void poner(Context c, List<Dto.MensajeMuro> delMasNuevo, Runnable alTerminar) {
        List<Elemento> lista = new ArrayList<>();
        String diaAnterior = null;
        for (int i = delMasNuevo.size() - 1; i >= 0; i--) {
            Dto.MensajeMuro m = delMasNuevo.get(i);
            String dia = dia(c, m.creadoEn);
            if (!dia.equals(diaAnterior)) {
                lista.add(new Elemento(dia, null));
                diaAnterior = dia;
            }
            lista.add(new Elemento(null, m));
        }
        submitList(lista, alTerminar);
    }

    @Override
    public int getItemViewType(int posicion) {
        Dto.MensajeMuro m = getItem(posicion).mensaje;
        if (m == null) {
            return DIA;
        }
        if (!"MENSAJE".equals(m.tipo)) {
            return AVISO;
        }
        return m.autorId == yo ? MIO : OTRO;
    }

    private static final class Fila extends RecyclerView.ViewHolder {
        final androidx.viewbinding.ViewBinding b;

        Fila(androidx.viewbinding.ViewBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    @NonNull
    @Override
    public RecyclerView.ViewHolder onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        LayoutInflater i = LayoutInflater.from(padre.getContext());
        return new Fila(switch (tipo) {
            case DIA -> ItemMuroDiaBinding.inflate(i, padre, false);
            case AVISO -> ItemMuroAvisoBinding.inflate(i, padre, false);
            case MIO -> ItemMuroMioBinding.inflate(i, padre, false);
            default -> ItemMuroOtroBinding.inflate(i, padre, false);
        });
    }

    @Override
    public void onBindViewHolder(@NonNull RecyclerView.ViewHolder fila, int posicion) {
        Elemento e = getItem(posicion);
        androidx.viewbinding.ViewBinding b = ((Fila) fila).b;
        Context c = b.getRoot().getContext();
        if (b instanceof ItemMuroDiaBinding d) {
            d.dia.setText(e.dia);
            return;
        }
        Dto.MensajeMuro m = e.mensaje;
        if (b instanceof ItemMuroAvisoBinding a) {
            pintarAviso(a.texto, m);
            a.cuando.setText(hora(m.creadoEn));
            a.texto.setOnClickListener(v -> opciones(v, m));
            a.texto.setOnLongClickListener(v -> mantener(v, m));
            pintarReacciones(a.reacciones, m);
        } else if (b instanceof ItemMuroMioBinding mio) {
            mio.texto.setText(m.texto);
            mio.cuando.setText(hora(m.creadoEn));
            mio.texto.setOnClickListener(v -> opciones(v, m));
            mio.texto.setOnLongClickListener(v -> mantener(v, m));
            pintarReacciones(mio.reacciones, m);
        } else if (b instanceof ItemMuroOtroBinding o) {
            o.avatar.setImageResource(Avatares.dibujo(m.autorAvatar));
            o.autor.setText(m.autorNombre);
            o.autor.setTextColor(ColoresMiembro.oscuro(m.autorId));
            o.texto.setText(m.texto);
            o.cuando.setText(hora(m.creadoEn));
            o.burbuja.setContentDescription(c.getString(R.string.muro_mensaje_de, m.autorNombre, m.texto));
            o.burbuja.setOnClickListener(v -> opciones(v, m));
            o.burbuja.setOnLongClickListener(v -> mantener(v, m));
            pintarReacciones(o.reacciones, m);
        }
    }

    /** El aviso con el nombre en negrita y su icono: estrella para los logros, bellota para las aportaciones. */
    private static void pintarAviso(TextView vista, Dto.MensajeMuro m) {
        Context c = vista.getContext();
        String nombre = m.autorNombre == null ? "" : m.autorNombre;
        String texto = textoAviso(c, m);
        SpannableStringBuilder s = new SpannableStringBuilder(texto);
        int i = nombre.isEmpty() ? -1 : texto.indexOf(nombre);
        if (i >= 0) {
            s.setSpan(new StyleSpan(Typeface.BOLD), i, i + nombre.length(), Spanned.SPAN_EXCLUSIVE_EXCLUSIVE);
        }
        vista.setText(s);
        boolean aportacion = "APORTACION".equals(m.tipo);
        vista.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c,
                aportacion ? R.color.area_pg_claro : R.color.acento_claro)));
        Drawable icono = AppCompatResources.getDrawable(c, aportacion ? R.drawable.ic_bellota : R.drawable.ic_estrella);
        if (icono != null) {
            icono = icono.mutate();
            if (!aportacion) {
                icono = DrawableCompat.wrap(icono);
                DrawableCompat.setTint(icono, ContextCompat.getColor(c, R.color.resalte_tinta));
            }
            int lado = dp(c, 20);
            icono.setBounds(0, 0, lado, lado);
        }
        vista.setCompoundDrawablesRelative(icono, null, null, null);
    }

    /** El texto del mensaje, o la frase del aviso automático (sin el nombre, que ya se ve). */
    static String texto(Context c, Dto.MensajeMuro m) {
        if (m.tipo == null) {
            return m.texto;
        }
        return switch (m.tipo) {
            case "LOGRO" -> c.getString(R.string.muro_logro, m.logroNombre);
            case "APORTACION" -> c.getString(R.string.muro_aportacion,
                    Textos.monedas(c, m.cantidad == null ? 0 : m.cantidad));
            case "MEGAHUCHA_LLENA" -> c.getString(R.string.muro_megahucha_llena);
            default -> m.texto;
        };
    }

    /** La frase del aviso con el nombre de quien lo ha hecho: «Lucía ha conseguido el logro…». */
    static String textoAviso(Context c, Dto.MensajeMuro m) {
        String nombre = m.autorNombre == null ? "" : m.autorNombre;
        return switch (m.tipo == null ? "" : m.tipo) {
            case "LOGRO" -> c.getString(R.string.muro_aviso_logro, nombre, m.logroNombre);
            case "APORTACION" -> c.getString(R.string.muro_aviso_aportacion, nombre,
                    Textos.monedas(c, m.cantidad == null ? 0 : m.cantidad));
            case "MEGAHUCHA_LLENA" -> c.getString(R.string.muro_aviso_llena);
            default -> m.texto;
        };
    }

    private static ZonedDateTime local(String fecha) {
        if (fecha == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(fecha).atZoneSameInstant(ZoneId.systemDefault());
        } catch (RuntimeException e) {
            return null;
        }
    }

    /** «Hoy, 18:40», «Ayer, 9:05» o «26/12». */
    static String cuando(Context c, String fecha) {
        ZonedDateTime local = local(fecha);
        if (local == null) {
            return "";
        }
        LocalDate hoy = LocalDate.now();
        String hora = local.format(DateTimeFormatter.ofPattern("H:mm"));
        if (local.toLocalDate().equals(hoy)) {
            return c.getString(R.string.muro_hoy, hora);
        }
        if (local.toLocalDate().equals(hoy.minusDays(1))) {
            return c.getString(R.string.muro_ayer, hora);
        }
        return local.format(DateTimeFormatter.ofPattern("d/M"));
    }

    /** El separador del día: «Hoy», «Ayer» o «26/12». */
    static String dia(Context c, String fecha) {
        ZonedDateTime local = local(fecha);
        if (local == null) {
            return "";
        }
        LocalDate hoy = LocalDate.now();
        if (local.toLocalDate().equals(hoy)) {
            return c.getString(R.string.muro_dia_hoy);
        }
        if (local.toLocalDate().equals(hoy.minusDays(1))) {
            return c.getString(R.string.muro_dia_ayer);
        }
        return local.format(DateTimeFormatter.ofPattern("d/M"));
    }

    /** Solo la hora, «18:40» (el día ya lo dice el separador). */
    static String hora(String fecha) {
        ZonedDateTime local = local(fecha);
        return local == null ? "" : local.format(DateTimeFormatter.ofPattern("H:mm"));
    }

    /** Las reacciones que tiene el mensaje, en pastillas; la propia, con borde azul. */
    private void pintarReacciones(LinearLayout fila, Dto.MensajeMuro m) {
        Context c = fila.getContext();
        fila.removeAllViews();
        for (int i = 0; i < EMOJIS.length; i++) {
            String emoji = EMOJIS[i];
            int n = m.reacciones(emoji);
            if (n <= 0) {
                continue;
            }
            boolean mia = emoji.equals(m.miReaccion);
            MaterialButton b = new MaterialButton(c, null, com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(c.getString(R.string.muro_reaccion_numero, DIBUJOS[i], n));
            b.setTextSize(14);
            b.setTextColor(ContextCompat.getColor(c, R.color.tinta));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setMinHeight(dp(c, 44));
            b.setInsetTop(dp(c, 4));
            b.setInsetBottom(dp(c, 4));
            b.setPadding(dp(c, 10), 0, dp(c, 10), 0);
            b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c,
                    mia ? R.color.primario_claro : android.R.color.white)));
            b.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(c, mia ? R.color.primario : R.color.borde)));
            b.setStrokeWidth(dp(c, mia ? 2 : 1));
            b.setContentDescription(c.getString(R.string.muro_reaccion_descripcion, c.getString(NOMBRES[i]), n));
            b.setOnClickListener(v -> reaccionar(v, m, emoji));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(c, 4));
            fila.addView(b, lp);
        }
        fila.setVisibility(fila.getChildCount() == 0 ? View.GONE : View.VISIBLE);
    }

    private void reaccionar(View v, Dto.MensajeMuro m, String emoji) {
        Sonidos.tocar(v.getContext(), Sonidos.POP);
        ArdillaViva.saltar(v);
        alReaccionar.accept(m, emoji);
    }

    /**
     * Mantener pulsado, como en cualquier chat: si el mensaje se puede borrar (uno propio, o cualquiera
     * para un adulto) pide confirmación para borrarlo; si no, abre las reacciones como un toque.
     */
    private boolean mantener(View v, Dto.MensajeMuro m) {
        v.performHapticFeedback(android.view.HapticFeedbackConstants.LONG_PRESS);
        if (m.puedoBorrar) {
            alBorrar.accept(m);
        } else {
            opciones(v, m);
        }
        return true;
    }

    /** La ventanita con las cuatro reacciones (y la papelera si se puede borrar), encima del mensaje. */
    private void opciones(View ancla, Dto.MensajeMuro m) {
        Context c = ancla.getContext();
        Sonidos.tocar(c, Sonidos.POP, 1.1f);
        PopupReaccionesBinding p = PopupReaccionesBinding.inflate(LayoutInflater.from(c));
        PopupWindow ventana = new PopupWindow(p.getRoot(), ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT, true);
        ventana.setElevation(dp(c, 8));
        for (int i = 0; i < EMOJIS.length; i++) {
            String emoji = EMOJIS[i];
            boolean mia = emoji.equals(m.miReaccion);
            MaterialButton b = new MaterialButton(c, null, com.google.android.material.R.attr.borderlessButtonStyle);
            b.setText(DIBUJOS[i]);
            b.setTextSize(24);
            b.setMinWidth(dp(c, 52));
            b.setMinimumWidth(dp(c, 52));
            b.setPadding(0, 0, 0, 0);
            if (mia) {
                b.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(c, R.color.primario_claro)));
            }
            b.setContentDescription(c.getString(NOMBRES[i]));
            b.setOnClickListener(v -> {
                ventana.dismiss();
                reaccionar(ancla, m, emoji);
            });
            p.opciones.addView(b);
        }
        if (m.puedoBorrar) {
            MaterialButton borrar = new MaterialButton(c, null, com.google.android.material.R.attr.borderlessButtonStyle);
            borrar.setIconResource(R.drawable.ic_borrar);
            borrar.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(c, R.color.tinta_suave)));
            borrar.setIconPadding(0);
            borrar.setIconGravity(MaterialButton.ICON_GRAVITY_TEXT_START);
            borrar.setMinWidth(dp(c, 52));
            borrar.setMinimumWidth(dp(c, 52));
            borrar.setPadding(0, 0, 0, 0);
            borrar.setContentDescription(c.getString(R.string.muro_borrar));
            borrar.setOnClickListener(v -> {
                ventana.dismiss();
                alBorrar.accept(m);
            });
            p.opciones.addView(borrar);
        }
        p.getRoot().measure(View.MeasureSpec.UNSPECIFIED, View.MeasureSpec.UNSPECIFIED);
        int ancho = p.getRoot().getMeasuredWidth();
        int alto = p.getRoot().getMeasuredHeight();
        int[] donde = new int[2];
        ancla.getLocationInWindow(donde);
        int pantalla = ancla.getRootView().getWidth();
        int x = Math.max(dp(c, 8), Math.min(pantalla - ancho - dp(c, 8), donde[0] + ancla.getWidth() / 2 - ancho / 2));
        int y = donde[1] - alto - dp(c, 6);
        if (y < dp(c, 80)) {
            y = donde[1] + ancla.getHeight() + dp(c, 6);
        }
        ventana.showAtLocation(ancla, Gravity.NO_GRAVITY, x, y);
    }

    private static int dp(Context c, int n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }
}
