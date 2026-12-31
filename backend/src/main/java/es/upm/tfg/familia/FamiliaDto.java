package es.upm.tfg.familia;

/**
 * Esquema {@code Familia} de la OpenAPI. {@code bloqueoPbSemanal}: premio de las huchas bloqueadas;
 * {@code diasEsperaDeseos}: lo que espera un deseo de la lista antes de poder comprarlo;
 * {@code bellotasPorLogro}: lo que pagan los padres por cada logro del hijo (0 = nada).
 */
public record FamiliaDto(long id, String nombre, String nombreMoneda, int monedasPorEuro, int bloqueoPbSemanal,
        int diasEsperaDeseos, int bellotasPorLogro) {

    public static FamiliaDto de(Familia f) {
        return new FamiliaDto(f.getId(), f.getNombre(), f.getNombreMoneda(), f.getMonedasPorEuro(),
                f.getBloqueoPbSemanal(), f.getDiasEsperaDeseos(), f.getBellotasPorLogro());
    }
}
