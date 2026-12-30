package es.upm.tfg.app.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.pm.ActivityInfo;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.View;
import android.view.ViewGroup;
import android.webkit.JavascriptInterface;
import android.webkit.WebChromeClient;
import android.webkit.WebSettings;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.activity.OnBackPressedCallback;
import androidx.core.content.ContextCompat;
import androidx.core.view.WindowCompat;
import androidx.core.view.WindowInsetsCompat;
import androidx.core.view.WindowInsetsControllerCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityVideoBinding;

/**
 * Un vídeo de Aprende dentro de la app, con youtube-nocookie (sin cookies de seguimiento) y sin
 * vídeos recomendados al terminar, para que el niño no acabe en otro sitio de YouTube. Debajo, su
 * pregunta: si la acierta gana puntos y se entregan solas sus tareas de ver ese vídeo. El adulto lo
 * ve sin responder, para revisarlo.
 *
 * <p>La pregunta sale sola al acabar el vídeo: el reproductor avisa con los mensajes de la API de
 * iframes de YouTube ({@code enablejsapi=1}, sin cargar su script, que vendría de youtube.com). Si el
 * reproductor no responde en unos segundos, sale «Ya lo he visto» para no dejar al niño atascado.
 * Si el vídeo es la llave de una pantalla ({@link Llaves}), al acertar aparece el botón que la abre.
 * Con el botón del reproductor se ve a pantalla completa, en horizontal.
 */
public class VideoActivity extends Pantalla {

    private static final String VIDEO = "video";
    private static final String DESPUES = "despues";
    private static final String DESPUES_NOMBRE = "despuesNombre";
    /** Si el reproductor no ha dicho nada en este tiempo, se ofrece «Ya lo he visto». */
    private static final long SIN_REPRODUCTOR_MS = 10_000;
    /** Origen de la página del reproductor: YouTube pide un Referer para dejar incrustar. */
    private static final String ORIGEN = "https://hucha-familiar.duckdns.org/";

    private ActivityVideoBinding vista;
    private AprendeViewModel modelo;
    private long videoId;
    private boolean cargado;
    private boolean reproductorListo;
    private boolean preguntaVista;
    private final Handler hilo = new Handler(Looper.getMainLooper());
    private Runnable alAcabar = () -> { };

    static void abrir(Context c, long videoId) {
        c.startActivity(new Intent(c, VideoActivity.class).putExtra(VIDEO, videoId));
    }

    /** El vídeo como llave: al pasarlo, ofrece abrir {@code pantalla} (que se llama {@code nombre}). */
    static void abrirLlave(Context c, long videoId, Class<?> pantalla, String nombre) {
        c.startActivity(new Intent(c, VideoActivity.class).putExtra(VIDEO, videoId)
                .putExtra(DESPUES, pantalla.getName()).putExtra(DESPUES_NOMBRE, nombre));
    }

    /** Lo que el reproductor le cuenta a la app; solo enseña la pregunta, así que no hay nada que proteger. */
    private final class Puente {
        @JavascriptInterface
        public void listo() {
            hilo.post(() -> reproductorListo = true);
        }

        @JavascriptInterface
        public void terminado() {
            hilo.post(() -> alAcabar.run());
        }
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        if (Navegacion.app(this).almacen().sesion() == null) {
            Navegacion.volverAlInicio(this, false);
            return;
        }
        videoId = getIntent().getLongExtra(VIDEO, -1);
        vista = ActivityVideoBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        setTitle(R.string.titulo_aprende);
        // 16:9 con el ancho de la pantalla.
        int ancho = getResources().getDisplayMetrics().widthPixels;
        vista.reproductor.getLayoutParams().height = ancho * 9 / 16;

        modelo = new ViewModelProvider(this).get(AprendeViewModel.class);
        modelo.estado().observe(this, e -> {
            vista.error.setVisibility(e.error == null ? View.GONE : View.VISIBLE);
            vista.error.setText(e.error == null ? null : e.error.getMessage());
            Dto.Video v = e.video(videoId);
            if (v != null && !cargado) {
                cargado = true;
                pintar(v);
            }
        });
        modelo.aviso().observe(this, a -> {
            var error = a.tomar();
            if (error != null) {
                Toast.makeText(this, error.getMessage(), Toast.LENGTH_LONG).show();
            }
        });
        if (estado == null) {
            modelo.cargar();
        }
    }

    /**
     * El botón de pantalla completa del reproductor: el vídeo pasa a ocupar toda la pantalla, en
     * horizontal y sin barras; «atrás» o el mismo botón lo devuelven a su sitio.
     */
    private final class PantallaCompleta extends WebChromeClient {
        private View grande;
        private CustomViewCallback alSalir;
        private final OnBackPressedCallback atras = new OnBackPressedCallback(false) {
            @Override
            public void handleOnBackPressed() {
                onHideCustomView();
            }
        };

        PantallaCompleta() {
            getOnBackPressedDispatcher().addCallback(VideoActivity.this, atras);
        }

        @Override
        public void onShowCustomView(View vistaVideo, CustomViewCallback callback) {
            if (grande != null) {
                callback.onCustomViewHidden();
                return;
            }
            grande = vistaVideo;
            alSalir = callback;
            grande.setBackgroundColor(android.graphics.Color.BLACK);
            ((ViewGroup) getWindow().getDecorView()).addView(grande, new ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
            WindowInsetsControllerCompat barras = WindowCompat.getInsetsController(getWindow(), grande);
            barras.setSystemBarsBehavior(WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE);
            barras.hide(WindowInsetsCompat.Type.systemBars());
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE);
            atras.setEnabled(true);
        }

        @Override
        public void onHideCustomView() {
            if (grande == null) {
                return;
            }
            ((ViewGroup) getWindow().getDecorView()).removeView(grande);
            WindowCompat.getInsetsController(getWindow(), getWindow().getDecorView())
                    .show(WindowInsetsCompat.Type.systemBars());
            setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED);
            grande = null;
            atras.setEnabled(false);
            if (alSalir != null) {
                alSalir.onCustomViewHidden();
                alSalir = null;
            }
        }
    }

    @SuppressLint("SetJavaScriptEnabled") // el reproductor de YouTube lo necesita; solo carga youtube-nocookie
    private void pintar(Dto.Video v) {
        WebSettings ajustes = vista.reproductor.getSettings();
        ajustes.setJavaScriptEnabled(true);
        ajustes.setDomStorageEnabled(true);
        vista.reproductor.addJavascriptInterface(new Puente(), "App");
        vista.reproductor.setWebChromeClient(new PantallaCompleta());
        // Se escucha al reproductor con el protocolo de mensajes de la API de iframes: «listening»
        // pide los eventos; estado 0 = el vídeo ha terminado.
        String origen = ORIGEN.substring(0, ORIGEN.length() - 1);
        String html = "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width\">"
                + "<style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>"
                + "</head><body><iframe id=\"f\" src=\"https://www.youtube-nocookie.com/embed/" + v.youtubeId
                + "?rel=0&playsinline=1&modestbranding=1&enablejsapi=1&origin=" + origen
                + "\" allow=\"autoplay; encrypted-media; fullscreen\" allowfullscreen></iframe><script>"
                + "var f=document.getElementById('f'),fin=false;"
                + "function oir(){f.contentWindow.postMessage(JSON.stringify({event:'listening',id:1,channel:'widget'}),'*');}"
                + "f.addEventListener('load',function(){oir();setTimeout(oir,1500);});"
                + "window.addEventListener('message',function(e){var d;try{d=JSON.parse(e.data);}catch(x){return;}"
                + "if(!d||!d.event)return;App.listo();"
                + "var s=d.event==='onStateChange'?d.info:(d.info&&d.info.playerState);"
                + "if(s===0&&!fin){fin=true;App.terminado();}});"
                + "</script></body></html>";
        vista.reproductor.loadDataWithBaseURL(ORIGEN, html, "text/html", "utf-8", null);
        vista.titulo.setText(v.titulo);
        vista.canal.setText(v.canal == null ? getString(R.string.video_de_familia)
                : getString(R.string.video_canal, v.canal));
        String despues = getIntent().getStringExtra(DESPUES_NOMBRE);
        if (despues != null && !modelo.adulto) {
            vista.llave.setVisibility(View.VISIBLE);
            vista.llave.setText(getString(v.pregunta == null ? R.string.video_llave_sin_pregunta : R.string.video_llave,
                    despues));
        }
        if (modelo.adulto) {
            if (v.pregunta != null) {
                vista.tarjetaPregunta.setVisibility(View.VISIBLE);
                vista.pregunta.setText(getString(R.string.video_pregunta_adulto, v.pregunta.enunciado,
                        String.join(" · ", v.pregunta.respuestas)));
            }
            return;
        }
        if (v.pregunta == null) {
            Runnable visto = () -> modelo.ver(v, null, r -> {
                vista.visto.setEnabled(false);
                terminar(r);
            });
            vista.visto.setVisibility(View.VISIBLE);
            vista.visto.setOnClickListener(b -> visto.run());
            alAcabar = () -> {
                if (vista.visto.isEnabled()) {
                    visto.run();
                }
            };
            return;
        }
        modelo.ver(v, null, null); // queda apuntado que lo ha visto
        if (v.acertado) {
            ensenarPregunta();
        } else {
            // La pregunta, al acabar el vídeo; si el reproductor no habla, «Ya lo he visto» la enseña.
            vista.espera.setVisibility(View.VISIBLE);
            alAcabar = this::ensenarPregunta;
            vista.visto.setOnClickListener(b -> ensenarPregunta());
            hilo.postDelayed(() -> {
                if (!reproductorListo && !preguntaVista) {
                    vista.visto.setVisibility(View.VISIBLE);
                }
            }, SIN_REPRODUCTOR_MS);
        }
        vista.pregunta.setText(getString(R.string.video_pregunta, v.pregunta.enunciado));
        List<MaterialButton> botones = new ArrayList<>();
        for (String r : v.pregunta.respuestas) {
            MaterialButton b = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(r);
            b.setAllCaps(false);
            b.setTextColor(ContextCompat.getColor(this, R.color.tinta));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
            b.setOnClickListener(x -> {
                for (MaterialButton o : botones) {
                    o.setEnabled(false);
                }
                modelo.ver(v, r, res -> responder(b, res, botones));
            });
            botones.add(b);
            vista.respuestas.addView(b, lp);
        }
        if (v.acertado) {
            vista.resultado.setVisibility(View.VISIBLE);
            vista.resultado.setText(R.string.video_ya_acertado);
        }
    }

    /** Enseña la pregunta (al acabar el vídeo) con una pequeña entrada, y baja hasta ella. */
    private void ensenarPregunta() {
        if (preguntaVista) {
            return;
        }
        preguntaVista = true;
        vista.espera.setVisibility(View.GONE);
        vista.visto.setVisibility(View.GONE);
        vista.tarjetaPregunta.setVisibility(View.VISIBLE);
        if (android.animation.ValueAnimator.areAnimatorsEnabled()) {
            vista.tarjetaPregunta.setAlpha(0f);
            vista.tarjetaPregunta.setTranslationY(40 * getResources().getDisplayMetrics().density);
            vista.tarjetaPregunta.animate().alpha(1f).translationY(0f).setDuration(350).start();
        }
        vista.tarjetaPregunta.post(() -> vista.desliza.smoothScrollTo(0, vista.tarjetaPregunta.getTop()));
        vista.tarjetaPregunta.announceForAccessibility(vista.pregunta.getText());
    }

    private void responder(MaterialButton elegido, Dto.Visualizacion r, List<MaterialButton> botones) {
        vista.resultado.setVisibility(View.VISIBLE);
        if (!r.acertada) {
            for (MaterialButton o : botones) {
                o.setEnabled(o != elegido && (o.getPaintFlags() & Paint.STRIKE_THRU_TEXT_FLAG) == 0);
            }
            elegido.setAlpha(0.5f);
            elegido.setPaintFlags(elegido.getPaintFlags() | Paint.STRIKE_THRU_TEXT_FLAG);
            elegido.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.aviso)));
            vista.resultado.setTextColor(ContextCompat.getColor(this, R.color.aviso));
            vista.resultado.setText(R.string.leccion_mal);
            return;
        }
        int verde = ContextCompat.getColor(this, R.color.bien);
        elegido.setEnabled(true);
        elegido.setClickable(false);
        elegido.setStrokeColor(ColorStateList.valueOf(verde));
        elegido.setStrokeWidth(Math.round(3 * getResources().getDisplayMetrics().density));
        elegido.setTextColor(verde);
        elegido.setIconResource(R.drawable.ic_hecho);
        elegido.setIconTint(ColorStateList.valueOf(verde));
        vista.resultado.setTextColor(ContextCompat.getColor(this, R.color.tinta));
        terminar(r);
    }

    /** Lo que se ha ganado: puntos (si es el primer acierto) y las tareas entregadas solas. */
    private void terminar(Dto.Visualizacion r) {
        vista.resultado.setVisibility(View.VISIBLE);
        StringBuilder t = new StringBuilder(getString(R.string.video_bien));
        if (r.puntos > 0) {
            t.append(' ').append(getResources().getQuantityString(R.plurals.video_puntos, r.puntos, r.puntos));
            Sonidos.tocar(this, Sonidos.LOGRO);
            Confeti.lanzar(this);
        }
        if (r.tareasEntregadas > 0) {
            t.append("\n").append(getResources().getQuantityString(R.plurals.video_tareas, r.tareasEntregadas,
                    r.tareasEntregadas));
        }
        vista.resultado.setText(t);
        abrirDespues();
    }

    /** Si era la llave de una pantalla, ya se puede abrir: un botón grande lo ofrece. */
    private void abrirDespues() {
        String clase = getIntent().getStringExtra(DESPUES);
        String nombre = getIntent().getStringExtra(DESPUES_NOMBRE);
        if (clase == null || nombre == null) {
            return;
        }
        vista.llave.setText(getString(R.string.video_abierto, nombre));
        vista.abrir.setText(getString(R.string.video_abrir, nombre));
        vista.abrir.setVisibility(View.VISIBLE);
        vista.abrir.setOnClickListener(b -> {
            try {
                startActivity(new Intent(this, Class.forName(clase)));
                finish();
            } catch (ClassNotFoundException e) {
                finish();
            }
        });
        vista.abrir.post(() -> vista.desliza.smoothScrollTo(0, vista.abrir.getBottom()));
    }

    @Override
    protected void onDestroy() {
        hilo.removeCallbacksAndMessages(null);
        if (vista != null) {
            vista.reproductor.destroy();
        }
        super.onDestroy();
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
