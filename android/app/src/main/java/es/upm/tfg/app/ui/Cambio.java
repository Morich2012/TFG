package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.SharedPreferences;

import androidx.annotation.Nullable;

import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.AlmacenTokens;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;

/**
 * Cuántas bellotas vale un euro en la familia de la sesión. Se guarda en el móvil al abrir el Inicio
 * para que cualquier campo pueda enseñar los euros al momento, sin pedírselo otra vez al servidor.
 */
final class Cambio {

    private static final String PREFERENCIAS = "cambio";

    private Cambio() {
    }

    /** Bellotas por euro, o 0 si aún no se sabe (o la familia no tiene cambio). */
    static int de(Context c) {
        String clave = clave(c);
        return clave == null ? 0 : preferencias(c).getInt(clave, 0);
    }

    /** Lo pide al servidor y lo guarda; si falla, se queda el último que se supo. */
    static void refrescar(Context c) {
        AlmacenTokens.SesionGuardada s = ((TfgApp) c.getApplicationContext()).almacen().sesion();
        if (s == null) {
            return;
        }
        Context app = c.getApplicationContext();
        ClienteApi cliente = ((TfgApp) c.getApplicationContext()).cliente();
        cliente.enviar(cliente.api().obtenerFamilia(s.familiaId), new ClienteApi.Resultado<Dto.Familia>() {
            @Override
            public void ok(Dto.Familia f) {
                guardar(app, f);
            }

            @Override
            public void error(ErrorApi error) {
                // Sin red: se queda el que había.
            }
        });
    }

    static void guardar(Context c, @Nullable Dto.Familia f) {
        String clave = clave(c);
        if (f != null && clave != null) {
            preferencias(c).edit().putInt(clave, f.monedasPorEuro).apply();
        }
    }

    @Nullable
    private static String clave(Context c) {
        AlmacenTokens.SesionGuardada s = ((TfgApp) c.getApplicationContext()).almacen().sesion();
        return s == null ? null : "familia-" + s.familiaId;
    }

    private static SharedPreferences preferencias(Context c) {
        return c.getApplicationContext().getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
    }
}
