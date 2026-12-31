package es.upm.tfg.app.ui;

import android.content.Context;
import android.content.Intent;
import android.content.res.ColorStateList;
import android.os.Bundle;
import android.view.View;
import android.widget.LinearLayout;

import androidx.core.content.ContextCompat;
import androidx.lifecycle.ViewModelProvider;

import com.google.android.material.button.MaterialButton;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

import es.upm.tfg.app.R;
import es.upm.tfg.app.datos.AlmacenTokens.SesionGuardada;
import es.upm.tfg.app.datos.Dto;
import es.upm.tfg.app.databinding.ActivityLeccionBinding;

/**
 * Lección de la ardilla sobre una o varias mecánicas recién desbloqueadas (o una que se repasa desde
 * Aprende): la palabra nueva con su definición, unos pasos que la explican, el vídeo curado del tema
 * (dentro de la app y con su propia pregunta; se puede saltar) y una pregunta rápida. Si se falla, se
 * puede volver a intentar; al acertar sale la explicación. Los textos no necesitan el servidor: si no
 * hay conexión, la lección sale entera sin el paso del vídeo.
 */
public class LeccionActivity extends Pantalla {

    private static final String CODIGOS = "codigos";
    private static final String NOMBRES = "nombres";

    private ActivityLeccionBinding vista;
    private String[] codigos;
    private String[] nombres;
    private String miembro;
    private final Random azar = new Random();
    private int leccion;
    private int paso;
    private String[] textos;
    private AprendeViewModel videos;
    /** El vídeo del paso del vídeo, si se ha abierto: al volver de verlo se pasa a la pregunta. */
    private boolean viendoVideo;

    static void abrir(Context c, List<String> codigos, List<String> nombres) {
        c.startActivity(new Intent(c, LeccionActivity.class)
                .putExtra(CODIGOS, codigos.toArray(new String[0]))
                .putExtra(NOMBRES, nombres.toArray(new String[0])));
    }

    @Override
    protected void onCreate(Bundle estado) {
        super.onCreate(estado);
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        codigos = getIntent().getStringArrayExtra(CODIGOS);
        nombres = getIntent().getStringArrayExtra(NOMBRES);
        if (sesion == null || codigos == null || codigos.length == 0) {
            finish();
            return;
        }
        miembro = sesion.familiaId + "-" + sesion.miembroId;
        vista = ActivityLeccionBinding.inflate(getLayoutInflater());
        setContentView(vista.getRoot());
        Bordes.respetarBarras(vista.raiz);
        setSupportActionBar(vista.barra);
        getSupportActionBar().setDisplayHomeAsUpEnabled(true);
        vista.ardilla.setImageResource(Ardilla.dibujo());
        videos = new ViewModelProvider(this).get(AprendeViewModel.class);
        if (estado != null) {
            leccion = estado.getInt("leccion");
            paso = estado.getInt("paso");
            viendoVideo = estado.getBoolean("viendoVideo");
        } else {
            videos.cargar();
        }
        empezar(leccion, paso);
    }

    @Override
    protected void onResume() {
        super.onResume();
        if (viendoVideo) {
            viendoVideo = false;
            ir(pasoPregunta());
        }
    }

    @Override
    protected void onSaveInstanceState(Bundle estado) {
        super.onSaveInstanceState(estado);
        estado.putInt("leccion", leccion);
        estado.putInt("paso", paso);
        estado.putBoolean("viendoVideo", viendoVideo);
    }

    /** Paso 0: la palabra; después, los de la explicación; luego el vídeo (si hay) y la pregunta. */
    private int pasoVideo() {
        return 1 + Lecciones.pasos(textos);
    }

    private int pasoPregunta() {
        return pasoVideo() + (video() == null ? 0 : 1);
    }

    /** El vídeo de esta mecánica para la lección: el recomendado o, si no, el primero visible. */
    private Dto.Video video() {
        AprendeViewModel.Estado e = videos.estado().getValue();
        Dto.Video elegido = null;
        for (Dto.Video v : e == null ? java.util.Collections.<Dto.Video>emptyList() : e.videos) {
            if (codigos[leccion].equals(v.mecanica) && !v.oculto && (elegido == null || v.recomendado && !elegido.recomendado)) {
                elegido = v;
            }
        }
        return elegido;
    }

    private void empezar(int i, int p) {
        if (i >= codigos.length) {
            finish();
            return;
        }
        leccion = i;
        textos = getResources().getStringArray(Lecciones.TEXTOS.get(codigos[i]));
        // Se da por vista al abrirla: si sale con «atrás», no vuelve a insistir (se repasa en Aprende).
        Lecciones.marcarVista(this, miembro, codigos[i]);
        setTitle(getString(R.string.leccion_titulo, nombres[i]));
        ir(p);
    }

    private void ir(int p) {
        paso = Math.min(p, pasoPregunta());
        int total = pasoPregunta() + 1;
        vista.avance.setProgressCompat(100 * (leccion * total + paso + 1) / (codigos.length * total), true);
        vista.resultado.setVisibility(View.GONE);
        vista.respuestas.removeAllViews();
        vista.contador.setText(getString(R.string.guia_paso, paso + 1, total));
        vista.etiqueta.setVisibility(View.GONE);
        if (paso == pasoPregunta()) {
            preguntar();
            return;
        }
        vista.respuestas.setVisibility(View.GONE);
        vista.secundario.setVisibility(View.VISIBLE);
        vista.siguiente.setVisibility(View.VISIBLE);
        vista.siguiente.setIcon(null);
        if (paso == 0) {
            etiqueta(R.string.leccion_palabra, R.drawable.ic_diccionario);
            vista.texto.setText(getString(R.string.leccion_definicion, Ayuda.mayuscula(textos[Lecciones.PALABRA]),
                    textos[Lecciones.DEFINICION]));
        } else if (paso < pasoVideo()) {
            vista.texto.setText(textos[Lecciones.PRIMER_PASO + paso - 1]);
        } else {
            Dto.Video v = video();
            etiqueta(R.string.leccion_video_etiqueta, R.drawable.ic_video);
            vista.texto.setText(v.canal == null || v.canal.isEmpty()
                    ? getString(R.string.leccion_video_texto_sin_canal, v.titulo)
                    : getString(R.string.leccion_video_texto, v.titulo, v.canal));
            vista.secundario.setText(R.string.leccion_saltar_video);
            vista.secundario.setOnClickListener(x -> ir(pasoPregunta()));
            vista.siguiente.setText(R.string.leccion_ver_video);
            vista.siguiente.setIconResource(R.drawable.ic_video);
            vista.siguiente.setOnClickListener(x -> {
                viendoVideo = true;
                VideoActivity.abrir(this, v.id);
            });
            return;
        }
        vista.secundario.setText(R.string.leccion_saltar);
        vista.secundario.setOnClickListener(v -> empezar(leccion + 1, 0));
        vista.siguiente.setText(R.string.guia_siguiente);
        vista.siguiente.setOnClickListener(v -> ir(paso + 1));
        Ayuda.marcar(vista.texto, vista.texto.getText());
    }

    private void etiqueta(int texto, int icono) {
        vista.etiqueta.setVisibility(View.VISIBLE);
        vista.etiqueta.setText(texto);
        vista.etiqueta.setCompoundDrawablesRelativeWithIntrinsicBounds(icono, 0, 0, 0);
        androidx.core.widget.TextViewCompat.setCompoundDrawableTintList(vista.etiqueta,
                ColorStateList.valueOf(ContextCompat.getColor(this, R.color.acento)));
    }

    private void preguntar() {
        vista.texto.setText(getString(R.string.leccion_pregunta, textos[Lecciones.pregunta(textos)]));
        vista.secundario.setVisibility(View.GONE);
        vista.siguiente.setVisibility(View.GONE);
        vista.respuestas.setVisibility(View.VISIBLE);
        List<MaterialButton> botones = new ArrayList<>();
        for (String r : Lecciones.respuestas(textos, azar)) {
            MaterialButton b = new MaterialButton(this, null,
                    com.google.android.material.R.attr.materialButtonOutlinedStyle);
            b.setText(r);
            b.setAllCaps(false);
            b.setTextColor(ContextCompat.getColor(this, R.color.tinta));
            LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                    LinearLayout.LayoutParams.MATCH_PARENT, LinearLayout.LayoutParams.WRAP_CONTENT);
            lp.topMargin = Math.round(8 * getResources().getDisplayMetrics().density);
            b.setOnClickListener(v -> responder(b, r.equals(textos[Lecciones.correcta(textos)]), botones));
            botones.add(b);
            vista.respuestas.addView(b, lp);
        }
    }

    private void responder(MaterialButton elegido, boolean bien, List<MaterialButton> botones) {
        vista.resultado.setVisibility(View.VISIBLE);
        if (!bien) {
            // La fallada se tacha y se apaga, para que se vea que ya se ha probado.
            elegido.setEnabled(false);
            elegido.setAlpha(0.5f);
            elegido.setPaintFlags(elegido.getPaintFlags() | android.graphics.Paint.STRIKE_THRU_TEXT_FLAG);
            elegido.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.aviso)));
            vista.resultado.setTextColor(ContextCompat.getColor(this, R.color.aviso));
            vista.resultado.setText(R.string.leccion_mal);
            return;
        }
        for (MaterialButton b : botones) {
            b.setEnabled(false);
        }
        elegido.setEnabled(true);
        elegido.setClickable(false);
        elegido.setStrokeColor(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bien)));
        elegido.setStrokeWidth(Math.round(3 * getResources().getDisplayMetrics().density));
        elegido.setTextColor(ContextCompat.getColor(this, R.color.bien));
        elegido.setIconResource(R.drawable.ic_hecho);
        elegido.setIconTint(ColorStateList.valueOf(ContextCompat.getColor(this, R.color.bien)));
        vista.resultado.setTextColor(ContextCompat.getColor(this, R.color.tinta));
        vista.resultado.setText(getString(R.string.leccion_bien, textos[Lecciones.explicacion(textos)]));
        Ayuda.marcar(vista.resultado, vista.resultado.getText());
        Sonidos.tocar(this, Sonidos.LOGRO);
        Confeti.lanzar(this);
        String codigo = codigos[leccion];
        completar(codigo);
        // Más vídeos del tema en Aprende (el de la lección ya se ha ofrecido antes de la pregunta).
        vista.secundario.setVisibility(View.VISIBLE);
        vista.secundario.setText(R.string.leccion_video);
        vista.secundario.setOnClickListener(v -> AprendeActivity.abrir(this, codigo));
        boolean ultima = leccion == codigos.length - 1;
        vista.siguiente.setVisibility(View.VISIBLE);
        vista.siguiente.setIcon(null); // el del vídeo, si lo había, no pinta nada aquí
        vista.siguiente.setText(ultima ? R.string.leccion_probar : R.string.leccion_otra);
        vista.siguiente.setOnClickListener(v -> empezar(leccion + 1, 0));
    }

    /**
     * Acertar la pregunta es haber leído la lección entera: la primera vez da 15 puntos de nivel (el
     * servidor no los da dos veces). Solo el hijo; sin red, se queda sin puntos y no pasa nada.
     */
    private void completar(String codigo) {
        SesionGuardada sesion = Navegacion.app(this).almacen().sesion();
        if (sesion == null || sesion.esAdulto()) {
            return;
        }
        var cliente = Navegacion.app(this).cliente();
        cliente.enviar(cliente.api().completarLeccion(sesion.familiaId, sesion.miembroId, codigo),
                new es.upm.tfg.app.datos.ClienteApi.Resultado<Dto.Leccion>() {
                    @Override
                    public void ok(Dto.Leccion r) {
                        if (r.puntos > 0 && r.progreso != null) {
                            // Ya se avisa aquí: el Inicio no lo vuelve a contar.
                            PuntosNivel.recordar(LeccionActivity.this, sesion.familiaId + "-" + sesion.miembroId,
                                    r.progreso.experiencia);
                            PuntosNivel.ganados(LeccionActivity.this, r.puntos,
                                    getString(R.string.leccion_puntos_motivo));
                        }
                    }

                    @Override
                    public void error(es.upm.tfg.app.datos.ErrorApi error) {
                        // Sin red o la mecánica ya no está abierta: la lección vale igual.
                    }
                });
    }

    @Override
    public boolean onSupportNavigateUp() {
        finish();
        return true;
    }
}
