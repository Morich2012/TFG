package es.upm.tfg.app.ui;

import androidx.annotation.Nullable;

/**
 * Cómo ha personalizado el hijo su hucha: un dibujo (emoji) y el color de la tapa. Se guarda en el
 * campo {@code icono} de la hucha, que ya existe en la API, como «🚲:verde», así no hace falta tocar
 * el servidor. Los iconos antiguos («hucha», «corazon») se leen como «sin personalizar».
 */
final class EstiloHucha {

    /** Dibujos para elegir: cosas por las que un niño suele ahorrar. */
    static final String[] DIBUJOS = {"🚲", "🎮", "⚽", "📚", "🎁", "✈️", "🎵", "👟", "🐶", "🎨", "🧸", "⭐"};
    /** Claves de color, en el orden en que salen; el primero es el de siempre (azul). */
    static final String[] COLORES = {"azul", "naranja", "verde", "morado", "rosa", "rojo"};
    private static final int[] TAPAS = {0xFF1A66CC, 0xFFF7922B, 0xFF2E8B57, 0xFF8E5BD6, 0xFFE0569B, 0xFFD64541};

    @Nullable
    final String dibujo;
    final String color;

    EstiloHucha(@Nullable String dibujo, String color) {
        this.dibujo = dibujo;
        this.color = indice(color) < 0 ? COLORES[0] : color;
    }

    static EstiloHucha de(@Nullable String icono) {
        if (icono == null) {
            return new EstiloHucha(null, COLORES[0]);
        }
        int dosPuntos = icono.lastIndexOf(':');
        if (dosPuntos <= 0) {
            return new EstiloHucha(null, COLORES[0]);
        }
        return new EstiloHucha(icono.substring(0, dosPuntos), icono.substring(dosPuntos + 1));
    }

    /** Lo que se guarda en la hucha (como mucho 40 caracteres, de sobra). */
    String icono() {
        return (dibujo == null ? "" : dibujo) + ":" + color;
    }

    boolean personalizada() {
        return dibujo != null && !dibujo.isEmpty() || !COLORES[0].equals(color);
    }

    int colorTapa() {
        return TAPAS[Math.max(0, indice(color))];
    }

    static int colorTapa(String clave) {
        return TAPAS[Math.max(0, indice(clave))];
    }

    private static int indice(String clave) {
        for (int i = 0; i < COLORES.length; i++) {
            if (COLORES[i].equals(clave)) {
                return i;
            }
        }
        return -1;
    }
}
