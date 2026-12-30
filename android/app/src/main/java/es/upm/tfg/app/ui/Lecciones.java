package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.SharedPreferences;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

import es.upm.tfg.app.R;

/**
 * Lecciones de la ardilla: al desbloquearse una mecánica, antes de usarla, la ardilla presenta la
 * palabra nueva con su definición, la explica en unos pasos, pone el vídeo del tema (si hay uno) y
 * hace una pregunta para comprobar que se ha entendido. El contenido está en
 * {@code res/values/lecciones.xml} (no necesita el servidor). Cada lección sale una vez por miembro y
 * móvil; después se puede repasar desde Aprende.
 */
final class Lecciones {

    /**
     * Posiciones dentro de cada {@code string-array}: la palabra, su definición, los pasos y, al final,
     * la pregunta, la correcta, dos incorrectas y la explicación.
     */
    static final int PALABRA = 0;
    static final int DEFINICION = 1;
    static final int PRIMER_PASO = 2;
    /** Lo que va detrás de los pasos: pregunta, tres respuestas y explicación. */
    private static final int COLA = 5;

    static int pasos(String[] leccion) {
        return leccion.length - PRIMER_PASO - COLA;
    }

    static int pregunta(String[] leccion) {
        return leccion.length - COLA;
    }

    static int correcta(String[] leccion) {
        return leccion.length - COLA + 1;
    }

    static int explicacion(String[] leccion) {
        return leccion.length - 1;
    }

    private static final String PREFERENCIAS = "lecciones";

    /** Mecánica → lección, en el orden de las etapas. */
    static final Map<String, Integer> TEXTOS = new LinkedHashMap<>();

    static {
        TEXTOS.put("TAREAS", R.array.leccion_tareas);
        TEXTOS.put("PAGA", R.array.leccion_paga);
        TEXTOS.put("MONEDERO", R.array.leccion_monedero);
        TEXTOS.put("TIENDA", R.array.leccion_tienda);
        TEXTOS.put("HUCHA_META", R.array.leccion_hucha_meta);
        TEXTOS.put("HUCHA_SOLIDARIA", R.array.leccion_hucha_solidaria);
        TEXTOS.put("INTERES_SIMPLE", R.array.leccion_interes_simple);
        TEXTOS.put("HUCHA_BLOQUEADA", R.array.leccion_hucha_bloqueada);
        TEXTOS.put("PRESUPUESTO", R.array.leccion_presupuesto);
        TEXTOS.put("LISTA_DESEOS", R.array.leccion_lista_deseos);
        TEXTOS.put("COMPARAR_PRECIOS", R.array.leccion_comparar_precios);
        TEXTOS.put("OFERTA_DEMANDA", R.array.leccion_oferta_demanda);
        TEXTOS.put("TRANSFERENCIAS", R.array.leccion_transferencias);
        TEXTOS.put("INTERES_COMPUESTO", R.array.leccion_interes_compuesto);
        TEXTOS.put("INFLACION", R.array.leccion_inflacion);
        TEXTOS.put("ADELANTO_PAGA", R.array.leccion_adelanto_paga);
        TEXTOS.put("PRESTAMOS", R.array.leccion_prestamos);
        TEXTOS.put("ESTADO_FAMILIAR", R.array.leccion_estado_familiar);
        TEXTOS.put("SERVICIOS", R.array.leccion_servicios);
        TEXTOS.put("SUSCRIPCIONES", R.array.leccion_suscripciones);
    }

    private Lecciones() {
    }

    static boolean hay(String codigo) {
        return TEXTOS.containsKey(codigo);
    }

    /** Las tres respuestas en un orden al azar; la correcta es la que está en {@link #correcta}. */
    static List<String> respuestas(String[] leccion, Random azar) {
        int c = correcta(leccion);
        List<String> r = new ArrayList<>(Arrays.asList(leccion[c], leccion[c + 1], leccion[c + 2]));
        Collections.shuffle(r, azar);
        return r;
    }

    /** De las mecánicas recién desbloqueadas, las que tienen lección y aún no se han visto. */
    static List<String> pendientes(Context c, String miembro, List<String> desbloqueadas) {
        List<String> r = new ArrayList<>();
        for (String codigo : desbloqueadas) {
            if (hay(codigo) && !vista(c, miembro, codigo)) {
                r.add(codigo);
            }
        }
        return r;
    }

    static boolean vista(Context c, String miembro, String codigo) {
        return preferencias(c).getBoolean(miembro + "-" + codigo, false);
    }

    static void marcarVista(Context c, String miembro, String codigo) {
        preferencias(c).edit().putBoolean(miembro + "-" + codigo, true).apply();
    }

    private static SharedPreferences preferencias(Context c) {
        return c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
    }
}
