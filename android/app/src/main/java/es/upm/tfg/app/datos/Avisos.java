package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.Collection;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Qué avisos notificar: los que no se han notificado ya (por su clave). Se recuerdan las últimas
 * {@link #RECORDAR} claves, porque el servidor puede devolver otra vez un aviso de la misma ventana.
 */
public final class Avisos {

    public static final int RECORDAR = 100;

    private Avisos() {
    }

    /** Los avisos nuevos, en el orden en que llegan. */
    public static List<Dto.Aviso> nuevos(List<Dto.Aviso> avisos, Collection<String> vistos) {
        List<Dto.Aviso> nuevos = new ArrayList<>();
        for (Dto.Aviso a : avisos) {
            if (!vistos.contains(a.clave)) {
                nuevos.add(a);
            }
        }
        return nuevos;
    }

    /** Las claves que recordar: las nuevas al final y, si pasan de {@link #RECORDAR}, sin las más viejas. */
    public static Set<String> recordar(List<String> vistos, List<Dto.Aviso> nuevos) {
        List<String> todas = new ArrayList<>(vistos);
        for (Dto.Aviso a : nuevos) {
            todas.add(a.clave);
        }
        int desde = Math.max(0, todas.size() - RECORDAR);
        return new LinkedHashSet<>(todas.subList(desde, todas.size()));
    }

    /** El instante más reciente de los avisos, o {@code porDefecto} si no hay. */
    public static String ultimo(List<Dto.Aviso> avisos, String porDefecto) {
        String ultimo = porDefecto;
        for (Dto.Aviso a : avisos) {
            if (a.cuando != null && (ultimo == null || java.time.OffsetDateTime.parse(a.cuando)
                    .isAfter(java.time.OffsetDateTime.parse(ultimo)))) {
                ultimo = a.cuando;
            }
        }
        return ultimo;
    }
}
