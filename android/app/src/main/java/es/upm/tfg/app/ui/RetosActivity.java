package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.LinearLayoutManager;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.databinding.ActivityRetosBinding;
import es.upm.tfg.app.databinding.DialogoRetoBinding;
import es.upm.tfg.app.datos.AlmacenTokens;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Presupuestos;
import es.upm.tfg.app.datos.Retos;

/**
 * Retos semanales (RF-24). El hijo ve los suyos, cómo va el de esta semana y acepta los que le
 * proponen (un reto aceptado es un trato). El adulto los propone, con las monedas que gana el hijo
 * si lo supera, y puede retirar los que aún no se han aceptado.
 */
public class RetosActivity extends AppCompatActivity {

    /** Solo desde la ficha de un hijo: sus retos. */
    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";

    private ActivityRetosBinding vista;
    private RetosViewModel modelo;
    private boolean adulto;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        AlmacenTokens.SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        adulto = !"HIJO".equals(sesion.rol);
        vista = ActivityRetosBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        String nombre = getIntent().getStringExtra(EXTRA_NOMBRE);
        setTitle(nombre == null ? getString(R.string.titulo_retos) : getString(R.string.retos_de, nombre));
        vista.explicacion.setText(adulto ? R.string.retos_explicacion_adulto : R.string.retos_explicacion_hijo);

        modelo = new ViewModelProvider(this).get(RetosViewModel.class);
        modelo.configurar(adulto, getIntent().hasExtra(EXTRA_HIJO) ? getIntent().getLongExtra(EXTRA_HIJO, -1) : null);
        AdaptadorTarjetas adaptador = new AdaptadorTarjetas();
        vista.retos.setLayoutManager(new LinearLayoutManager(this));
        vista.retos.setAdapter(adaptador);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.proponer.setVisibility(adulto ? View.VISIBLE : View.GONE);
        vista.proponer.setOnClickListener(v -> proponer(modelo.estado().getValue()));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            boolean vacio = !e.cargando && e.error == null && e.retos.isEmpty();
            vista.vacio.setVisibility(vacio ? View.VISIBLE : View.GONE);
            vista.vacio.setText(adulto ? R.string.retos_vacio_adulto : R.string.retos_vacio_hijo);
            adaptador.submitList(tarjetas(e));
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

    private List<Tarjeta> tarjetas(RetosViewModel.Estado e) {
        List<Tarjeta> lista = new ArrayList<>();
        for (Dto.Reto r : e.retos) {
            StringBuilder detalle = new StringBuilder();
            String hijo = adulto ? e.nombre(r.hijoId) : null;
            if (hijo != null) {
                detalle.append(hijo).append(" · ");
            }
            detalle.append(getString(R.string.reto_semana, Textos.dia(r.semana))).append('\n').append(textoEstado(r));
            String progreso = textoProgreso(r);
            if (progreso != null) {
                detalle.append('\n').append(progreso);
            }
            Tarjeta.Builder t = Tarjeta.de("reto-" + r.id, r.descripcion)
                    .cifra(getString(R.string.reto_premio, Textos.monedas(this, r.recompensa)))
                    .detalle(detalle.toString())
                    .progreso(barra(r));
            if (!adulto && "PROPUESTO".equals(r.estado)) {
                t.principal(getString(R.string.reto_aceptar), () -> confirmarAceptar(r), true);
            }
            if (adulto && "PROPUESTO".equals(r.estado)) {
                t.secundaria(getString(R.string.reto_retirar), () -> modelo.retirar(r));
            }
            lista.add(t.crear());
        }
        return lista;
    }

    private String textoEstado(Dto.Reto r) {
        switch (r.estado) {
            case "PROPUESTO":
                return getString(adulto ? R.string.reto_estado_propuesto_adulto : R.string.reto_estado_propuesto);
            case "ACEPTADO":
                return getString(R.string.reto_estado_aceptado);
            case "SUPERADO":
                return getString(R.string.reto_estado_superado, r.puntos);
            case "FALLADO":
                return getString(R.string.reto_estado_fallado);
            case "CADUCADO":
                return getString(R.string.reto_estado_caducado);
            default:
                return getString(R.string.reto_estado_retirado);
        }
    }

    /** Cómo va, en palabras, con las cuentas del servidor. */
    private String textoProgreso(Dto.Reto r) {
        Dto.ProgresoReto p = r.progreso;
        if (p == null) {
            return null;
        }
        long valor = p.valor == null ? 0 : p.valor;
        String texto;
        switch (r.tipo) {
            case "AHORRAR_CANTIDAD":
                texto = getString(R.string.reto_lleva, Textos.monedas(this, valor), Textos.monedas(this, r.objetivo));
                break;
            case "COMPLETAR_TAREAS":
                texto = getString(R.string.reto_lleva_tareas, valor, r.objetivo);
                break;
            case "CUMPLIR_PRESUPUESTO":
                texto = getString(p.vaBien ? R.string.reto_dentro_presupuesto : R.string.reto_fuera_presupuesto);
                break;
            case "NO_GASTAR_EN_CATEGORIA":
                texto = valor == 0 ? getString(R.string.reto_nada_gastado)
                        : getString(R.string.reto_has_gastado, Textos.monedas(this, valor));
                break;
            case "TASA_AHORRO":
                texto = getString(R.string.reto_tasa, valor, r.objetivo);
                break;
            case "NO_TOCAR_HUCHA":
                texto = getString(valor == 0 ? R.string.reto_huchas_intactas : R.string.reto_huchas_tocadas);
                break;
            case "SALDO_MINIMO":
                texto = getString(R.string.reto_saldo_minimo, Textos.monedas(this, valor));
                break;
            default:
                texto = getString(R.string.reto_gastar_menos, Textos.monedas(this, valor),
                        Textos.monedas(this, p.referencia == null ? 0 : p.referencia));
        }
        return texto + " " + getString(p.vaBien ? R.string.reto_va_bien : R.string.reto_va_mal);
    }

    /** Barra solo en los que tienen una cantidad que alcanzar. */
    private Integer barra(Dto.Reto r) {
        if (r.progreso == null || r.progreso.valor == null || r.objetivo == null
                || !("AHORRAR_CANTIDAD".equals(r.tipo) || "COMPLETAR_TAREAS".equals(r.tipo))) {
            return null;
        }
        return (int) Math.min(100, Math.max(0, r.progreso.valor * 100 / r.objetivo));
    }

    private void confirmarAceptar(Dto.Reto r) {
        new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reto_aceptar)
                .setMessage(getString(R.string.reto_aceptar_mensaje, r.descripcion,
                        Textos.monedas(this, r.recompensa)))
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.reto_aceptar, (d, w) -> modelo.aceptar(r))
                .show();
    }

    /** Hijo, tipo y lo que el tipo pida (objetivo, categoría), semana y monedas de premio. */
    private void proponer(RetosViewModel.Estado e) {
        if (e.hijos.isEmpty()) {
            Toast.makeText(this, R.string.reto_sin_hijos, Toast.LENGTH_LONG).show();
            return;
        }
        DialogoRetoBinding d = DialogoRetoBinding.inflate(getLayoutInflater());
        List<String> nombres = new ArrayList<>();
        for (Dto.Miembro m : e.hijos) {
            nombres.add(m.nombre);
        }
        d.hijo.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, nombres));
        boolean unSoloHijo = e.hijos.size() == 1;
        d.hijo.setVisibility(unSoloHijo ? View.GONE : View.VISIBLE);
        d.tituloHijo.setVisibility(unSoloHijo ? View.GONE : View.VISIBLE);
        d.tipo.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item,
                getResources().getStringArray(R.array.tipos_reto)));
        String[] explicaciones = getResources().getStringArray(R.array.tipos_reto_explicacion);
        String[] pistas = getResources().getStringArray(R.array.tipos_reto_objetivo);
        d.recompensa.setText("20");

        Runnable ajustar = () -> {
            int i = d.tipo.getSelectedItemPosition();
            String tipo = Retos.TIPOS.get(i);
            d.explicacionTipo.setText(explicaciones[i]);
            boolean objetivo = Retos.conObjetivo(tipo);
            d.campoObjetivo.setVisibility(objetivo ? View.VISIBLE : View.GONE);
            d.campoObjetivo.setHint(pistas[i]);
            Retos.Categoria c = Retos.categoria(tipo);
            List<String> categorias = new ArrayList<>();
            if (c == Retos.Categoria.OPCIONAL) {
                categorias.add(getString(R.string.reto_todas_categorias));
            }
            for (Dto.Categoria x : e.categorias) {
                categorias.add(x.nombre);
            }
            d.categoria.setAdapter(new ArrayAdapter<>(this, android.R.layout.simple_spinner_dropdown_item, categorias));
            int visible = c == Retos.Categoria.NO ? View.GONE : View.VISIBLE;
            d.categoria.setVisibility(visible);
            d.tituloCategoria.setVisibility(visible);
        };
        ajustar.run();
        d.tipo.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> padre, View v, int posicion, long id) {
                ajustar.run();
            }

            @Override
            public void onNothingSelected(AdapterView<?> padre) {
            }
        });

        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reto_proponer)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.reto_proponer_boton, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String tipo = Retos.TIPOS.get(d.tipo.getSelectedItemPosition());
            Long objetivo = null;
            if (Retos.conObjetivo(tipo)) {
                long o = Dialogos.numero(d.objetivo.getText());
                d.campoObjetivo.setError(Retos.objetivoValido(tipo, o) ? null
                        : getString("TASA_AHORRO".equals(tipo) ? R.string.reto_objetivo_porcentaje
                                : R.string.reto_objetivo_invalido));
                if (!Retos.objetivoValido(tipo, o)) {
                    return false;
                }
                objetivo = o;
            }
            Long categoria = null;
            Retos.Categoria c = Retos.categoria(tipo);
            if (c != Retos.Categoria.NO) {
                int i = d.categoria.getSelectedItemPosition() - (c == Retos.Categoria.OPCIONAL ? 1 : 0);
                categoria = i < 0 ? null : e.categorias.get(i).id;
            }
            long recompensa = Dialogos.numero(d.recompensa.getText());
            d.campoRecompensa.setError(recompensa > 0 ? null : getString(R.string.reto_recompensa_invalida));
            if (recompensa <= 0) {
                return false;
            }
            String semana = d.semana.getCheckedRadioButtonId() == R.id.siguiente
                    ? Presupuestos.lunes(java.time.LocalDate.now()).plusWeeks(1).toString() : null;
            long hijo = e.hijos.get(unSoloHijo ? 0 : d.hijo.getSelectedItemPosition()).id;
            modelo.proponer(new Dto.NuevoReto(hijo, tipo, objetivo, categoria, semana, recompensa));
            return true;
        });
    }
}
