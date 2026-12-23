package es.upm.tfg.app.ui;

import android.content.Intent;
import android.os.Bundle;

import androidx.appcompat.app.AppCompatActivity;

import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.databinding.ActivityInicioBinding;

/**
 * Primera pantalla. Si ya hay una sesión guardada salta directamente a la pantalla de su rol (el
 * token de acceso se pedirá con el de refresco en la primera llamada); si no, ofrece entrar como
 * adulto o vincular el móvil de un hijo.
 */
public class InicioActivity extends AppCompatActivity {

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion != null) {
            Navegacion.abrirPrincipal(this, sesion);
            return;
        }
        ActivityInicioBinding vista = ActivityInicioBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        vista.adulto.setOnClickListener(v -> startActivity(new Intent(this, AccesoAdultoActivity.class)));
        vista.registro.setOnClickListener(v -> startActivity(new Intent(this, RegistroActivity.class)));
        vista.hijo.setOnClickListener(v -> startActivity(new Intent(this, VincularActivity.class)));
        vista.invitacion.setOnClickListener(v -> RegistroActivity.unirse(this));
    }
}
