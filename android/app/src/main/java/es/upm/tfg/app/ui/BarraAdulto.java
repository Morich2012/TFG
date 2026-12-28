package es.upm.tfg.app.ui;

import android.app.Activity;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import es.upm.tfg.app.R;

/**
 * Barra inferior del adulto: Inicio, Tareas, Tienda y Familia. Funciona como la del hijo
 * ({@link Pestanas}), pero sin candados: el adulto puede usarlo todo.
 */
final class BarraAdulto {

    private BarraAdulto() {
    }

    static void poner(Activity actividad, BottomNavigationView barra, int actual) {
        barra.setSelectedItemId(actual);
        Pestanas.botarIcono(barra, actual);
        barra.setOnItemSelectedListener(item -> {
            if (item.getItemId() == actual) {
                return true;
            }
            Pestanas.ir(actividad, destino(item.getItemId()), AdultoActivity.class);
            return false; // la pestaña actual sigue marcada si se vuelve con «atrás» (ver Pestanas)
        });
        barra.setOnItemReselectedListener(item -> {
        });
    }

    /** Abre otra pestaña desde un enlace de la pantalla. */
    static void abrir(Activity actividad, int destino) {
        Pestanas.ir(actividad, destino(destino), AdultoActivity.class);
    }

    private static Class<?> destino(int id) {
        if (id == R.id.nav_tareas) {
            return TareasActivity.class;
        } else if (id == R.id.nav_tienda) {
            return TiendaAdultoActivity.class;
        } else if (id == R.id.nav_familia) {
            return FamiliaActivity.class;
        }
        return AdultoActivity.class;
    }
}
