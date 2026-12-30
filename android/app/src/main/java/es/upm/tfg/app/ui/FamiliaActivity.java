package es.upm.tfg.app.ui;

import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityFamiliaBinding;
import es.upm.tfg.app.databinding.DialogoCodigoBinding;
import es.upm.tfg.app.databinding.ItemAccesoFamiliaBinding;
import es.upm.tfg.app.databinding.ItemHijoFamiliaBinding;
import es.upm.tfg.app.databinding.ItemMiembroBinding;

/**
 * Pestaña Familia del adulto (propuesta B): cabecera con el nombre de la familia y las caras de
 * todos; una tarjeta grande por hijo (abre su ficha; desde el botón se vincula su móvil); añadir un
 * hijo e invitar a otro adulto; los adultos, y los accesos al clan, los retos y el cuestionario.
 */
public class FamiliaActivity extends Pantalla {

    private ActivityFamiliaBinding vista;
    private FamiliaViewModel modelo;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        vista = ActivityFamiliaBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_familia);

        modelo = new ViewModelProvider(this).get(FamiliaViewModel.class);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.anadirHijo.setOnClickListener(v -> AltaHijo.pedir(this, modelo::altaHijo));
        // Solo el administrador invita (el servidor lo exige: x-roles ADULTO_ADMIN).
        boolean admin = "ADULTO_ADMIN".equals(Navegacion.app(this).almacen().sesion().rol);
        vista.invitarAdulto.setVisibility(admin ? View.VISIBLE : View.GONE);
        vista.invitarAdulto.setOnClickListener(v -> modelo.invitarAdulto());
        modelo.invitacion().observe(this, c -> {
            Dto.CodigoAcceso codigo = c.tomar();
            if (codigo != null) {
                mostrarCodigo(getString(R.string.invitacion_titulo), getString(R.string.invitacion_mensaje,
                        Textos.fecha(codigo.expiraEn), Textos.hora(codigo.expiraEn)), codigo);
            }
        });
        modelo.codigoHijo().observe(this, c -> {
            Object[] datos = c.tomar();
            if (datos != null) {
                Dto.CodigoAcceso codigo = (Dto.CodigoAcceso) datos[1];
                mostrarCodigo(getString(R.string.codigo_titulo, (String) datos[0]),
                        getString(R.string.codigo_mensaje, Textos.hora(codigo.expiraEn)), codigo);
            }
        });
        acceso(vista.irClan, R.drawable.ic_nav_familia, R.color.area_rr, R.color.acento_claro, R.string.familia_clan,
                ClanActivity.class);
        acceso(vista.irRetos, R.drawable.ic_reto, R.color.primario, R.color.primario_claro, R.string.titulo_retos,
                RetosActivity.class);
        acceso(vista.irCuestionario, R.drawable.ic_cuestionario, R.color.area_pg, R.color.area_pg_claro,
                R.string.titulo_cuestionario, CuestionarioActivity.class);

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            Refresco.poner(vista.refrescar, e.cargando);
            guiaTrasCargar(e.cargando, e.error != null);
            Animar.revelar(vista.contenido, e.cargado || e.error != null);
            pintar(e);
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
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        BarraAdulto.poner(this, findViewById(R.id.barra_inferior), R.id.nav_familia);
        modelo.cargar();
    }

    @Override
    public boolean onCreateOptionsMenu(Menu menu) {
        getMenuInflater().inflate(R.menu.principal, menu);
        return true;
    }

    @Override
    public boolean onOptionsItemSelected(@NonNull MenuItem item) {
        return Menus.manejar(this, item, modelo::cargar) || super.onOptionsItemSelected(item);
    }

    private void acceso(ItemAccesoFamiliaBinding b, int icono, int color, int fondo, int nombre, Class<?> pantalla) {
        b.icono.setImageResource(icono);
        b.icono.setImageTintList(ColorStateList.valueOf(ContextCompat.getColor(this, color)));
        b.icono.setBackgroundTintList(ColorStateList.valueOf(ContextCompat.getColor(this, fondo)));
        b.nombre.setText(nombre);
        b.getRoot().setOnClickListener(v -> startActivity(new Intent(this, pantalla)));
    }

    private void mostrarCodigo(String titulo, String mensaje, Dto.CodigoAcceso codigo) {
        DialogoCodigoBinding dialogo = DialogoCodigoBinding.inflate(getLayoutInflater());
        dialogo.codigo.setText(codigo.codigo);
        dialogo.mensaje.setText(mensaje);
        new MaterialAlertDialogBuilder(this)
                .setTitle(titulo)
                .setView(dialogo.getRoot())
                .setPositiveButton(R.string.aceptar, null)
                .show();
    }

    private void pintar(FamiliaViewModel.Estado e) {
        // En la actividad, no en la barra: si no, onPostCreate vuelve a poner «Familia» un instante.
        setTitle(e.nombreFamilia != null ? e.nombreFamilia : getString(R.string.titulo_adulto));
        String[] etapas = getResources().getStringArray(R.array.opciones_etapa);
        float d = getResources().getDisplayMetrics().density;
        vista.caras.removeAllViews();
        vista.hijos.removeAllViews();
        vista.adultos.removeAllViews();
        int adultos = 0;
        for (Dto.Miembro m : e.miembros) {
            // Las caras de la cabecera, un poco montadas unas sobre otras.
            ImageView cara = new ImageView(this);
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(Math.round(40 * d), Math.round(40 * d));
            if (vista.caras.getChildCount() > 0) {
                lp.setMarginStart(Math.round(-8 * d));
            }
            cara.setLayoutParams(lp);
            cara.setBackgroundResource(R.drawable.fondo_cara_cabecera);
            int borde = Math.round(3 * d);
            cara.setPadding(borde, borde, borde, borde);
            ponerCara(cara, m);
            vista.caras.addView(cara);
            if (m.esAdulto()) {
                adultos++;
                ItemMiembroBinding b = ItemMiembroBinding.inflate(getLayoutInflater(), vista.adultos, false);
                b.nombre.setText(m.id == modelo.yo() ? getString(R.string.avatar_de, m.nombre, getString(R.string.tu)) : m.nombre);
                ponerCara(b.avatar, m);
                b.detalle.setText("ADULTO_ADMIN".equals(m.rol) ? R.string.familia_admin : R.string.rol_adulto);
                vista.adultos.addView(b.getRoot());
                continue;
            }
            ItemHijoFamiliaBinding b = ItemHijoFamiliaBinding.inflate(getLayoutInflater(), vista.hijos, false);
            b.avatar.setImageResource(Avatares.dibujo(m.avatar));
            b.nombre.setText(m.nombre);
            int etapa = m.etapa == null ? 1 : Math.max(1, Math.min(etapas.length - 1, m.etapa));
            String nivel = getString(R.string.panel_nivel, m.nivel == null ? 1 : m.nivel,
                    etapas[etapa].replaceFirst("^\\d+ · ", ""));
            b.detalle.setText(m.anioNacimiento == null ? nivel
                    : getString(R.string.familia_hijo_detalle, m.anioNacimiento, nivel));
            b.tarjeta.setContentDescription(getString(R.string.familia_hijo_descripcion, m.nombre, b.detalle.getText()));
            b.tarjeta.setOnClickListener(v -> FichaHijoActivity.abrir(this, m));
            b.vincular.setOnClickListener(v -> modelo.vincular(m));
            vista.hijos.addView(b.getRoot());
        }
        vista.resumen.setText(e.miembros.isEmpty() ? null
                : getResources().getQuantityString(R.plurals.familia_miembros, e.miembros.size(), e.miembros.size()) + " · "
                        + getResources().getQuantityString(R.plurals.familia_adultos_n, adultos, adultos));
    }

    /** Los hijos llevan su animal; los adultos, que no eligen animal, el icono de persona. */
    private void ponerCara(ImageView v, Dto.Miembro m) {
        if (m.esAdulto()) {
            v.setImageResource(R.drawable.ic_nav_yo);
            v.setImageTintList(getColorStateList(R.color.primario));
            v.setBackgroundTintList(null);
            if (v.getBackground() == null) {
                v.setBackgroundResource(R.drawable.fondo_icono);
            }
            v.setScaleType(ImageView.ScaleType.CENTER_INSIDE);
        } else {
            v.setImageResource(Avatares.dibujo(m.avatar));
            v.setImageTintList(null);
            v.setScaleType(ImageView.ScaleType.FIT_CENTER);
        }
    }

    @Override
    protected Guia.Paso[] pasosGuia() {
        return new Guia.Paso[]{
                new Guia.Paso(R.string.guia_fa_hijos, R.id.hijos),
                new Guia.Paso(R.string.guia_fa_anadir, R.id.anadir_hijo),
                new Guia.Paso(R.string.guia_fa_invitar, R.id.invitar_adulto),
                new Guia.Paso(R.string.guia_fa_clan, R.id.ir_clan),
                new Guia.Paso(R.string.guia_fa_retos, R.id.ir_retos),
                new Guia.Paso(R.string.guia_fa_cuestionario, R.id.ir_cuestionario)};
    }
}
