package es.upm.tfg.app.ui;

import android.os.Build;
import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityAccesoAdultoBinding;

/** Login de un adulto con correo y contraseña (POST /sesiones, tipo CONTRASENA). */
public class AccesoAdultoActivity extends AppCompatActivity {

    private ActivityAccesoAdultoBinding vista;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vista = ActivityAccesoAdultoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        vista.entrar.setOnClickListener(v -> entrar());
    }

    private void entrar() {
        String correo = texto(vista.correo.getText());
        String contrasena = texto(vista.contrasena.getText());
        if (correo.isEmpty() || contrasena.isEmpty()) {
            return;
        }
        ocupado(true);
        ClienteApi cliente = Navegacion.app(this).cliente();
        cliente.enviar(cliente.api().crearSesion(Dto.PeticionSesion.conContrasena(correo, contrasena, Build.MODEL)),
                new ClienteApi.Resultado<Dto.Sesion>() {
                    @Override
                    public void ok(Dto.Sesion sesion) {
                        cliente.iniciar(sesion);
                        Navegacion.abrirPrincipal(AccesoAdultoActivity.this, Navegacion.app(AccesoAdultoActivity.this).almacen().sesion());
                    }

                    @Override
                    public void error(ErrorApi error) {
                        ocupado(false);
                        vista.error.setText(error.sesionCaducada() ? "Correo o contraseña incorrectos" : error.getMessage());
                        vista.error.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void ocupado(boolean si) {
        vista.entrar.setEnabled(!si);
        vista.cargando.setVisibility(si ? View.VISIBLE : View.GONE);
        if (si) {
            vista.error.setVisibility(View.GONE);
        }
    }

    static String texto(CharSequence c) {
        return c == null ? "" : c.toString().trim();
    }
}
