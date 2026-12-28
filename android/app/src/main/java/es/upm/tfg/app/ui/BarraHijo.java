package es.upm.tfg.app.ui;

import java.util.List;

import android.app.Activity;
import android.widget.Toast;

import androidx.core.content.ContextCompat;

import com.google.android.material.badge.BadgeDrawable;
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
    /** Retos que le han propuesto y aún no ha aceptado: el círculo naranja de la pestaña Tareas. */
    private static int retosPorAceptar;
    /** Vídeos pendientes (llaves y recomendados): el círculo naranja de la pestaña Yo. */
    private static int videosPendientes;

    private BarraHijo() {
    }

    /** Lo llama el modelo del hijo cada vez que recibe sus datos. */
    static void recordar(List<Dto.MecanicaMiembro> m, boolean huchas) {
        mecanicas = m;
        tieneHuchas = huchas;
    }

    /** Cuántos retos esperan respuesta (lo llaman las pantallas que cargan los retos). */
    static int porAceptar(List<Dto.Reto> retos) {
        int n = 0;
        for (Dto.Reto r : retos) {
            if ("PROPUESTO".equals(r.estado)) {
                n++;
            }
        }
        return n;
    }

    /** Recuerda los retos por aceptar y pone el círculo naranja con su número sobre «Tareas». */
    static void avisarRetos(BottomNavigationView barra, List<Dto.Reto> retos) {
        retosPorAceptar = porAceptar(retos);
        pintarAviso(barra);
    }

    /**
     * Recuerda los vídeos pendientes y pone el círculo naranja con su número sobre «Yo» (donde está
     * Aprende). Con {@code videos} null (aún no han llegado) se deja lo que había.
     */
    static void avisarVideos(BottomNavigationView barra, HijoViewModel.Estado e) {
        if (e.videos != null) {
            videosPendientes = e.videosPendientes().size();
        }
        pintarAviso(barra);
    }

    private static void pintarAviso(BottomNavigationView barra) {
        circulo(barra, R.id.nav_tareas, retosPorAceptar, R.plurals.retos_por_aceptar);
        circulo(barra, R.id.nav_yo, videosPendientes, R.plurals.videos_pendientes);
    }

    private static void circulo(BottomNavigationView barra, int pestana, int numero, int descripcion) {
        if (numero <= 0) {
            barra.removeBadge(pestana);
            return;
        }
        BadgeDrawable aviso = barra.getOrCreateBadge(pestana);
        aviso.setNumber(numero);
        aviso.setBackgroundColor(ContextCompat.getColor(barra.getContext(), R.color.acento));
        aviso.setBadgeTextColor(ContextCompat.getColor(barra.getContext(), android.R.color.white));
        aviso.setContentDescriptionQuantityStringsResource(descripcion);
        aviso.setVisible(true);
    }

    static void poner(Activity actividad, BottomNavigationView barra, int actual) {
        barra.setSelectedItemId(actual);
        Pestanas.botarIcono(barra, actual);
        pintarAviso(barra);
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
            Pestanas.ir(actividad, destino(id), HijoActivity.class);
            return false; // la pestaña actual sigue marcada si se vuelve con «atrás» (ver Pestanas)
        });
        barra.setOnItemReselectedListener(item -> {
        });
    }

    /** Abre otra pestaña desde un enlace de la pantalla (p. ej. la tarjeta de la hucha en el inicio). */
    static void abrir(Activity actividad, int destino) {
        String bloqueo = bloqueo(destino);
        if (bloqueo != null) {
            Toast.makeText(actividad, bloqueo, Toast.LENGTH_LONG).show();
        } else {
            Pestanas.ir(actividad, destino(destino), HijoActivity.class);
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

    /** Si puede crear huchas con meta (o aún no se sabe: entonces decide el servidor). */
    static boolean puedeCrearHuchas() {
        if (mecanicas == null) {
            return true;
        }
        Dto.MecanicaMiembro m = Desbloqueos.buscar(mecanicas, "HUCHA_META");
        return m == null || m.desbloqueada();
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
}
