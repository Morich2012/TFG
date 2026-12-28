package es.upm.tfg.app.ui;

import java.time.Instant;
import java.time.LocalDate;
import java.util.Locale;
import java.time.OffsetDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;

import android.content.Context;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;

/** Textos con formato que se usan en varias pantallas. */
final class Textos {

    private Textos() {
    }

    /** "1 moneda", "40 monedas". Los saldos son enteros (céntimos o monedas), nunca decimales. */
    static String monedas(Context c, long cantidad) {
        int plural = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, cantidad));
        return c.getResources().getQuantityString(R.plurals.monedas, plural, cantidad);
    }

    /** «falta 1 moneda» o «faltan 3 monedas», para frases como «Te %1$s» (te_faltan). */
    /** «Te quedaría 1 moneda» / «Te quedarían 3 monedas». */
    static String quedarian(Context c, long cantidad) {
        int plural = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, cantidad));
        return c.getResources().getQuantityString(R.plurals.te_quedarian, plural, monedas(c, cantidad));
    }

    static String faltan(Context c, long cantidad) {
        int plural = (int) Math.max(Integer.MIN_VALUE, Math.min(Integer.MAX_VALUE, cantidad));
        return c.getResources().getQuantityString(R.plurals.faltan_monedas, plural, monedas(c, cantidad));
    }

    /** Hora local (HH:mm) de un instante ISO-8601 del servidor, p. ej. la caducidad de un código. */
    static String hora(String instante) {
        try {
            return DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault()).format(Instant.parse(instante));
        } catch (RuntimeException e) {
            return "—";
        }
    }

    /** Nombre para el hijo de cada tipo de ingreso de las estadísticas. */
    /** «Has llenado tu hucha «Bici» y Mamá te ha felicitado así:», o «Mamá te dice:» si no hay motivo. */
    static String quienFelicita(Context c, Dto.Felicitacion f) {
        return f.motivo == null || f.motivo.isEmpty() ? c.getString(R.string.te_dice, f.autorNombre)
                : c.getString(R.string.felicitacion_motivo, f.motivo, f.autorNombre);
    }

    static String tipoIngreso(Context c, String tipo) {
        return tipoIngreso(c, tipo, false);
    }

    /** Igual, pero con «De los adultos de la familia» en vez de «De tus padres» si lo mira un adulto. */
    static String tipoIngreso(Context c, String tipo, boolean adulto) {
        if (adulto && "AJUSTE_MANUAL".equals(tipo)) {
            return c.getString(R.string.ingreso_ajuste_adulto);
        }
        switch (tipo) {
            case "RECOMPENSA_TAREA":
                return c.getString(R.string.ingreso_tareas);
            case "PAGA":
                return c.getString(R.string.ingreso_paga);
            case "INTERES":
                return c.getString(R.string.ingreso_interes);
            case "BONIFICACION_BLOQUEO":
                return c.getString(R.string.ingreso_bonificacion);
            case "TRANSFERENCIA":
                return c.getString(R.string.ingreso_transferencia);
            case "RECOMPENSA_RETO":
                return c.getString(R.string.ingreso_reto);
            case "AJUSTE_MANUAL":
                return c.getString(R.string.ingreso_ajuste);
            case "SERVICIO":
                return c.getString(R.string.ingreso_servicio);
            case "ADELANTO_PAGA":
                return c.getString(R.string.ingreso_adelanto);
            default:
                return c.getString(R.string.ingreso_otros);
        }
    }

    /** Nombre de cada área de contenido de PISA (DT, PG, RR, PF). */
    static String areaPisa(Context c, String area) {
        if (area == null) {
            return "";
        }
        switch (area) {
            case "DT":
                return c.getString(R.string.area_DT);
            case "PG":
                return c.getString(R.string.area_PG);
            case "RR":
                return c.getString(R.string.area_RR);
            case "PF":
                return c.getString(R.string.area_PF);
            default:
                return area;
        }
    }

    /** Un número con separador de miles: 1.250. */
    static String numero(long n) {
        return String.format(Locale.forLanguageTag("es-ES"), "%,d", n);
    }

    /** "13/12/2026" a partir de un instante ISO-8601 del servidor, en la zona del móvil. */
    static String fecha(String instante) {
        try {
            return DateTimeFormatter.ofPattern("d/M/yyyy").withZone(ZoneId.systemDefault())
                    .format(OffsetDateTime.parse(instante));
        } catch (RuntimeException e) {
            return "—";
        }
    }

    /** "sábado 28 de diciembre a las 21:05" a partir de un instante ISO-8601, en la zona del móvil. */
    static String fechaHora(String instante) {
        try {
            return DateTimeFormatter.ofPattern("EEEE d 'de' MMMM 'a las' H:mm", Locale.forLanguageTag("es-ES"))
                    .withZone(ZoneId.systemDefault()).format(OffsetDateTime.parse(instante));
        } catch (RuntimeException e) {
            return "—";
        }
    }

    /** "10 de enero", para que un niño la lea sin pensar. */
    static String diaLargo(LocalDate dia) {
        return DateTimeFormatter.ofPattern("d 'de' MMMM", Locale.forLanguageTag("es-ES")).format(dia);
    }

    /** "lunes 15/12" a partir de una fecha ISO (AAAA-MM-DD) del servidor. */
    static String dia(String fecha) {
        try {
            return DateTimeFormatter.ofPattern("EEEE d/M", Locale.forLanguageTag("es-ES")).format(LocalDate.parse(fecha));
        } catch (RuntimeException e) {
            return fecha;
        }
    }
}
