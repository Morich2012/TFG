package es.upm.tfg.app.datos;

import java.time.Instant;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/**
 * Lo que la inflación ha hecho con el precio de una recompensa, a partir de su historial
 * (historialPrecios): desde el último precio que puso un adulto (alta o edición) hasta el de hoy.
 * Sirve para que el hijo vea la inflación en algo que quiere, no solo como un porcentaje.
 */
public final class Precios {

    private Precios() {
    }

    /** Precio de partida (puesto por un adulto), desde cuándo, precio actual y cuántas subidas hubo. */
    public static final class Subida {
        public final long antes;
        public final String desde;
        public final long ahora;
        public final int subidas;

        Subida(long antes, String desde, long ahora, int subidas) {
            this.antes = antes;
            this.desde = desde;
            this.ahora = ahora;
            this.subidas = subidas;
        }
    }

    /**
     * La subida por inflación desde el último precio puesto a mano; null si no ha subido por
     * inflación (sin historial, sin subidas o si un adulto lo ha cambiado después).
     */
    public static Subida porInflacion(List<Dto.PrecioHistorico> historial) {
        if (historial == null || historial.isEmpty()) {
            return null;
        }
        List<Dto.PrecioHistorico> orden = new ArrayList<>(historial);
        orden.sort(Comparator.comparing(p -> instante(p.desde)));
        int base = -1;
        for (int i = 0; i < orden.size(); i++) {
            if (!"INFLACION".equals(orden.get(i).motivo)) {
                base = i;
            }
        }
        if (base < 0 || base == orden.size() - 1) {
            return null;
        }
        Dto.PrecioHistorico inicio = orden.get(base);
        Dto.PrecioHistorico fin = orden.get(orden.size() - 1);
        if (fin.precio <= inicio.precio) {
            return null;
        }
        return new Subida(inicio.precio, inicio.desde, fin.precio, orden.size() - 1 - base);
    }

    private static Instant instante(String fecha) {
        try {
            return OffsetDateTime.parse(fecha).toInstant();
        } catch (RuntimeException e) {
            return Instant.MIN;
        }
    }
}
