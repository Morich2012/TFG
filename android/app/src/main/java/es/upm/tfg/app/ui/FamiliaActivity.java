package es.upm.tfg.app.ui;

import java.util.Objects;

import android.content.Intent;
import android.os.Bundle;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageView;
import android.widget.Toast;

import androidx.annotation.NonNull;
import androidx.appcompat.app.AppCompatActivity;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.DiffUtil;
import androidx.recyclerview.widget.LinearLayoutManager;
import androidx.recyclerview.widget.ListAdapter;
import androidx.recyclerview.widget.RecyclerView;

import com.google.android.material.dialog.MaterialAlertDialogBuilder;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityFamiliaBinding;
import es.upm.tfg.app.databinding.DialogoCodigoBinding;
import es.upm.tfg.app.databinding.ItemMiembroBinding;

/**
 * Pestaña Familia del adulto: quién está en la familia (cada hijo abre su ficha, desde donde se
 * vincula su móvil), añadir un hijo, los retos y el cuestionario.
 */
public class FamiliaActivity extends AppCompatActivity {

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
        Miembros miembros = new Miembros();
        vista.miembros.setLayoutManager(new LinearLayoutManager(this));
        vista.miembros.setAdapter(miembros);
        vista.refrescar.setOnRefreshListener(modelo::cargar);
        vista.anadirHijo.setOnClickListener(v -> AltaHijo.pedir(this, modelo::altaHijo));
        // Solo el administrador invita (el servidor lo exige: x-roles ADULTO_ADMIN).
        boolean admin = "ADULTO_ADMIN".equals(Navegacion.app(this).almacen().sesion().rol);
        vista.invitarAdulto.setVisibility(admin ? View.VISIBLE : View.GONE);
        vista.invitarAdulto.setOnClickListener(v -> modelo.invitarAdulto());
        modelo.invitacion().observe(this, c -> {
            Dto.CodigoAcceso codigo = c.tomar();
            if (codigo != null) {
                DialogoCodigoBinding dialogo = DialogoCodigoBinding.inflate(getLayoutInflater());
                dialogo.codigo.setText(codigo.codigo);
                dialogo.mensaje.setText(getString(R.string.invitacion_mensaje, Textos.fecha(codigo.expiraEn),
                        Textos.hora(codigo.expiraEn)));
                new MaterialAlertDialogBuilder(this)
                        .setTitle(R.string.invitacion_titulo)
                        .setView(dialogo.getRoot())
                        .setPositiveButton(R.string.aceptar, null)
                        .show();
            }
        });
        vista.irClan.setOnClickListener(v -> startActivity(new Intent(this, ClanActivity.class)));
        vista.irRetos.setOnClickListener(v -> startActivity(new Intent(this, RetosActivity.class)));
        vista.irCuestionario.setOnClickListener(v -> startActivity(new Intent(this, CuestionarioActivity.class)));

        modelo.estado().observe(this, e -> {
            if (e.error != null && e.error.sesionCaducada()) {
                Navegacion.volverAlInicio(this, true);
                return;
            }
            vista.refrescar.setRefreshing(e.cargando);
            miembros.submitList(e.miembros);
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

    private final class Miembros extends ListAdapter<Dto.Miembro, Miembros.Fila> {

        Miembros() {
            super(new DiffUtil.ItemCallback<Dto.Miembro>() {
                @Override
                public boolean areItemsTheSame(@NonNull Dto.Miembro a, @NonNull Dto.Miembro b) {
                    return a.id == b.id;
                }

                @Override
                public boolean areContentsTheSame(@NonNull Dto.Miembro a, @NonNull Dto.Miembro b) {
                    return Objects.equals(a.nombre, b.nombre) && Objects.equals(a.avatar, b.avatar)
                            && Objects.equals(a.nivel, b.nivel);
                }
            });
        }

        @NonNull
        @Override
        public Fila onCreateViewHolder(@NonNull ViewGroup padre, int tipo) {
            return new Fila(ItemMiembroBinding.inflate(LayoutInflater.from(padre.getContext()), padre, false));
        }

        @Override
        public void onBindViewHolder(@NonNull Fila f, int posicion) {
            Dto.Miembro m = getItem(posicion);
            ItemMiembroBinding b = f.vista;
            b.nombre.setText(m.id == modelo.yo() ? getString(R.string.avatar_de, m.nombre, getString(R.string.tu)) : m.nombre);
            if (m.esAdulto()) {
                // Los adultos no eligen animal: se les pone el icono de persona.
                b.avatar.setImageResource(R.drawable.ic_nav_yo);
                b.avatar.setBackgroundResource(R.drawable.fondo_icono);
                b.avatar.setScaleType(ImageView.ScaleType.CENTER);
                b.avatar.setImageTintList(getColorStateList(R.color.primario));
                b.detalle.setText(R.string.rol_adulto);
                b.fila.setOnClickListener(null);
                b.fila.setClickable(false);
            } else {
                b.avatar.setImageResource(Avatares.dibujo(m.avatar));
                b.avatar.setBackground(null);
                b.avatar.setScaleType(ImageView.ScaleType.FIT_CENTER);
                b.avatar.setImageTintList(null);
                b.detalle.setText(getString(R.string.nivel_n, m.nivel == null ? 1 : m.nivel));
                b.fila.setOnClickListener(v -> FichaHijoActivity.abrir(FamiliaActivity.this, m));
            }
        }

        final class Fila extends RecyclerView.ViewHolder {
            final ItemMiembroBinding vista;

            Fila(ItemMiembroBinding vista) {
                super(vista.getRoot());
                this.vista = vista;
            }
        }
    }
}
