package es.upm.tfg.app.ui;

import es.upm.tfg.app.R;

/**
 * El dibujo de una tarea, según las palabras de su título («Hacer la cama» → cama, «Pasear al perro»
 * → huella). Los padres escriben el título libremente, así que se buscan palabras clave sin tildes ni
 * mayúsculas; si no se reconoce ninguna, sale el tic de siempre. Así el niño ve sus tareas de un
 * vistazo, sin tener que leer cada una.
 */
final class IconoTarea {

    /** Dibujo, color del dibujo y color del fondo. */
    static final class Icono {
        final int dibujo;
        final int color;
        final int fondo;

        Icono(int dibujo, int color, int fondo) {
            this.dibujo = dibujo;
            this.color = color;
            this.fondo = fondo;
        }
    }

    private static final Object[][] REGLAS = {
            {R.drawable.ic_tarea_cama, "AZUL", new String[]{"cama", "dormir", "sabanas"}},
            {R.drawable.ic_tarea_mascota, "NARANJA", new String[]{"perro", "gato", "mascota", "pez", "peces",
                    "pajaro", "tortuga", "hamster", "conejo"}},
            {R.drawable.ic_tarea_mesa, "VERDE", new String[]{"mesa", "comida", "cena", "desayuno", "merienda",
                    "cocina", "cocinar"}},
            {R.drawable.ic_tarea_agua, "AZUL", new String[]{"plato", "fregar", "friega", "lavaplatos",
                    "lavavajillas", "ducha", "dientes", "bano", "limpiar", "limpia", "coche"}},
            {R.drawable.ic_tarea_basura, "VERDE", new String[]{"basura", "reciclar", "reciclaje"}},
            {R.drawable.ic_tarea_planta, "VERDE", new String[]{"regar", "riega", "planta", "flores", "jardin",
                    "huerto"}},
            {R.drawable.ic_tarea_ropa, "NARANJA", new String[]{"ropa", "tender", "doblar", "lavadora",
                    "calcetines", "vestir", "armario"}},
            {R.drawable.ic_diccionario, "MORADO", new String[]{"deberes", "estudiar", "estudia", "leer",
                    "lectura", "libro", "cole", "examen", "repasar"}},
            {R.drawable.ic_nav_tienda, "NARANJA", new String[]{"compra", "comprar", "supermercado", "recado"}},
            {R.drawable.ic_tarea_ordenar, "MORADO", new String[]{"ordenar", "ordena", "recoger", "recoge",
                    "juguetes", "cuarto", "habitacion", "mochila"}},
    };

    private IconoTarea() {
    }

    /** El de una tarea; las de ver un vídeo llevan siempre el del vídeo. */
    static Icono de(String titulo, boolean esVideo) {
        if (esVideo) {
            return conColor(R.drawable.ic_video, "NARANJA");
        }
        String texto = " " + GlosarioActivity.normalizar(titulo == null ? "" : titulo).replaceAll("[^a-z0-9]+", " ") + " ";
        for (Object[] regla : REGLAS) {
            for (String palabra : (String[]) regla[2]) {
                // Que empiece una palabra («platos» vale para «plato», pero «mesa» no salta en «remesa»).
                if (texto.contains(" " + palabra)) {
                    return conColor((int) regla[0], (String) regla[1]);
                }
            }
        }
        return conColor(R.drawable.ic_nav_tareas, "AZUL");
    }

    private static Icono conColor(int dibujo, String color) {
        switch (color) {
            case "VERDE": return new Icono(dibujo, R.color.area_pg, R.color.area_pg_claro);
            case "NARANJA": return new Icono(dibujo, R.color.area_rr, R.color.area_rr_claro);
            case "MORADO": return new Icono(dibujo, R.color.area_pf, R.color.area_pf_claro);
            default: return new Icono(dibujo, R.color.area_dt, R.color.area_dt_claro);
        }
    }
}
