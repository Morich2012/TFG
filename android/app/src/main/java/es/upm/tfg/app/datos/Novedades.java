package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Qué ha cambiado desde la última vez que el hijo abrió la app: si ha subido de nivel, qué
 * mecánicas se le han abierto y qué logros ha conseguido (CU-26, paso 4). La app guarda una
 * {@link Foto} del progreso y la compara con la nueva. Java puro, sin Android, para probarla.
 */
public final class Novedades {

    public final int nivelAnterior;
    public final int nivel;
    /** Códigos de las mecánicas que antes estaban bloqueadas y ahora no. */
    public final List<String> desbloqueadas;
    /** Códigos de los logros nuevos. */
    public final List<String> logros;

    private Novedades(int nivelAnterior, int nivel, List<String> desbloqueadas, List<String> logros) {
        this.nivelAnterior = nivelAnterior;
        this.nivel = nivel;
        this.desbloqueadas = Collections.unmodifiableList(desbloqueadas);
        this.logros = Collections.unmodifiableList(logros);
    }

    public boolean subioDeNivel() {
        return nivel > nivelAnterior;
    }

    public boolean hay() {
        return subioDeNivel() || !desbloqueadas.isEmpty() || !logros.isEmpty();
    }

    /** Sin foto anterior (primera vez en este móvil) no hay novedades: no se celebra todo de golpe. */
    public static Novedades entre(Foto antes, Foto ahora) {
        if (antes == null) {
            return new Novedades(ahora.nivel, ahora.nivel, new ArrayList<>(), new ArrayList<>());
        }
        List<String> mecanicas = new ArrayList<>(ahora.desbloqueadas);
        mecanicas.removeAll(antes.desbloqueadas);
        List<String> logros = new ArrayList<>(ahora.logros);
        logros.removeAll(antes.logros);
        return new Novedades(antes.nivel, ahora.nivel, mecanicas, logros);
    }

    /** Lo que se recuerda del progreso: nivel, mecánicas desbloqueadas y logros conseguidos. */
    public static final class Foto {
        final int nivel;
        final Set<String> desbloqueadas;
        final Set<String> logros;

        public Foto(int nivel, Set<String> desbloqueadas, Set<String> logros) {
            this.nivel = nivel;
            this.desbloqueadas = new LinkedHashSet<>(desbloqueadas);
            this.logros = new LinkedHashSet<>(logros);
        }

        public static Foto de(Dto.Progreso p, List<Dto.MecanicaMiembro> mecanicas) {
            Set<String> abiertas = new LinkedHashSet<>();
            for (Dto.MecanicaMiembro m : mecanicas) {
                if (m.desbloqueada()) {
                    abiertas.add(m.codigo);
                }
            }
            Set<String> conseguidos = new LinkedHashSet<>();
            if (p.logros != null) {
                for (Dto.LogroConseguido l : p.logros) {
                    if (l.conseguidoEn != null) {
                        conseguidos.add(l.codigo);
                    }
                }
            }
            return new Foto(p.nivel, abiertas, conseguidos);
        }

        /** Texto para guardarla: {@code nivel;MEC1,MEC2;LOGRO1}. */
        public String texto() {
            return nivel + ";" + String.join(",", desbloqueadas) + ";" + String.join(",", logros);
        }

        /** null si el texto no es una foto válida. */
        public static Foto leer(String texto) {
            if (texto == null) {
                return null;
            }
            String[] partes = texto.split(";", -1);
            try {
                return partes.length != 3 ? null
                        : new Foto(Integer.parseInt(partes[0]), lista(partes[1]), lista(partes[2]));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private static Set<String> lista(String s) {
            return s.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(s.split(",")));
        }
    }
}
