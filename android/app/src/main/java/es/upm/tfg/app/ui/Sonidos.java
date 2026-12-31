package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.SharedPreferences;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.SoundPool;
import android.os.Handler;
import android.os.Looper;

import es.upm.tfg.app.R;

/**
 * Los sonidos de la app (res/raw, hechos con herramientas/sonidos.py): madera y marimba para lo que
 * se toca, bellotas que caen cuando se mueve dinero, un arpegio para los logros, un aplauso corto al
 * marcar una tarea como hecha y, para las
 * felicitaciones y los momentos grandes, una fiesta: cañón de confeti, papelitos cayendo, fanfarria,
 * aplausos y silbidos. Solo suenan con el timbre en modo normal (nunca en silencio
 * ni en vibración) y si no se han quitado en el menú ⋮ («Sonidos»). Se cargan una vez al abrir la app
 * con un {@link SoundPool}, que es lo que recomienda Android para sonidos cortos que se repiten.
 */
public final class Sonidos {

    static final int TOQUE = 0;
    static final int POP = 1;
    static final int BELLOTA = 2;
    static final int LOGRO = 3;
    static final int APLAUSO = 4;
    static final int APLAUSITO = 5;
    static final int MORDISCO = 6;

    private static final int[] ARCHIVOS = {R.raw.toque, R.raw.pop, R.raw.bellota, R.raw.logro, R.raw.aplauso,
            R.raw.aplausito, R.raw.mordisco};
    private static final float[] VOLUMEN = {0.5f, 0.6f, 0.7f, 0.8f, 1f, 0.85f, 0.6f};
    /** Como mucho estas bellotas suenan seguidas, para no hacer ruido con una compra grande. */
    private static final int MAXIMO_BELLOTAS = 6;
    private static final String PREFERENCIAS = "ajustes";
    private static final String CLAVE = "sonidos";

    private static SoundPool pool;
    private static final int[] ids = new int[ARCHIVOS.length];
    private static final Handler hilo = new Handler(Looper.getMainLooper());

    private Sonidos() {
    }

    /** Desde TfgApp, una sola vez: carga los sonidos en memoria (pesan unos 240 KB). */
    public static void cargar(Context c) {
        if (pool != null) {
            return;
        }
        pool = new SoundPool.Builder().setMaxStreams(6).setAudioAttributes(new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build()).build();
        for (int i = 0; i < ARCHIVOS.length; i++) {
            ids[i] = pool.load(c.getApplicationContext(), ARCHIVOS[i], 1);
        }
    }

    static boolean activados(Context c) {
        return c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).getBoolean(CLAVE, true);
    }

    static void activar(Context c, boolean si) {
        SharedPreferences.Editor e = c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE).edit();
        e.putBoolean(CLAVE, si).apply();
    }

    /** Si ahora mismo puede sonar: sonidos activados y el móvil ni en silencio ni en vibración. */
    static boolean puede(Context c) {
        if (pool == null || !activados(c)) {
            return false;
        }
        AudioManager audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        return audio != null && audio.getRingerMode() == AudioManager.RINGER_MODE_NORMAL;
    }

    static void tocar(Context c, int sonido) {
        tocar(c, sonido, 1f);
    }

    /** {@code tono} 1 = normal; algo más (1,1) o menos (0,9) para que dos seguidos no suenen iguales. */
    static void tocar(Context c, int sonido, float tono) {
        if (puede(c)) {
            float v = VOLUMEN[sonido];
            pool.play(ids[sonido], v, v, 1, 0, tono);
        }
    }

    /** Unas bellotas que caen una tras otra (una por bellota, hasta seis), cada una con un tono algo distinto. */
    static void bellotas(Context c, long cuantas) {
        if (!puede(c)) {
            return;
        }
        int n = (int) Math.max(1, Math.min(MAXIMO_BELLOTAS, cuantas));
        Context app = c.getApplicationContext();
        for (int i = 0; i < n; i++) {
            float tono = 0.92f + (i % 3) * 0.06f;
            hilo.postDelayed(() -> tocar(app, BELLOTA, tono), i * 90L);
        }
    }
}
