package es.upm.tfg.retos;

import java.time.LocalDate;
import java.time.OffsetDateTime;

import es.upm.tfg.cuentas.CategoriaDto;

/**
 * Esquema Reto. {@code descripcion} es el reto en palabras para niños. {@code progreso} solo viene
 * mientras está aceptado y la semana abierta: cómo va, con las mismas cuentas que el cierre.
 */
public record RetoDto(long id, long hijoId, TipoReto tipo, Long objetivo, CategoriaDto categoria, LocalDate semana,
        long recompensa, int puntos, EstadoReto estado, String descripcion, Progreso progreso,
        OffsetDateTime propuestoEn, OffsetDateTime aceptadoEn, OffsetDateTime resueltoEn) {

    /**
     * {@code valor}: lo que lleva (monedas ahorradas, tareas, gasto, % ahorrado, retiradas o saldo
     * mínimo, según el tipo; null en el de presupuesto). {@code referencia}: lo gastado la semana
     * anterior en GASTAR_MENOS. {@code vaBien}: si la semana acabara ahora, lo superaría.
     */
    public record Progreso(Long valor, Long referencia, boolean vaBien) {
    }
}
