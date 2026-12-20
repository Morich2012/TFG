package es.upm.tfg.app.ui;

import java.util.List;

import android.app.Activity;
import android.content.Intent;
import android.widget.Toast;

import com.google.android.material.bottomnavigation.BottomNavigationView;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Desbloqueos;
import es.upm.tfg.app.datos.Dto;

/**
 * Barra inferior del hijo: Inicio, Tareas, Tienda, Huchas y Yo. Cada pestaña es una pantalla; al
 * cambiar de pestaña no se apilan, así que «atrás» desde cualquiera vuelve al Inicio y desde el
 * Inicio sale de la app. Tienda y Huchas respetan las mecánicas: si aún no están desbloqueadas, al
 * tocarlas se explica cuándo se abren en vez de abrirlas (el servidor lo impediría igualmente).
 */
final class BarraHijo {

    /** Lo último que se sabe de sus mecánicas; null hasta que el inicio lo carga (y entonces no se bloquea nada). */
    private static List<Dto.MecanicaMiembro> mecanicas;
    private static boolean tieneHuchas;

    private BarraHijo() {
    }

    /** Lo llama el modelo del hijo cada vez que recibe sus datos. */
    static void recordar(List<Dto.MecanicaMiembro> m, boolean huchas) {
        mecanicas = m;
        tieneHuchas = huchas;
    }

    static void poner(Activity actividad, BottomNavigationView barra, int actual) {
        barra.setSelectedItemId(actual);
        barra.setOnItemSelectedListener(item -> {
            int id = item.getItemId();
            if (id == actual) {
                return true;
            }
            String bloqueo = bloqueo(id);
            if (bloqueo != null) {
                Toast.makeText(actividad, bloqueo, Toast.LENGTH_LONG).show();
                return false;
            }
            ir(actividad, destino(id), actual);
            return true;
        });
        barra.setOnItemReselectedListener(item -> {
        });
    }

    /** Abre otra pestaña desde un enlace de la pantalla (p. ej. la tarjeta de la hucha en el inicio). */
    static void abrir(Activity actividad, int destino, int actual) {
        String bloqueo = bloqueo(destino);
        if (bloqueo != null) {
            Toast.makeText(actividad, bloqueo, Toast.LENGTH_LONG).show();
        } else {
            ir(actividad, destino(destino), actual);
        }
    }

    private static Class<?> destino(int id) {
        if (id == R.id.nav_tareas) {
            return TareasHijoActivity.class;
        } else if (id == R.id.nav_tienda) {
            return TiendaActivity.class;
        } else if (id == R.id.nav_huchas) {
            return HuchasActivity.class;
        } else if (id == R.id.nav_yo) {
            return YoActivity.class;
        }
        return HijoActivity.class;
    }

    /** Texto de desbloqueo si la pestaña aún no se puede abrir; null si se puede. */
    private static String bloqueo(int id) {
        String codigo = id == R.id.nav_tienda ? "TIENDA" : id == R.id.nav_huchas ? "HUCHA_META" : null;
        if (codigo == null || mecanicas == null || id == R.id.nav_huchas && tieneHuchas) {
            return null; // las huchas que ya tiene se pueden abrir aunque no pueda crear más
        }
        Dto.MecanicaMiembro m = Desbloqueos.buscar(mecanicas, codigo);
        return m == null || m.desbloqueada() ? null : m.desbloqueo;
    }

    private static void ir(Activity desde, Class<?> destino, int actual) {
        Intent i = new Intent(desde, destino).addFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT
                | Intent.FLAG_ACTIVITY_NO_ANIMATION);
        if (destino == HijoActivity.class) {
            i.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
            i.removeFlags(Intent.FLAG_ACTIVITY_REORDER_TO_FRONT);
        }
        desde.startActivity(i);
        desde.overridePendingTransition(0, 0);
        if (actual != R.id.nav_inicio) {
            desde.finish(); // solo el Inicio queda debajo
        }
    }
}
