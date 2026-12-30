package es.upm.tfg.app.ui;

import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.os.Handler;
import android.os.Looper;
import android.util.LruCache;
import android.widget.ImageView;

import java.io.IOException;
import java.util.regex.Pattern;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import okhttp3.ResponseBody;

/**
 * Portadas de los vídeos de YouTube (la imagen fija que publica YouTube para cada vídeo, 320×180).
 * Solo se pide la imagen, sin cookies ni el reproductor; quedan en memoria mientras dura la app.
 * Si no hay red, se queda el dibujo de «play» que la vista tiene de fondo.
 */
final class Miniaturas {

    private static final Pattern ID = Pattern.compile("[A-Za-z0-9_-]{6,20}");
    private static final OkHttpClient CLIENTE = new OkHttpClient();
    private static final Handler PRINCIPAL = new Handler(Looper.getMainLooper());
    /** Unas 60 portadas (cada una ~230 kB en memoria). */
    private static final LruCache<String, Bitmap> CACHE = new LruCache<>(14 * 1024 * 1024) {
        @Override
        protected int sizeOf(String clave, Bitmap b) {
            return b.getByteCount();
        }
    };

    private Miniaturas() {
    }

    static String url(String youtubeId) {
        return "https://i.ytimg.com/vi/" + youtubeId + "/mqdefault.jpg";
    }

    /** Pone la portada en la vista; si la fila se recicla antes de que llegue, no la pisa. */
    static void poner(ImageView vista, String youtubeId) {
        vista.setTag(youtubeId);
        vista.setImageDrawable(null);
        if (youtubeId == null || !ID.matcher(youtubeId).matches()) {
            return;
        }
        Bitmap enCache = CACHE.get(youtubeId);
        if (enCache != null) {
            vista.setImageBitmap(enCache);
            return;
        }
        CLIENTE.newCall(new Request.Builder().url(url(youtubeId)).build()).enqueue(new Callback() {
            @Override
            public void onFailure(Call llamada, IOException e) {
                // Sin red: se queda el dibujo de fondo.
            }

            @Override
            public void onResponse(Call llamada, Response respuesta) {
                try (ResponseBody cuerpo = respuesta.body()) {
                    if (!respuesta.isSuccessful() || cuerpo == null) {
                        return;
                    }
                    Bitmap b = BitmapFactory.decodeStream(cuerpo.byteStream());
                    if (b == null) {
                        return;
                    }
                    CACHE.put(youtubeId, b);
                    PRINCIPAL.post(() -> {
                        if (youtubeId.equals(vista.getTag())) {
                            vista.setImageBitmap(b);
                        }
                    });
                }
            }
        });
    }
}
