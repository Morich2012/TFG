package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.res.ColorStateList;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import java.util.Objects;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ItemLogroBinding;
import es.upm.tfg.app.datos.Dto;

/**
 * Los logros como medallas, en rejilla: cada una con el color de su área de PISA (ganar y gastar,
 * ahorrar y planear, hacer crecer el dinero, pensar en los demás) y su dibujo. Las que aún no tiene
 * salen en gris con un candado, con lo que tiene que hacer para conseguirlas.
 */
final class AdaptadorLogros extends ListAdapter<Dto.LogroConseguido, AdaptadorLogros.Fila> {

    AdaptadorLogros() {
        super(new DiffUtil.ItemCallback<Dto.LogroConseguido>() {
            @Override
            public boolean areItemsTheSame(@NonNull Dto.LogroConseguido a, @NonNull Dto.LogroConseguido b) {
                return a.codigo.equals(b.codigo);
            }

            @Override
            public boolean areContentsTheSame(@NonNull Dto.LogroConseguido a, @NonNull Dto.LogroConseguido b) {
                return Objects.equals(a.nombre, b.nombre) && Objects.equals(a.descripcion, b.descripcion)
                        && Objects.equals(a.conseguidoEn, b.conseguidoEn) && Objects.equals(a.areaPisa, b.areaPisa);
            }
        });
    }

    static final class Fila extends RecyclerView.ViewHolder {
        final ItemLogroBinding b;

        Fila(ItemLogroBinding b) {
            super(b.getRoot());
            this.b = b;
        }
    }

    @NonNull
    @Override
    public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
        return new Fila(ItemLogroBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
    }

    @Override
    public void onBindViewHolder(@NonNull Fila f, int posicion) {
        Dto.LogroConseguido l = getItem(posicion);
        ItemLogroBinding b = f.b;
        Context c = b.getRoot().getContext();
        boolean conseguido = l.conseguidoEn != null;
        int[] colores = colores(l.areaPisa);
        int fuerte = ContextCompat.getColor(c, conseguido ? colores[0] : R.color.bloqueado);
        int claro = ContextCompat.getColor(c, conseguido ? colores[1] : R.color.bloqueado_claro);

        b.medalla.setImageResource(dibujo(l.icono));
        b.medalla.setBackgroundTintList(ColorStateList.valueOf(fuerte));
        b.medalla.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(c, android.R.color.white)));
        b.candado.setVisibility(conseguido ? View.GONE : View.VISIBLE);
        b.nombre.setText(l.nombre);
        b.nombre.setTextColor(ContextCompat.getColor(c, conseguido ? R.color.tinta : R.color.tinta_suave));
        b.area.setText(area(c, l.areaPisa));
        b.area.setBackgroundTintList(ColorStateList.valueOf(claro));
        b.area.setTextColor(conseguido ? fuerte : ContextCompat.getColor(c, R.color.tinta_suave));
        Ayuda.marcar(b.descripcion, l.descripcion);
        if (conseguido) {
            b.estado.setText(c.getString(R.string.logro_conseguido, Textos.fecha(l.conseguidoEn)));
            b.estado.setTextColor(ContextCompat.getColor(c, R.color.bien));
        } else {
            b.estado.setText(R.string.logro_pendiente);
            b.estado.setTextColor(ContextCompat.getColor(c, R.color.tinta_suave));
        }
        b.getRoot().setContentDescription(c.getString(conseguido ? R.string.logro_descripcion_conseguido
                : R.string.logro_descripcion_pendiente, l.nombre, l.descripcion));
    }

    /** Color fuerte y claro de cada área. */
    static int[] colores(String area) {
        if (area == null) {
            return new int[]{R.color.area_dt, R.color.area_dt_claro};
        }
        switch (area) {
            case "PG": return new int[]{R.color.area_pg, R.color.area_pg_claro};
            case "RR": return new int[]{R.color.area_rr, R.color.area_rr_claro};
            case "PF": return new int[]{R.color.area_pf, R.color.area_pf_claro};
            default: return new int[]{R.color.area_dt, R.color.area_dt_claro};
        }
    }

    /** El área dicha para niños: «Ahorrar y planear» en vez de «Planificación y gestión». */
    static String area(Context c, String area) {
        if (area == null) {
            return c.getString(R.string.area_hijo_DT);
        }
        switch (area) {
            case "PG": return c.getString(R.string.area_hijo_PG);
            case "RR": return c.getString(R.string.area_hijo_RR);
            case "PF": return c.getString(R.string.area_hijo_PF);
            default: return c.getString(R.string.area_hijo_DT);
        }
    }

    /** El dibujo de cada logro según su código de icono en el servidor. */
    static int dibujo(String icono) {
        if (icono == null) {
            return R.drawable.ic_logros;
        }
        switch (icono) {
            case "moneda": return R.drawable.ic_bellota;
            case "bolsa": return R.drawable.ic_nav_tienda;
            case "hucha": return R.drawable.ic_nav_huchas;
            case "calendario": return R.drawable.ic_calendario;
            case "grafica": return R.drawable.ic_grafica;
            case "candado": return R.drawable.ic_candado;
            case "lista": return R.drawable.ic_presupuesto;
            case "diana": return R.drawable.ic_reto;
            case "corazon": return R.drawable.ic_corazon;
            case "tijeras": return R.drawable.ic_tijeras;
            case "maletin": return R.drawable.ic_servicios;
            case "lupa": return R.drawable.ic_comparar;
            case "casa": return R.drawable.ic_bote;
            case "apreton": return R.drawable.ic_prestamo;
            case "bombilla": return R.drawable.ic_aprende;
            default: return R.drawable.ic_logros;
        }
    }
}
