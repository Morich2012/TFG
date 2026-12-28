package es.upm.tfg.app.ui;

/**
 * Un color fijo para cada miembro de la familia (según su id), para reconocerle de un vistazo en el
 * chat del Clan y en la barra de la megahucha. Cada uno tiene un tono vivo para las barras y otro
 * oscuro para su nombre, que sobre blanco tiene un contraste de al menos 4,5:1 (WCAG 2.2, 1.4.3).
 */
final class ColoresMiembro {

    private static final int[] VIVOS = {0xFFE07A2E, 0xFF2E8B57, 0xFF8E5BD6, 0xFF1A66CC, 0xFFD6457A, 0xFF1E9AA0};
    private static final int[] OSCUROS = {0xFF9A4A00, 0xFF1F5E3F, 0xFF6B3FB0, 0xFF0F4C9E, 0xFFA3325F, 0xFF136A6F};

    private ColoresMiembro() {
    }

    static int vivo(long miembroId) {
        return VIVOS[indice(miembroId)];
    }

    static int oscuro(long miembroId) {
        return OSCUROS[indice(miembroId)];
    }

    private static int indice(long miembroId) {
        return (int) Math.floorMod(miembroId, (long) VIVOS.length);
    }
}
