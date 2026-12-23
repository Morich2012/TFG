package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.Intent;
import android.os.Build;
import android.os.Bundle;
import android.text.InputType;
import android.util.Patterns;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityRegistroBinding;

/**
 * Alta de una familia nueva (POST /familias): crea la familia y su adulto administrador y deja la
 * sesión abierta. Así una familia puede empezar a usar la app sin que nadie le prepare los datos.
 * Con {@link #unirse} es la misma pantalla para un segundo adulto: en lugar del nombre de la
 * familia escribe el código de invitación (POST /sesiones con CODIGO_INVITACION).
 */
public class RegistroActivity extends AppCompatActivity {

    private static final int MINIMO_CONTRASENA = 8;
    private static final String EXTRA_INVITACION = "invitacion";

    private ActivityRegistroBinding vista;
    private boolean invitacion;

    /** Abre la pantalla para unirse a una familia con un código de invitación. */
    static void unirse(Context c) {
        c.startActivity(new Intent(c, RegistroActivity.class).putExtra(EXTRA_INVITACION, true));
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vista = ActivityRegistroBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        vista.leerPrivacidad.setOnClickListener(v -> Privacidad.mostrar(this));
        Bordes.respetarBarras(vista.raiz);
        invitacion = getIntent().getBooleanExtra(EXTRA_INVITACION, false);
        if (invitacion) {
            setTitle(R.string.unirse_titulo);
            vista.ayuda.setText(R.string.unirse_ayuda);
            vista.campoFamilia.setHint(getString(R.string.codigo_invitacion));
            vista.familia.setInputType(InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_FLAG_CAP_CHARACTERS
                    | InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD);
            vista.crear.setText(R.string.unirse_boton);
        }
        vista.crear.setOnClickListener(v -> crear());
    }

    private void crear() {
        String familia = AccesoAdultoActivity.texto(vista.familia.getText());
        String nombre = AccesoAdultoActivity.texto(vista.nombre.getText());
        String correo = AccesoAdultoActivity.texto(vista.correo.getText());
        String contrasena = vista.contrasena.getText() == null ? "" : vista.contrasena.getText().toString();
        boolean correoValido = Patterns.EMAIL_ADDRESS.matcher(correo).matches();
        vista.campoFamilia.setError(familia.isEmpty()
                ? getString(invitacion ? R.string.falta_codigo : R.string.falta_nombre) : null);
        vista.campoNombre.setError(nombre.isEmpty() ? getString(R.string.falta_nombre) : null);
        vista.campoCorreo.setError(correoValido ? null : getString(R.string.correo_invalido));
        vista.campoContrasena.setError(contrasena.length() >= MINIMO_CONTRASENA ? null
                : getString(R.string.contrasena_ayuda));
        vista.privacidad.setError(vista.privacidad.isChecked() ? null : getString(R.string.falta_privacidad));
        if (familia.isEmpty() || nombre.isEmpty() || !correoValido || contrasena.length() < MINIMO_CONTRASENA
                || !vista.privacidad.isChecked()) {
            return;
        }
        ocupado(true);
        ClienteApi cliente = Navegacion.app(this).cliente();
        cliente.enviar(invitacion
                        ? cliente.api().crearSesion(Dto.PeticionSesion.conCodigoInvitacion(familia.toUpperCase(
                                java.util.Locale.ROOT), nombre, correo, contrasena, Build.MODEL))
                        : cliente.api().registrarFamilia(new Dto.Registro(familia, nombre, correo, contrasena, true)),
                new ClienteApi.Resultado<Dto.Sesion>() {
                    @Override
                    public void ok(Dto.Sesion sesion) {
                        cliente.iniciar(sesion);
                        Navegacion.abrirPrincipal(RegistroActivity.this,
                                Navegacion.app(RegistroActivity.this).almacen().sesion());
                    }

                    @Override
                    public void error(ErrorApi error) {
                        ocupado(false);
                        vista.error.setText(error.getMessage());
                        vista.error.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void ocupado(boolean si) {
        vista.crear.setEnabled(!si);
        vista.cargando.setVisibility(si ? View.VISIBLE : View.GONE);
        if (si) {
            vista.error.setVisibility(View.GONE);
        }
    }
}
