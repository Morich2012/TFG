package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityFichaHijoBinding;

/**
 * Ficha de un hijo para los padres (RF-25, RF-34): nivel y etapa, con la opción de fijar la etapa,
 * y la lista de mecánicas. Al tocar una se puede dejar automática (por edad y nivel), adelantarla o
 * desactivarla. Las mecánicas que aún no existen en la app no se enseñan.
 */
public class FichaHijoActivity extends AppCompatActivity {

    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";

    /** Mismo orden que las opciones del diálogo de ajuste. */
    private static final String[] AJUSTES = {"AUTOMATICA", "ACTIVADA", "DESACTIVADA"};

    private ActivityFichaHijoBinding vista;
    private FichaHijoViewModel modelo;
    private long hijoId;
    private String nombre;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        long hijo = getIntent().getLongExtra(EXTRA_HIJO, -1);
        if (Navegacion.app(this).almacen().sesion() == null || hijo < 0) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityFichaHijoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        hijoId = hijo;
        setTitle(nombre);

        modelo = new ViewModelProvider(this).get(FichaHijoViewModel.class);
        modelo.hijo(hijo);
        AdaptadorTarjetas progreso = new AdaptadorTarjetas();
        AdaptadorTarjetas mecanicas = new AdaptadorTarjetas();
        vista.progreso.setLayoutManager(new LinearLayoutManager(this));
        vista.progreso.setAdapter(progreso);
        vista.mecanicas.setLayoutManager(new LinearLayoutManager(this));
        vista.mecanicas.setAdapter(mecanicas);
        vista.refrescar.setOnRefreshListener(modelo::cargar);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            List<Tarjeta> cabecera = new ArrayList<>();
            if (e.progreso != null) {
                cabecera.add(tarjetaProgreso(e.progreso));
                cabecera.add(tarjetaNumeros());
            }
            progreso.submitList(cabecera);
            mecanicas.submitList(tarjetasMecanicas(e.mecanicas));
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
        });
        modelo.aviso().observe(this, a -> {
            ErrorApi e = a.tomar();
            if (e != null && !e.sesionCaducada()) {
                Toast.makeText(this, e.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    @Override
    protected void onRestart() {
        super.onRestart();
        modelo.cargar();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }

    private Tarjeta tarjetaProgreso(Dto.Progreso p) {
        String etapa = getString(p.etapaFijada == null ? R.string.etapa_automatica : R.string.etapa_fijada,
                p.etapa, p.nombreEtapa);
        return Tarjeta.de("progreso", getString(R.string.nivel_n, p.nivel))
                .cifra(getResources().getQuantityString(R.plurals.puntos_xp, p.experiencia, p.experiencia))
                .detalle(etapa)
                .progreso(p.porcentajeNivel())
                .principal(getString(R.string.cambiar_etapa), () -> pedirEtapa(p), true)
                .secundaria(getString(R.string.ver_logros), () -> startActivity(new Intent(this, LogrosActivity.class)
                        .putExtra(LogrosActivity.EXTRA_HIJO, hijoId)
                        .putExtra(LogrosActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    private Tarjeta tarjetaNumeros() {
        return Tarjeta.de("numeros", getString(R.string.sus_numeros))
                .detalle(getString(R.string.sus_numeros_explicacion))
                .alPulsar(() -> startActivity(new Intent(this, EstadisticasActivity.class)
                        .putExtra(EstadisticasActivity.EXTRA_HIJO, hijoId)
                        .putExtra(EstadisticasActivity.EXTRA_NOMBRE, nombre)))
                .crear();
    }

    private List<Tarjeta> tarjetasMecanicas(List<Dto.MecanicaMiembro> lista) {
        List<Tarjeta> tarjetas = new ArrayList<>();
        for (Dto.MecanicaMiembro m : lista) {
            if (!m.disponible()) {
                continue;
            }
            tarjetas.add(Tarjeta.de(m.codigo, m.nombre)
                    .cifra(textoAjuste(m.ajuste))
                    .detalle(m.concepto + "\n" + textoEstado(m))
                    .alPulsar(() -> pedirAjuste(m))
                    .crear());
        }
        return tarjetas;
    }

    private String textoEstado(Dto.MecanicaMiembro m) {
        if ("DESACTIVADA".equals(m.ajuste)) {
            return getString(R.string.mecanica_desactivada);
        }
        if (m.desbloqueada()) {
            return getString(R.string.mecanica_desbloqueada);
        }
        return getString(R.string.mecanica_bloqueada, m.desbloqueo);
    }

    private String textoAjuste(String ajuste) {
        if ("ACTIVADA".equals(ajuste)) {
            return getString(R.string.ajuste_activada);
        }
        if ("DESACTIVADA".equals(ajuste)) {
            return getString(R.string.ajuste_desactivada);
        }
        return getString(R.string.ajuste_automatica);
    }

    private void pedirAjuste(Dto.MecanicaMiembro m) {
        int actual = 0;
        for (int i = 0; i < AJUSTES.length; i++) {
            if (AJUSTES[i].equals(m.ajuste)) {
                actual = i;
            }
        }
        new MaterialAlertDialogBuilder(this)
                .setTitle(m.nombre)
                .setSingleChoiceItems(R.array.opciones_ajuste, actual, (d, i) -> {
                    d.dismiss();
                    if (!AJUSTES[i].equals(m.ajuste)) {
                        modelo.ajustar(m, AJUSTES[i]);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }

    /** Opción 0 = automática; las demás, la etapa 1 a 5. */
    private void pedirEtapa(Dto.Progreso p) {
        int actual = p.etapaFijada == null ? 0 : p.etapaFijada;
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.cambiar_etapa)
                .setSingleChoiceItems(R.array.opciones_etapa, actual, (d, i) -> {
                    d.dismiss();
                    if (i != actual) {
                        modelo.fijarEtapa(i == 0 ? null : i);
                    }
                })
                .setNegativeButton(R.string.cancelar, null)
                .show();
    }
}
