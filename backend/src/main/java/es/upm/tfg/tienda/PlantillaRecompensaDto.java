package es.upm.tfg.tienda;

/** Esquema {@code PlantillaRecompensa} (RF-37). */
public record PlantillaRecompensaDto(long id, String nombre, TipoRecompensa tipo, long precioSugerido, String icono) {
}
