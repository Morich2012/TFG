package es.upm.tfg.app.ui;

import android.content.Context;
import android.graphics.Color;
import android.graphics.drawable.GradientDrawable;

import androidx.core.content.ContextCompat;

import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;

/**
 * Cómo se pinta la personalización (RF-42). El servidor guarda solo códigos; aquí están los colores,
 * marcos y emblemas. Un código que la app no conoce se ignora (se ve como sin adorno).
 * Los colores oscuros tienen contraste de al menos 4,5:1 con el texto blanco de la cabecera.
 */
final class Adornos {

    private Adornos() {
    }

    /** Color de la cabecera del hijo. */
    static int colorCabecera(Context c, String color) {
        if (color == null) {
            return ContextCompat.getColor(c, R.color.primario);
        }
        switch (color) {
            case "COLOR_MENTA":
                return Color.parseColor("#1F7A5C");
            case "COLOR_MANDARINA":
                return Color.parseColor("#B8520A");
            case "COLOR_LAVANDA":
                return Color.parseColor("#6A4BB8");
            case "COLOR_FRESA":
                return Color.parseColor("#C2335A");
            case "COLOR_ORO":
                return Color.parseColor("#8A6200");
            default:
                return ContextCompat.getColor(c, R.color.primario);
        }
    }

    /** Un tono más oscuro de la cabecera, para el fondo de la barra de nivel. */
    static int colorOscuro(Context c, String color) {
        return androidx.core.graphics.ColorUtils.blendARGB(colorCabecera(c, color), Color.BLACK, 0.3f);
    }

    /** Color claro del círculo de la ardilla, a juego con la cabecera. */
    static int colorClaro(Context c, String color) {
        if (color == null) {
            return ContextCompat.getColor(c, R.color.primario_claro);
        }
        switch (color) {
            case "COLOR_MENTA":
                return Color.parseColor("#D3F0E4");
            case "COLOR_MANDARINA":
                return Color.parseColor("#FFE3CC");
            case "COLOR_LAVANDA":
                return Color.parseColor("#E6DDF7");
            case "COLOR_FRESA":
                return Color.parseColor("#FADCE4");
            case "COLOR_ORO":
                return Color.parseColor("#FFF0C2");
            default:
                return ContextCompat.getColor(c, R.color.primario_claro);
        }
    }

    /** Cabecera redondeada por abajo, como fondo_cabecera, en el color elegido. */
    static GradientDrawable cabecera(Context c, String color) {
        GradientDrawable d = new GradientDrawable();
        d.setColor(colorCabecera(c, color));
        float r = 28 * c.getResources().getDisplayMetrics().density;
        d.setCornerRadii(new float[] {0, 0, 0, 0, r, r, r, r});
        return d;
    }

    /** Círculo detrás de la ardilla o del avatar, con el marco elegido alrededor. */
    static GradientDrawable circulo(Context c, String color, String marco) {
        float dp = c.getResources().getDisplayMetrics().density;
        GradientDrawable d = new GradientDrawable();
        d.setShape(GradientDrawable.OVAL);
        d.setColor(colorClaro(c, color));
        if (marco != null) {
            switch (marco) {
                case "MARCO_MADERA":
                    d.setStroke(Math.round(7 * dp), Color.parseColor("#8B5A2B"));
                    break;
                case "MARCO_PLATA":
                    d.setStroke(Math.round(7 * dp), Color.parseColor("#9EA7AD"));
                    break;
                case "MARCO_ORO":
                    d.setStroke(Math.round(8 * dp), Color.parseColor("#F2B705"));
                    break;
                case "MARCO_CORAZON":
                    d.setStroke(Math.round(8 * dp), Color.parseColor("#E8457A"), 10 * dp, 5 * dp);
                    break;
                case "MARCO_ESTRELLAS":
                    d.setStroke(Math.round(9 * dp), Color.parseColor("#FFC93C"), 4 * dp, 4 * dp);
                    break;
                default:
                    break;
            }
        }
        return d;
    }

    /** El emblema es un emoji en una chapa blanca junto a la ardilla; null si no lleva. */
    static String emoji(String emblema) {
        if (emblema == null) {
            return null;
        }
        switch (emblema) {
            case "EMBLEMA_BELLOTA":
                return "🌰";
            case "EMBLEMA_ESTRELLA":
                return "⭐";
            case "EMBLEMA_COHETE":
                return "🚀";
            case "EMBLEMA_CORONA":
                return "👑";
            case "EMBLEMA_TROFEO":
                return "🏆";
            case "EMBLEMA_BOMBILLA":
                return "💡";
            case "EMBLEMA_PLANTA":
                return "🌱";
            default:
                return null;
        }
    }

    /** Lo equipado según la lista de adornos del servidor. */
    static Dto.Apariencia equipada(List<Dto.Adorno> adornos) {
        Dto.Apariencia a = new Dto.Apariencia();
        for (Dto.Adorno x : adornos) {
            if (!x.equipado) {
                continue;
            }
            switch (x.tipo) {
                case "COLOR" -> a.color = x.codigo;
                case "MARCO" -> a.marco = x.codigo;
                case "TITULO" -> a.titulo = x.codigo;
                case "EMBLEMA" -> a.emblema = x.codigo;
                default -> { }
            }
        }
        return a;
    }

    /** Nombre del título equipado, o null. */
    static String titulo(List<Dto.Adorno> adornos) {
        for (Dto.Adorno x : adornos) {
            if (x.equipado && "TITULO".equals(x.tipo)) {
                return x.nombre;
            }
        }
        return null;
    }

    /** La misma apariencia con un adorno puesto (o quitado si {@code codigo} es null). */
    static Dto.Apariencia con(Dto.Apariencia a, String tipo, String codigo) {
        Dto.Apariencia n = new Dto.Apariencia(a.color, a.marco, a.titulo, a.emblema);
        switch (tipo) {
            case "COLOR" -> n.color = codigo;
            case "MARCO" -> n.marco = codigo;
            case "TITULO" -> n.titulo = codigo;
            case "EMBLEMA" -> n.emblema = codigo;
            default -> { }
        }
        return n;
    }
}
