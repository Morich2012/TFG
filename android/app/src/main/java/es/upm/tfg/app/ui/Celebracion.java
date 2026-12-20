package es.upm.tfg.app.ui;

import android.animation.ValueAnimator;
import android.app.Activity;
import android.app.Dialog;
import android.content.Context;
import android.media.AudioAttributes;
import android.media.AudioManager;
import android.media.MediaPlayer;
import android.view.View;
import android.view.ViewGroup;
import android.view.animation.OvershootInterpolator;

import androidx.appcompat.app.AppCompatDialog;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Collections;
import java.util.List;
import java.util.function.Consumer;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.datos.ClienteApi;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.datos.ErrorApi;
import es.upm.tfg.app.datos.Momentos;
import es.upm.tfg.app.datos.Novedades;
import es.upm.tfg.app.databinding.PantallaCelebracionBinding;

/**
 * Celebración a pantalla completa para los momentos grandes (hucha llena, nueva etapa): confeti de
 * fondo, la ardilla, sus números, lo que ha aprendido, los puntos ganados y lo que se desbloquea, con
 * un «tachán» corto si el móvil no está en silencio o en vibración. Los momentos pequeños usan
 * {@link Confeti#lanzar} y el diálogo de novedades.
 */
final class Celebracion {

    /** Lo que se enseña; los campos null no salen. */
    static final class Datos {
        int ardilla;
        String titulo;
        String subtitulo;
        String numeros;
        String leccion;
        String desbloqueos;
        int puntos;
    }

    /** Dónde guarda el Inicio la foto del progreso de cada hijo (ver {@link Novedades}). */
    static final String PREFERENCIAS = "progreso";

    private Celebracion() {
    }

    static String claveFoto(long familiaId, long miembroId) {
        return "foto-" + familiaId + "-" + miembroId;
    }

    /** Apunta que esta hucha ya se ha celebrado, para que el Inicio no lo repita. */
    static void apuntarHuchaLlena(Context c, long familiaId, long miembroId, long huchaId) {
        android.content.SharedPreferences p = c.getSharedPreferences(PREFERENCIAS, Context.MODE_PRIVATE);
        String clave = claveFoto(familiaId, miembroId);
        p.edit().putString(clave, Novedades.Foto.conHuchaLlena(p.getString(clave, null), String.valueOf(huchaId)))
                .apply();
    }

    /**
     * «¡Hucha llena!» con sus números: pide los movimientos de la hucha para contar cuántas semanas
     * ha tardado. Si fallan, se celebra igual, sin números.
     */
    static void huchaLlena(Activity a, long familiaId, Dto.Cuenta h, int ardilla, int puntos, Runnable alCerrar) {
        movimientos(a, familiaId, h.id, movimientos -> {
            if (a.isFinishing() || a.isDestroyed()) {
                return;
            }
            Datos d = new Datos();
            d.ardilla = ardilla;
            d.titulo = a.getString(R.string.hucha_llena_titulo);
            long meta = h.meta == null ? h.saldo : h.meta;
            d.subtitulo = a.getString(R.string.hucha_llena_subtitulo, Textos.monedas(a, meta), h.nombre);
            int semanas = Momentos.semanasTardadas(movimientos, LocalDate.now(), ZoneId.systemDefault());
            if (semanas > 0) {
                d.numeros = a.getString(R.string.hucha_llena_numeros,
                        a.getResources().getQuantityString(R.plurals.semanas, semanas, semanas),
                        Textos.monedas(a, Math.max(1, Math.round((double) meta / semanas))));
            }
            d.leccion = a.getString(R.string.hucha_llena_leccion);
            d.puntos = puntos;
            mostrar(a, d, alCerrar);
        });
    }

    private static void movimientos(Activity a, long familiaId, long huchaId, Consumer<List<Dto.Movimiento>> listo) {
        ClienteApi cliente = ((TfgApp) a.getApplication()).cliente();
        cliente.enviar(cliente.api().listarMovimientos(familiaId, huchaId, null, 100),
                new ClienteApi.Resultado<Dto.PaginaMovimientos>() {
                    @Override
                    public void ok(Dto.PaginaMovimientos pagina) {
                        listo.accept(pagina.contenido == null ? Collections.emptyList() : pagina.contenido);
                    }

                    @Override
                    public void error(ErrorApi e) {
                        listo.accept(Collections.emptyList());
                    }
                });
    }

    static Dialog mostrar(Activity a, Datos d, Runnable alCerrar) {
        AppCompatDialog dialogo = new AppCompatDialog(a, R.style.Celebracion);
        PantallaCelebracionBinding b = PantallaCelebracionBinding.inflate(a.getLayoutInflater());
        dialogo.setContentView(b.getRoot());
        dialogo.setTitle(d.titulo); // lo anuncia TalkBack al abrirse
        if (dialogo.getWindow() != null) {
            dialogo.getWindow().setLayout(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT);
        }
        Bordes.respetarBarras(b.getRoot());
        b.ardilla.setImageResource(d.ardilla);
        b.titulo.setText(d.titulo);
        b.subtitulo.setText(d.subtitulo);
        poner(b.numeros, d.numeros);
        poner(b.leccion, d.leccion);
        poner(b.desbloqueos, d.desbloqueos);
        poner(b.puntos, d.puntos > 0 ? a.getResources().getQuantityString(R.plurals.puntos_ganados, d.puntos, d.puntos) : null);
        b.genial.setOnClickListener(v -> dialogo.dismiss());
        dialogo.setOnDismissListener(x -> alCerrar.run());
        dialogo.show();
        if (ValueAnimator.areAnimatorsEnabled()) {
            b.ardilla.setScaleX(0.3f);
            b.ardilla.setScaleY(0.3f);
            b.ardilla.animate().scaleX(1).scaleY(1).setDuration(600)
                    .setInterpolator(new OvershootInterpolator(2.5f)).start();
        }
        sonar(a);
        return dialogo;
    }

    private static void poner(android.widget.TextView t, String texto) {
        t.setVisibility(texto == null ? View.GONE : View.VISIBLE);
        t.setText(texto);
    }

    /** Un «tachán» corto, solo con el timbre en modo normal (respeta el silencio y la vibración). */
    private static void sonar(Context c) {
        AudioManager audio = (AudioManager) c.getSystemService(Context.AUDIO_SERVICE);
        if (audio == null || audio.getRingerMode() != AudioManager.RINGER_MODE_NORMAL) {
            return;
        }
        AudioAttributes atributos = new AudioAttributes.Builder()
                .setUsage(AudioAttributes.USAGE_ASSISTANCE_SONIFICATION)
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .build();
        MediaPlayer reproductor = MediaPlayer.create(c, R.raw.tachan, atributos, audio.generateAudioSessionId());
        if (reproductor != null) {
            reproductor.setOnCompletionListener(MediaPlayer::release);
            reproductor.start();
        }
    }
}
