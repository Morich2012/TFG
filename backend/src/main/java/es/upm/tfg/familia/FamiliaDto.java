package es.upm.tfg.familia;

/** Esquema {@code Familia} de la OpenAPI. {@code bloqueoPbSemanal}: premio de las huchas bloqueadas. */
public record FamiliaDto(long id, String nombre, String nombreMoneda, int monedasPorEuro, int bloqueoPbSemanal) {

    public static FamiliaDto de(Familia f) {
        return new FamiliaDto(f.getId(), f.getNombre(), f.getNombreMoneda(), f.getMonedasPorEuro(),
                f.getBloqueoPbSemanal());
    }
}
