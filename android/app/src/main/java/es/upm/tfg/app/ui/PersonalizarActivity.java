package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.view.View;
import android.widget.TextView;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.chip.Chip;
import com.google.android.material.chip.ChipGroup;

import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityPersonalizarBinding;

/**
 * Personalizar (RF-42): el hijo elige color, marco, título y emblema entre los que ha ganado. Arriba
 * ve cómo queda. Lo bloqueado sale apagado con un candado y, al tocarlo, dice cómo se consigue: así
 * cada adorno es una meta más (subir de nivel o lograr algo), sin dar dinero.
 */
public class PersonalizarActivity extends AppCompatActivity {

    private ActivityPersonalizarBinding vista;
    private PersonalizarViewModel modelo;
    private int etapa;

    static final String ETAPA = "etapa";

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        etapa = getIntent().getIntExtra(ETAPA, 1);
        vista = ActivityPersonalizarBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        vista.nombre.setText(sesion.nombre);
        vista.ardilla.setImageResource(Ardilla.dibujo(etapa));
        modelo = new ViewModelProvider(this).get(PersonalizarViewModel.class);
        modelo.estado().observe(this, this::pintar);
        modelo.aviso().observe(this, a -> {
            var error = a.tomar();
            if (error != null) {
                Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    private void pintar(PersonalizarViewModel.Estado e) {
        if (e.error != null && e.error.sesionCaducada()) {
            Navegacion.volverAlInicio(this, true);
            return;
        }
        vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
        vista.error.setText(e.error == null ? null : e.error.getMessage());
        Dto.Apariencia a = Adornos.equipada(e.adornos);
        pintarCabecera(this, vista.barra, vista.cabecera, vista.ardilla, vista.emblema, vista.tituloAdorno, a,
                Adornos.titulo(e.adornos));
        opciones(vista.colores, "COLOR", e.adornos);
        opciones(vista.marcos, "MARCO", e.adornos);
        opciones(vista.titulos, "TITULO", e.adornos);
        opciones(vista.emblemas, "EMBLEMA", e.adornos);
    }

    /** Cabecera de Yo o de esta pantalla con la apariencia elegida. */
    static void pintarCabecera(android.content.Context c, View barra, View cabecera, View ardilla, TextView emblema,
            TextView titulo, Dto.Apariencia a, String nombreTitulo) {
        barra.setBackgroundColor(Adornos.colorCabecera(c, a.color));
        cabecera.setBackground(Adornos.cabecera(c, a.color));
        ardilla.setBackground(Adornos.circulo(c, a.color, a.marco));
        String emoji = Adornos.emoji(a.emblema);
        emblema.setVisibility(emoji == null ? View.GONE : View.VISIBLE);
        emblema.setText(emoji);
        titulo.setVisibility(nombreTitulo == null ? View.GONE : View.VISIBLE);
        titulo.setText(nombreTitulo);
    }

    private void opciones(ChipGroup grupo, String tipo, List<Dto.Adorno> adornos) {
        grupo.removeAllViews();
        for (Dto.Adorno x : adornos) {
            if (!tipo.equals(x.tipo)) {
                continue;
            }
            String emoji = Adornos.emoji(x.codigo);
            String texto = emoji == null ? x.nombre : emoji + " " + x.nombre;
            Chip chip = Chips.opcion(grupo, x.desbloqueado ? texto : texto + " 🔒", 0);
            if ("COLOR".equals(tipo)) {
                android.graphics.drawable.GradientDrawable punto = new android.graphics.drawable.GradientDrawable();
                punto.setShape(android.graphics.drawable.GradientDrawable.OVAL);
                punto.setColor(Adornos.colorCabecera(this, x.codigo));
                chip.setChipIcon(punto);
                chip.setChipIconVisible(true);
                chip.setChipIconSizeResource(R.dimen.icono_chip);
                chip.setCheckedIconVisible(false);
            }
            chip.setChecked(x.equipado);
            if (!x.desbloqueado) {
                chip.setCheckable(false);
                chip.setAlpha(0.55f);
                String como = x.nivelMinimo != null ? getString(R.string.adorno_por_nivel, x.nivelMinimo)
                        : getString(R.string.adorno_por_logro, x.logro);
                chip.setContentDescription(getString(R.string.adorno_bloqueado, x.nombre, como));
                chip.setOnClickListener(v -> Toast.makeText(this, getString(R.string.adorno_bloqueado, x.nombre, como),
                        Toast.LENGTH_LONG).show());
            } else {
                chip.setOnClickListener(v -> modelo.equipar(tipo, x.equipado ? null : x.codigo));
            }
        }
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
