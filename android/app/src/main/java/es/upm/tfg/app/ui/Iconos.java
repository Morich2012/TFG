package es.upm.tfg.app.ui;

import java.util.Arrays;

import es.upm.tfg.app.R;

/**
 * Los 16 iconos de recompensa (dibujados para el proyecto). El servidor solo guarda el código; los
 * de las plantillas antiguas (cromos, pizza, «recompensa») se dibujan con el más parecido.
 */
final class Iconos {

    static final String[] CODIGOS = {"helado", "entrada", "mando", "libro", "juguete", "pelota", "ropa",
            "excursion", "pantalla", "chuches", "musica", "regalo", "mascota", "viaje", "deporte", "euro"};
    private static final int[] DIBUJOS = {R.drawable.icono_helado, R.drawable.icono_entrada, R.drawable.icono_mando,
            R.drawable.icono_libro, R.drawable.icono_juguete, R.drawable.icono_pelota, R.drawable.icono_ropa,
            R.drawable.icono_excursion, R.drawable.icono_pantalla, R.drawable.icono_chuches, R.drawable.icono_musica,
            R.drawable.icono_regalo, R.drawable.icono_mascota, R.drawable.icono_viaje, R.drawable.icono_deporte,
            R.drawable.icono_euro};

    private Iconos() {
    }

    /** Posición en {@link #CODIGOS}, con los códigos antiguos traducidos; -1 si no se conoce. */
    static int posicion(String codigo) {
        if (codigo == null) {
            return -1;
        }
        String c = switch (codigo) {
            case "cromos" -> "juguete";
            case "pizza" -> "chuches";
            default -> codigo;
        };
        return Arrays.asList(CODIGOS).indexOf(c);
    }

    /** El dibujo del código; si no se conoce, el que va con el tipo de recompensa. */
    static int dibujo(String codigo, String tipo) {
        int i = posicion(codigo);
        return DIBUJOS[i >= 0 ? i : posicion(porTipo(tipo))];
    }

    /** El dibujo de una categoría de gasto (sus códigos son los de las plantillas del servidor). */
    static int categoria(String codigo) {
        if (codigo == null) {
            return R.drawable.icono_otros;
        }
        String c = switch (codigo) {
            case "caramelo" -> "chuches";
            case "camiseta" -> "ropa";
            case "movil" -> "pantalla";
            default -> codigo;
        };
        int i = posicion(c);
        return i >= 0 ? DIBUJOS[i] : R.drawable.icono_otros;
    }

    static int dibujo(int posicion) {
        return DIBUJOS[posicion];
    }

    /** Icono por defecto de cada tipo: dinero real, actividad o regalo. */
    static String porTipo(String tipo) {
        return "DINERO_REAL".equals(tipo) ? "euro" : "ACTIVIDAD".equals(tipo) ? "excursion" : "regalo";
    }
}
