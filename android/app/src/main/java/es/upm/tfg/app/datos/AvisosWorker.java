package es.upm.tfg.app.datos;

import android.Manifest;
import android.app.NotificationChannel;
import android.app.NotificationManager;
import android.app.PendingIntent;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.PackageManager;
import android.os.Build;

import androidx.annotation.NonNull;
import androidx.core.app.NotificationCompat;
import androidx.core.app.NotificationManagerCompat;
import androidx.core.content.ContextCompat;
import androidx.work.Constraints;
import androidx.work.ExistingPeriodicWorkPolicy;
import androidx.work.NetworkType;
import androidx.work.PeriodicWorkRequest;
import androidx.work.WorkManager;
import androidx.work.Worker;
import androidx.work.WorkerParameters;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.concurrent.TimeUnit;

import es.upm.tfg.app.R;
import es.upm.tfg.app.TfgApp;
import es.upm.tfg.app.ui.InicioActivity;

/**
 * Avisos sin servicios de terceros (ni Firebase ni identificadores del móvil en el servidor): cada
 * 15 minutos, si hay red, WorkManager pregunta a {@code GET /avisos} qué ha pasado desde la última
 * vez y enseña una notificación local por cada aviso nuevo. Es el mínimo que permite Android para un
 * trabajo periódico; a cambio, el aviso puede llegar unos minutos tarde.
 */
public class AvisosWorker extends Worker {

    static final String TRABAJO = "avisos";
    static final String CANAL = "avisos";
    private static final String PREFS = "avisos";

    public AvisosWorker(@NonNull Context contexto, @NonNull WorkerParameters parametros) {
        super(contexto, parametros);
    }

    /** Programa la consulta periódica (si ya estaba programada, la deja como está). */
    public static void programar(Context contexto) {
        PeriodicWorkRequest trabajo = new PeriodicWorkRequest.Builder(AvisosWorker.class, 15, TimeUnit.MINUTES)
                .setConstraints(new Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
                .build();
        WorkManager.getInstance(contexto).enqueueUniquePeriodicWork(TRABAJO, ExistingPeriodicWorkPolicy.KEEP, trabajo);
    }


    @NonNull
    @Override
    public Result doWork() {
        TfgApp app = (TfgApp) getApplicationContext();
        AlmacenTokens.SesionGuardada sesion = app.almacen().sesion();
        if (sesion == null) {
            return Result.success();
        }
        SharedPreferences prefs = app.getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        // Por miembro: si en el móvil entra otra persona, empieza a contar desde ese momento.
        String claveDesde = "desde_" + sesion.miembroId;
        String claveVistos = "vistos_" + sesion.miembroId;
        // La primera vez, lo de los últimos 15 minutos (desde que entró), no todo lo antiguo.
        String desde = prefs.getString(claveDesde, Instant.now().minus(15, ChronoUnit.MINUTES).toString());
        try {
            retrofit2.Response<List<Dto.Aviso>> r = app.cliente().api().listarAvisos(sesion.familiaId, desde).execute();
            if (!r.isSuccessful() || r.body() == null) {
                return r.code() >= 500 ? Result.retry() : Result.success();
            }
            List<String> vistos = new ArrayList<>(prefs.getStringSet(claveVistos, new LinkedHashSet<>()));
            List<Dto.Aviso> nuevos = Avisos.nuevos(r.body(), vistos);
            for (Dto.Aviso a : nuevos) {
                notificar(app, a);
            }
            prefs.edit().putString(claveDesde, Avisos.ultimo(r.body(), desde))
                    .putStringSet(claveVistos, Avisos.recordar(vistos, nuevos)).apply();
            return Result.success();
        } catch (java.io.IOException e) {
            return Result.retry();
        }
    }

    private static void notificar(Context contexto, Dto.Aviso a) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && ContextCompat.checkSelfPermission(contexto,
                Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            return;
        }
        crearCanal(contexto);
        Intent abrir = new Intent(contexto, InicioActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK);
        PendingIntent alPulsar = PendingIntent.getActivity(contexto, 0, abrir, PendingIntent.FLAG_IMMUTABLE);
        NotificationCompat.Builder n = new NotificationCompat.Builder(contexto, CANAL)
                .setSmallIcon(R.drawable.ic_moneda)
                .setContentTitle(a.titulo)
                .setContentText(a.texto)
                .setStyle(new NotificationCompat.BigTextStyle().bigText(a.texto))
                .setContentIntent(alPulsar)
                .setAutoCancel(true);
        NotificationManagerCompat.from(contexto).notify(a.clave.hashCode(), n.build());
    }

    private static void crearCanal(Context contexto) {
        NotificationChannel canal = new NotificationChannel(CANAL, contexto.getString(R.string.canal_avisos),
                NotificationManager.IMPORTANCE_DEFAULT);
        canal.setDescription(contexto.getString(R.string.canal_avisos_descripcion));
        contexto.getSystemService(NotificationManager.class).createNotificationChannel(canal);
    }
}
