package es.upm.tfg.app.ui;

import java.util.HashSet;
import java.util.Set;

import android.app.Application;

/**
 * Carga en segundo plano las otras pestañas en cuanto el Inicio tiene sus datos. Cada pantalla
 * recuerda lo último que cargó (ver {@link ModeloBase}), así que al abrir una pestaña por primera vez
 * ya se ve con sus datos, en vez de vacía y apareciendo luego a trozos. Solo una vez por miembro
 * mientras la app está abierta; después cada pestaña recarga sola al abrirla.
 */
final class Precarga {

    private static final Set<String> HECHAS = new HashSet<>();

    private Precarga() {
    }

    /** Las pestañas Tareas, Tienda y Familia del adulto. */
    static synchronized void adulto(Application app, String miembro) {
        if (HECHAS.add("adulto-" + miembro)) {
            new TareasViewModel(app).cargar();
            new TiendaAdultoViewModel(app).cargar();
            new FamiliaViewModel(app).cargar();
        }
    }

    static synchronized void hijo(Application app, String miembro) {
        if (HECHAS.add("hijo-" + miembro)) {
            new TiendaViewModel(app).cargar();
            new HuchasViewModel(app).cargar();
        }
    }
}
