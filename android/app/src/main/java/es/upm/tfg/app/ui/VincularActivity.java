package es.upm.tfg.app.ui;

import android.os.Bundle;
import android.view.View;

import androidx.appcompat.app.AppCompatActivity;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.databinding.ActivityVincularBinding;

/**
 * Vincula el móvil de un hijo con el código de un solo uso que genera un adulto (POST /sesiones,
 * tipo CODIGO_VINCULACION). El hijo no tiene correo ni contraseña: a partir de aquí entra con el
 * token de refresco guardado en este dispositivo.
 */
public class VincularActivity extends AppCompatActivity {

    private ActivityVincularBinding vista;

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        vista = ActivityVincularBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        vista.vincular.setOnClickListener(v -> vincular());
    }

    private void vincular() {
        String codigo = AccesoAdultoActivity.texto(vista.codigo.getText()).toUpperCase(java.util.Locale.ROOT);
        if (codigo.isEmpty()) {
            return;
        }
        ocupado(true);
        ClienteApi cliente = Navegacion.app(this).cliente();
        cliente.enviar(cliente.api().crearSesion(Dto.PeticionSesion.conCodigoVinculacion(codigo, getString(R.string.nombre_dispositivo))),
                new ClienteApi.Resultado<Dto.Sesion>() {
                    @Override
                    public void ok(Dto.Sesion sesion) {
                        cliente.iniciar(sesion);
                        Navegacion.abrirPrincipal(VincularActivity.this, Navegacion.app(VincularActivity.this).almacen().sesion());
                    }

                    @Override
                    public void error(ErrorApi error) {
                        ocupado(false);
                        vista.error.setText(error.sesionCaducada() ? "El código no es válido o ha caducado" : error.getMessage());
                        vista.error.setVisibility(View.VISIBLE);
                    }
                });
    }

    private void ocupado(boolean si) {
        vista.vincular.setEnabled(!si);
        vista.cargando.setVisibility(si ? View.VISIBLE : View.GONE);
        if (si) {
            vista.error.setVisibility(View.GONE);
        }
    }
}
