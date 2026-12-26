package es.upm.tfg.app.ui;

import android.annotation.SuppressLint;
import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.graphics.Paint;
import android.os.Bundle;
import android.view.View;
import android.webkit.WebSettings;
import android.widget.LinearLayout;
import android.widget.Toast;

import androidx.appcompat.app.AppCompatActivity;
import androidx.core.content.ContextCompat;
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
 */
public class VideoActivity extends AppCompatActivity {

    private static final String VIDEO = "video";
    /** Origen de la página del reproductor: YouTube pide un Referer para dejar incrustar. */
    private static final String ORIGEN = "https://hucha-familiar.duckdns.org/";

    private ActivityVideoBinding vista;
    private AprendeViewModel modelo;
    private long videoId;
    private boolean cargado;

    static void abrir(Context c, long videoId) {
        c.startActivity(new Intent(c, VideoActivity.class).putExtra(VIDEO, videoId));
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

    @SuppressLint("SetJavaScriptEnabled") // el reproductor de YouTube lo necesita; solo carga youtube-nocookie
    private void pintar(Dto.Video v) {
        WebSettings ajustes = vista.reproductor.getSettings();
        ajustes.setJavaScriptEnabled(true);
        ajustes.setDomStorageEnabled(true);
        String html = "<!DOCTYPE html><html><head><meta name=\"viewport\" content=\"width=device-width\">"
                + "<style>html,body{margin:0;height:100%;background:#000}iframe{border:0;width:100%;height:100%}</style>"
                + "</head><body><iframe src=\"https://www.youtube-nocookie.com/embed/" + v.youtubeId
                + "?rel=0&playsinline=1&modestbranding=1\" allow=\"autoplay; encrypted-media\"></iframe></body></html>";
        vista.reproductor.loadDataWithBaseURL(ORIGEN, html, "text/html", "utf-8", null);
        vista.titulo.setText(v.titulo);
        vista.canal.setText(v.canal == null ? getString(R.string.video_de_familia)
                : getString(R.string.video_canal, v.canal));
        if (modelo.adulto) {
            if (v.pregunta != null) {
                vista.tarjetaPregunta.setVisibility(View.VISIBLE);
                vista.pregunta.setText(getString(R.string.video_pregunta_adulto, v.pregunta.enunciado,
                        String.join(" · ", v.pregunta.respuestas)));
            }
            return;
        }
        if (v.pregunta == null) {
            vista.visto.setVisibility(View.VISIBLE);
            vista.visto.setOnClickListener(b -> modelo.ver(v, null, r -> {
                vista.visto.setEnabled(false);
                terminar(r);
            }));
            return;
        }
        modelo.ver(v, null, null); // queda apuntado que lo ha visto
        vista.tarjetaPregunta.setVisibility(View.VISIBLE);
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
            Confeti.lanzar(this);
        }
        if (r.tareasEntregadas > 0) {
            t.append("\n").append(getResources().getQuantityString(R.plurals.video_tareas, r.tareasEntregadas,
                    r.tareasEntregadas));
        }
        vista.resultado.setText(t);
    }

    @Override
    protected void onDestroy() {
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
