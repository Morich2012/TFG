package es.upm.tfg.app.datos;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;

/**
 * Los tipos de reto (RF-24) y qué pide cada uno al proponerlo, con las mismas reglas que el
 * servidor (objetivo, categoría), y el orden en que se enseñan.
 *
 * <p>No depende de Android, para probarlo en la JVM.</p>
 */
public final class Retos {

    /** En el mismo orden que el array de textos {@code tipos_reto}. */
    public static final List<String> TIPOS = Collections.unmodifiableList(Arrays.asList(
            "AHORRAR_CANTIDAD", "COMPLETAR_TAREAS", "CUMPLIR_PRESUPUESTO", "NO_GASTAR_EN_CATEGORIA",
            "TASA_AHORRO", "NO_TOCAR_HUCHA", "SALDO_MINIMO", "GASTAR_MENOS"));

    public enum Categoria { SI, NO, OPCIONAL }

    private Retos() {
    }

    public static boolean conObjetivo(String tipo) {
        return "AHORRAR_CANTIDAD".equals(tipo) || "COMPLETAR_TAREAS".equals(tipo) || "TASA_AHORRO".equals(tipo)
                || "SALDO_MINIMO".equals(tipo);
    }

    public static Categoria categoria(String tipo) {
        if ("NO_GASTAR_EN_CATEGORIA".equals(tipo)) {
            return Categoria.SI;
        }
        return "GASTAR_MENOS".equals(tipo) ? Categoria.OPCIONAL : Categoria.NO;
    }

    /** Si el objetivo escrito vale para el tipo: positivo y, en la tasa de ahorro, hasta 100. */
    public static boolean objetivoValido(String tipo, long objetivo) {
        return objetivo > 0 && (!"TASA_AHORRO".equals(tipo) || objetivo <= 100);
    }

    public static boolean abierto(Dto.Reto r) {
        return "PROPUESTO".equals(r.estado) || "ACEPTADO".equals(r.estado);
    }

    /**
     * Primero los abiertos (los propuestos, que esperan respuesta, antes que los aceptados) y luego el
     * resto. Entre los abiertos, el de la semana más cercana primero.
     */
    public static List<Dto.Reto> ordenar(List<Dto.Reto> retos) {
        List<Dto.Reto> propuestos = new ArrayList<>();
        List<Dto.Reto> aceptados = new ArrayList<>();
        List<Dto.Reto> resto = new ArrayList<>();
        for (Dto.Reto r : retos) {
            if ("PROPUESTO".equals(r.estado)) {
                propuestos.add(r);
            } else if ("ACEPTADO".equals(r.estado)) {
                aceptados.add(r);
            } else {
                resto.add(r);
            }
        }
        Comparator<Dto.Reto> porSemana = Comparator.comparing(r -> r.semana == null ? "" : r.semana);
        propuestos.sort(porSemana);
        aceptados.sort(porSemana);
        propuestos.addAll(aceptados);
        propuestos.addAll(resto);
        return propuestos;
    }
}
