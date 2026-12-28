package es.upm.tfg.app.ui;

import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Objects;
import java.util.function.BiConsumer;
import java.util.function.Consumer;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.button.MaterialButton;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemMensajeMuroBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * Los mensajes del muro del Clan. Los avisos automáticos (logros, aportaciones, megahucha llena) van
 * en naranja claro, para distinguirlos de lo que escribe cada uno. Debajo, las cuatro reacciones: la
 * propia resaltada; tocar la misma la quita. La papelera solo sale si se puede borrar.
 */
final class AdaptadorMuro extends ListAdapter<Dto.MensajeMuro, AdaptadorMuro.Fila> {

    /** Los cuatro emojis fijos, en el orden en que salen, con su nombre para TalkBack. */
    static final String[] EMOJIS = {"APLAUSO", "CORAZON", "RISA", "FUERZA"};
    private static final String[] DIBUJOS = {"👏", "❤️", "😄", "💪"};
    private static final int[] NOMBRES = {R.string.reaccion_aplauso, R.string.reaccion_corazon,
            R.string.reaccion_risa, R.string.reaccion_fuerza};

    private final BiConsumer<Dto.MensajeMuro, String> alReaccionar;
    private final Consumer<Dto.MensajeMuro> alBorrar;

    AdaptadorMuro(BiConsumer<Dto.MensajeMuro, String> alReaccionar, Consumer<Dto.MensajeMuro> alBorrar) {
        super(new DiffUtil.ItemCallback<Dto.MensajeMuro>() {
            @Override
            public boolean areItemsTheSame(@NonNull Dto.MensajeMuro a, @NonNull Dto.MensajeMuro b) {
                return a.id == b.id;
            }

            @Override
            public boolean areContentsTheSame(@NonNull Dto.MensajeMuro a, @NonNull Dto.MensajeMuro b) {
                return Objects.equals(a.reacciones, b.reacciones) && Objects.equals(a.miReaccion, b.miReaccion)
                        && Objects.equals(a.texto, b.texto) && a.puedoBorrar == b.puedoBorrar
                        && Objects.equals(a.autorNombre, b.autorNombre) && Objects.equals(a.autorAvatar, b.autorAvatar);
            }
        });
        this.alReaccionar = alReaccionar;
        this.alBorrar = alBorrar;
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemMensajeMuroBinding b;

        Fila(ItemMensajeMuroBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Fila(ItemMensajeMuroBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila f, int posicion) {
        Dto.MensajeMuro m = getItem(posicion);
        Context c = f.b.getRoot().getContext();
        boolean aviso = !"MENSAJE".equals(m.tipo);
        f.b.tarjeta.setCardBackgroundColor(ContextCompat.getColor(c, aviso ? R.color.acento_claro : android.R.color.white));
        f.b.avatar.setImageResource(Avatares.dibujo(m.autorAvatar));
        f.b.autor.setText(m.autorNombre);
        f.b.cuando.setText(cuando(c, m.creadoEn));
        f.b.texto.setText(texto(c, m));
        f.b.borrar.setVisibility(m.puedoBorrar ? View.VISIBLE : View.GONE);
        f.b.borrar.setOnClickListener(v -> alBorrar.accept(m));
        pintarReacciones(f.b.reacciones, m);
    }

    /** El texto del mensaje, o la frase del aviso automático. */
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

    /** «Hoy, 18:40», «Ayer, 9:05» o «26/12». */
    static String cuando(Context c, String fecha) {
        if (fecha == null) {
            return "";
        }
        OffsetDateTime f;
        try {
            f = OffsetDateTime.parse(fecha);
        } catch (RuntimeException e) {
            return "";
        }
        java.time.ZonedDateTime local = f.atZoneSameInstant(ZoneId.systemDefault());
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

    private void pintarReacciones(LinearLayout fila, Dto.MensajeMuro m) {
        Context c = fila.getContext();
        fila.removeAllViews();
        int primario = ContextCompat.getColor(c, R.color.primario);
        for (int i = 0; i < EMOJIS.length; i++) {
            String emoji = EMOJIS[i];
            int n = m.reacciones(emoji);
            boolean mia = emoji.equals(m.miReaccion);
            MaterialButton b = new MaterialButton(c, null, mia
                    ? com.google.android.material.R.attr.materialButtonOutlinedStyle
                    : com.google.android.material.R.attr.borderlessButtonStyle);
            b.setText(n > 0 ? DIBUJOS[i] + " " + n : DIBUJOS[i]);
            b.setTextSize(16);
            b.setTextColor(ContextCompat.getColor(c, R.color.tinta));
            b.setMinWidth(0);
            b.setMinimumWidth(0);
            b.setPadding(dp(c, 10), 0, dp(c, 10), 0);
            if (mia) {
                b.setStrokeColor(ColorStateList.valueOf(primario));
                b.setStrokeWidth(dp(c, 2));
            }
            b.setContentDescription(c.getString(R.string.muro_reaccion_descripcion, c.getString(NOMBRES[i]), n));
            b.setOnClickListener(v -> {
                Sonidos.tocar(v.getContext(), Sonidos.POP);
                ArdillaViva.saltar(v);
                alReaccionar.accept(m, emoji);
            });
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT);
            lp.setMarginEnd(dp(c, 4));
            fila.addView(b, lp);
        }
    }

    private static int dp(Context c, int n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }
}
