package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Qué ha cambiado desde la última vez que el hijo abrió la app: si ha subido de nivel o de etapa,
 * qué mecánicas se le han abierto, qué logros ha conseguido, qué huchas ha llenado y qué retos ha
 * superado (CU-26, paso 4). La app guarda una {@link Foto} del progreso y la compara con la nueva.
 * Los momentos grandes (hucha llena, nueva etapa) se celebran a pantalla completa; los demás, con
 * un confeti pequeño. Java puro, sin Android, para probarla.
 */
public final class Novedades {

    public final int nivelAnterior;
    public final int nivel;
    public final int etapaAnterior;
    public final int etapa;
    /** Códigos de las mecánicas que antes estaban bloqueadas y ahora no. */
    public final List<String> desbloqueadas;
    /** Códigos de los logros nuevos. */
    public final List<String> logros;
    /** Ids de las huchas que han llegado a su meta. */
    public final List<String> huchasLlenas;
    /** Ids de los retos superados. */
    public final List<String> retosSuperados;
    /** Puntos de experiencia ganados desde la última vez (0 si no se sabe). */
    public final int puntos;

    private Novedades(Foto antes, Foto ahora, List<String> desbloqueadas, List<String> logros,
            List<String> huchasLlenas, List<String> retosSuperados) {
        this.nivelAnterior = antes.nivel;
        this.nivel = ahora.nivel;
        this.etapaAnterior = antes.etapa < 0 ? ahora.etapa : antes.etapa;
        this.etapa = ahora.etapa;
        this.desbloqueadas = Collections.unmodifiableList(desbloqueadas);
        this.logros = Collections.unmodifiableList(logros);
        this.huchasLlenas = Collections.unmodifiableList(huchasLlenas);
        this.retosSuperados = Collections.unmodifiableList(retosSuperados);
        this.puntos = antes.experiencia < 0 ? 0 : Math.max(0, ahora.experiencia - antes.experiencia);
    }

    public boolean subioDeNivel() {
        return nivel > nivelAnterior;
    }

    public boolean cambioDeEtapa() {
        return etapa > etapaAnterior;
    }

    public boolean hay() {
        return subioDeNivel() || cambioDeEtapa() || !desbloqueadas.isEmpty() || !logros.isEmpty()
                || !huchasLlenas.isEmpty() || !retosSuperados.isEmpty();
    }

    /** Sin foto anterior (primera vez en este móvil) no hay novedades: no se celebra todo de golpe. */
    public static Novedades entre(Foto antes, Foto ahora) {
        if (antes == null) {
            return new Novedades(ahora, ahora, new ArrayList<>(), new ArrayList<>(), new ArrayList<>(),
                    new ArrayList<>());
        }
        return new Novedades(antes, ahora, nuevos(antes.desbloqueadas, ahora.desbloqueadas),
                nuevos(antes.logros, ahora.logros), nuevos(antes.huchasLlenas, ahora.huchasLlenas),
                nuevos(antes.retosSuperados, ahora.retosSuperados));
    }

    /** Lo que hay ahora y no había antes; si antes no se sabía (foto antigua), nada. */
    private static List<String> nuevos(Set<String> antes, Set<String> ahora) {
        List<String> lista = new ArrayList<>();
        if (antes != null) {
            lista.addAll(ahora);
            lista.removeAll(antes);
        }
        return lista;
    }

    /** Lo que se recuerda del progreso. */
    public static final class Foto {
        final int nivel;
        /** -1 si la foto es de una versión que no la guardaba. */
        final int etapa;
        final Set<String> desbloqueadas;
        final Set<String> logros;
        /** null si la foto es de una versión que no los guardaba. */
        final Set<String> huchasLlenas;
        final Set<String> retosSuperados;
        /** -1 si no se sabe. */
        final int experiencia;

        public Foto(int nivel, Set<String> desbloqueadas, Set<String> logros) {
            this(nivel, -1, -1, desbloqueadas, logros, null, null);
        }

        public Foto(int nivel, int etapa, int experiencia, Set<String> desbloqueadas, Set<String> logros,
                Set<String> huchasLlenas, Set<String> retosSuperados) {
            this.nivel = nivel;
            this.experiencia = experiencia;
            this.etapa = etapa;
            this.desbloqueadas = new LinkedHashSet<>(desbloqueadas);
            this.logros = new LinkedHashSet<>(logros);
            this.huchasLlenas = huchasLlenas == null ? null : new LinkedHashSet<>(huchasLlenas);
            this.retosSuperados = retosSuperados == null ? null : new LinkedHashSet<>(retosSuperados);
        }

        public static Foto de(Dto.Progreso p, List<Dto.MecanicaMiembro> mecanicas, List<Dto.Cuenta> huchas,
                List<Dto.Reto> retos) {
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
            Set<String> llenas = new LinkedHashSet<>();
            for (Dto.Cuenta h : huchas) {
                if (h.meta != null && h.meta > 0 && h.saldo >= h.meta) {
                    llenas.add(String.valueOf(h.id));
                }
            }
            Set<String> superados = new LinkedHashSet<>();
            for (Dto.Reto r : retos) {
                if ("SUPERADO".equals(r.estado)) {
                    superados.add(String.valueOf(r.id));
                }
            }
            return new Foto(p.nivel, p.etapa == null ? 1 : p.etapa, p.experiencia, abiertas, conseguidos, llenas, superados);
        }

        /** Texto para guardarla: {@code nivel;MEC1,MEC2;LOGRO1;etapa;HUCHA1;RETO1;experiencia}. */
        public String texto() {
            return nivel + ";" + String.join(",", desbloqueadas) + ";" + String.join(",", logros) + ";" + etapa + ";"
                    + (huchasLlenas == null ? "" : String.join(",", huchasLlenas)) + ";"
                    + (retosSuperados == null ? "" : String.join(",", retosSuperados)) + ";" + experiencia;
        }

        /**
         * La foto guardada con una hucha más marcada como llena: la pantalla de Huchas ya la ha
         * celebrado y el Inicio no debe repetirlo. Si no hay foto o es antigua, se deja como está.
         */
        public static String conHuchaLlena(String texto, String huchaId) {
            Foto f = leer(texto);
            if (f == null || f.huchasLlenas == null) {
                return texto;
            }
            f.huchasLlenas.add(huchaId);
            return f.texto();
        }

        /** null si el texto no es una foto válida. Lee también las de 3 partes de versiones anteriores. */
        public static Foto leer(String texto) {
            if (texto == null) {
                return null;
            }
            String[] partes = texto.split(";", -1);
            try {
                if (partes.length == 3) {
                    return new Foto(Integer.parseInt(partes[0]), lista(partes[1]), lista(partes[2]));
                }
                return partes.length != 7 ? null
                        : new Foto(Integer.parseInt(partes[0]), Integer.parseInt(partes[3]),
                                Integer.parseInt(partes[6]), lista(partes[1]), lista(partes[2]), lista(partes[4]),
                                lista(partes[5]));
            } catch (NumberFormatException e) {
                return null;
            }
        }

        private static Set<String> lista(String s) {
            return s.isEmpty() ? new LinkedHashSet<>() : new LinkedHashSet<>(Arrays.asList(s.split(",")));
        }
    }
}
