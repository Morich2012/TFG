package es.upm.tfg.tienda;

import java.math.BigDecimal;

import es.upm.tfg.cuentas.CategoriaDto;

/** Esquema {@code Recompensa}. {@code precioEuros} es informativo; se paga siempre en monedas. */
public record RecompensaDto(long id, String nombre, String descripcion, TipoRecompensa tipo, CategoriaDto categoria,
        long precio, BigDecimal precioEuros, Integer existencias, String icono, boolean archivada,
        boolean suscripcion, long precioBase, boolean escasez) {

    /** El precio para quien tiene la mecánica OFERTA_DEMANDA: con recargo si quedan pocas. */
    RecompensaDto conEscasez() {
        long p = Escasez.precio(precioBase, existencias);
        return new RecompensaDto(id, nombre, descripcion, tipo, categoria, p, precioEuros, existencias, icono, archivada,
                suscripcion, precioBase, p != precioBase);
    }
}
