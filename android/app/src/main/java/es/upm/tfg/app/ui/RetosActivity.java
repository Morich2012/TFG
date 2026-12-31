package es.upm.tfg.app.ui;

import java.util.ArrayList;
import java.util.List;

import android.os.Bundle;
import android.view.View;
import android.widget.Toast;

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
public class RetosActivity extends Pantalla {

    /** Solo desde la ficha de un hijo: sus retos. */
    static final String EXTRA_HIJO = "hijo";
    static final String EXTRA_NOMBRE = "nombre";
    /** Valor del chip «todas las categorías» en los retos en que la categoría es opcional. */
    private static final long SIN_CATEGORIA = -1;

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
        Ayuda.marcar(vista.explicacion, adulto ? R.string.retos_explicacion_adulto : R.string.retos_explicacion_hijo);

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
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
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
            String progreso = TextosReto.progreso(this, r, adulto);
            if (progreso != null) {
                detalle.append('\n').append(progreso);
            }
            Tarjeta.Builder t = Tarjeta.de("reto-" + r.id, r.descripcion)
                    .cifra(getString(R.string.reto_premio, Textos.monedas(this, r.recompensa)))
                    .detalle(detalle.toString())
                    .progreso(TextosReto.barra(r));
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
        CampoEuros.poner(d.campoRecompensa);
        for (Dto.Miembro m : e.hijos) {
            Chips.opcion(d.hijo, m.nombre, m.id, Avatares.dibujo(m.avatar));
        }
        boolean unSoloHijo = e.hijos.size() == 1;
        Chips.marcar(d.hijo, e.hijos.get(0).id);
        d.hijo.setVisibility(unSoloHijo ? View.GONE : View.VISIBLE);
        d.tituloHijo.setVisibility(unSoloHijo ? View.GONE : View.VISIBLE);
        String[] nombresTipos = getResources().getStringArray(R.array.tipos_reto);
        for (int i = 0; i < nombresTipos.length; i++) {
            Chips.opcion(d.tipo, nombresTipos[i], i);
        }
        Chips.marcar(d.tipo, 0);
        String[] explicaciones = getResources().getStringArray(R.array.tipos_reto_explicacion);
        String[] pistas = getResources().getStringArray(R.array.tipos_reto_objetivo);
        d.recompensa.setText("20");

        Runnable ajustar = () -> {
            int i = tipoElegido(d);
            String tipo = Retos.TIPOS.get(i);
            d.explicacionTipo.setText(explicaciones[i]);
            boolean objetivo = Retos.conObjetivo(tipo);
            d.campoObjetivo.setVisibility(objetivo ? View.VISIBLE : View.GONE);
            d.campoObjetivo.setHint(pistas[i]);
            Retos.Categoria c = Retos.categoria(tipo);
            Long antes = Chips.elegido(d.categoria);
            d.categoria.removeAllViews();
            if (c == Retos.Categoria.OPCIONAL) {
                Chips.opcion(d.categoria, getString(R.string.reto_todas_categorias), SIN_CATEGORIA);
            }
            for (Dto.Categoria x : e.categorias) {
                Chips.opcion(d.categoria, x.nombre, x.id, Iconos.categoria(x.icono));
            }
            if (antes != null) {
                Chips.marcar(d.categoria, antes);
            }
            if (Chips.elegido(d.categoria) == null && d.categoria.getChildCount() > 0) {
                d.categoria.check(d.categoria.getChildAt(0).getId());
            }
            int visible = c == Retos.Categoria.NO ? View.GONE : View.VISIBLE;
            d.categoria.setVisibility(visible);
            d.tituloCategoria.setVisibility(visible);
        };
        ajustar.run();
        d.tipo.setOnCheckedStateChangeListener((g, marcados) -> ajustar.run());

        MaterialAlertDialogBuilder dialogo = new MaterialAlertDialogBuilder(this)
                .setTitle(R.string.reto_proponer)
                .setView(d.getRoot())
                .setNegativeButton(R.string.cancelar, null)
                .setPositiveButton(R.string.reto_proponer_boton, null);
        Dialogos.aceptarSiValido(dialogo.show(), () -> {
            String tipo = Retos.TIPOS.get(tipoElegido(d));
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
                Long elegida = Chips.elegido(d.categoria);
                categoria = elegida == null || elegida == SIN_CATEGORIA ? null : elegida;
            }
            long recompensa = Dialogos.numero(d.recompensa.getText());
            d.campoRecompensa.setError(recompensa > 0 ? null : getString(R.string.reto_recompensa_invalida));
            if (recompensa <= 0) {
                return false;
            }
            String semana = d.semana.getCheckedRadioButtonId() == R.id.siguiente
                    ? Presupuestos.lunes(java.time.LocalDate.now()).plusWeeks(1).toString() : null;
            Long elegido = Chips.elegido(d.hijo);
            long hijo = elegido != null ? elegido : e.hijos.get(0).id;
            modelo.proponer(new Dto.NuevoReto(hijo, tipo, objetivo, categoria, semana, recompensa));
            return true;
        });
    }

    /** El tipo elegido, como posición en {@link Retos#TIPOS}. */
    private static int tipoElegido(DialogoRetoBinding d) {
        Long i = Chips.elegido(d.tipo);
        return i == null ? 0 : i.intValue();
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        if (adulto) {
            return new Guia.Paso[]{
                    new Guia.Paso(R.string.guia_re_adulto, R.id.explicacion),
                    new Guia.Paso(R.string.guia_re_proponer, R.id.proponer),
                    new Guia.Paso(R.string.guia_re_lista_adulto, R.id.retos, R.id.vacio)};
        }
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_re_hijo, R.id.explicacion),
                new Guia.Paso(R.string.guia_re_lista_hijo, R.id.retos, R.id.vacio)};
    }
}
