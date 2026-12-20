package es.upm.tfg.app.datos;

import java.time.Instant;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeParseException;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.List;

/**
 * Los momentos que merece la pena celebrar: los que ven los padres en su Inicio (hucha llena, reto
 * superado, logro) y las cuentas de la pantalla de «¡Hucha llena!» (cuántas semanas ha tardado y
 * cuánto metía de media). Sale del historial de experiencia y de los movimientos, sin cambios en el
 * servidor. Java puro, sin Android, para probarla.
 */
public final class Momentos {

    /** Qué ha pasado: el texto lo pone la pantalla. */
    public enum Tipo { HUCHA_LLENA, RETO_SUPERADO, LOGRO }

    public static final class Momento {
        public final Tipo tipo;
        /** Nombre de la hucha o del logro; vacío para el reto. */
        public final String nombre;
        public final String creadoEn;

        Momento(Tipo tipo, String nombre, String creadoEn) {
            this.tipo = tipo;
            this.nombre = nombre;
            this.creadoEn = creadoEn;
        }
    }

    private static final String META = "Meta cumplida: ";
    private static final String LOGRO = "Logro: ";

    private Momentos() {
    }

    /**
     * Los momentos posteriores a {@code vistoHasta} (instante ISO-8601; null = ninguno visto), del más
     * nuevo al más antiguo, tal y como llega el historial.
     */
    public static List<Momento> nuevos(List<Dto.EventoExperiencia> eventos, String vistoHasta) {
        List<Momento> lista = new ArrayList<>();
        Instant visto = instante(vistoHasta);
        if (eventos == null) {
            return lista;
        }
        for (Dto.EventoExperiencia e : eventos) {
            Instant cuando = instante(e.creadoEn);
            if (cuando == null || (visto != null && !cuando.isAfter(visto))) {
                continue;
            }
            String d = e.descripcion == null ? "" : e.descripcion;
            if ("META_CUMPLIDA".equals(e.motivo)) {
                lista.add(new Momento(Tipo.HUCHA_LLENA, d.startsWith(META) ? d.substring(META.length()) : "",
                        e.creadoEn));
            } else if ("RETO_SUPERADO".equals(e.motivo)) {
                lista.add(new Momento(Tipo.RETO_SUPERADO, "", e.creadoEn));
            } else if (e.motivo != null && e.motivo.startsWith("LOGRO_")) {
                lista.add(new Momento(Tipo.LOGRO, d.startsWith(LOGRO) ? d.substring(LOGRO.length()) : d,
                        e.creadoEn));
            }
        }
        return lista;
    }

    /** El instante más reciente de la lista (para marcarla como vista), o {@code antes} si está vacía. */
    public static String masReciente(List<Momento> momentos, String antes) {
        String reciente = antes;
        for (Momento m : momentos) {
            Instant i = instante(m.creadoEn);
            Instant r = instante(reciente);
            if (i != null && (r == null || i.isAfter(r))) {
                reciente = m.creadoEn;
            }
        }
        return reciente;
    }

    /**
     * Semanas desde la primera vez que metió dinero en la hucha hasta {@code hoy} (mínimo 1), o -1 si
     * no hay ninguna entrada en los movimientos.
     */
    public static int semanasTardadas(List<Dto.Movimiento> movimientos, LocalDate hoy, ZoneId zona) {
        LocalDate primera = null;
        if (movimientos != null) {
            for (Dto.Movimiento m : movimientos) {
                Instant i = instante(m.creadoEn);
                if (i == null || !"ENTRADA".equals(m.sentido)) {
                    continue;
                }
                LocalDate dia = i.atZone(zona).toLocalDate();
                if (primera == null || dia.isBefore(primera)) {
                    primera = dia;
                }
            }
        }
        if (primera == null) {
            return -1;
        }
        return (int) Math.max(1, (ChronoUnit.DAYS.between(primera, hoy) + 6) / 7);
    }

    private static Instant instante(String iso) {
        if (iso == null) {
            return null;
        }
        try {
            return OffsetDateTime.parse(iso).toInstant();
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
