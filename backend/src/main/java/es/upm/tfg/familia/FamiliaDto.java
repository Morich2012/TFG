package es.upm.tfg.familia;

/**
 * Esquema {@code Familia} de la OpenAPI. {@code bloqueoPbSemanal}: premio de las huchas bloqueadas;
 * {@code diasEsperaDeseos}: lo que espera un deseo de la lista antes de poder comprarlo.
 */
public record FamiliaDto(long id, String nombre, String nombreMoneda, int monedasPorEuro, int bloqueoPbSemanal,
        int diasEsperaDeseos) {

    public static FamiliaDto de(Familia f) {
        return new FamiliaDto(f.getId(), f.getNombre(), f.getNombreMoneda(), f.getMonedasPorEuro(),
                f.getBloqueoPbSemanal(), f.getDiasEsperaDeseos());
    }
}
