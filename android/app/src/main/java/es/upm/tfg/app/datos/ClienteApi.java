package es.upm.tfg.app.datos;

import java.io.IOException;

import com.google.gson.Gson;

import okhttp3.Authenticator;
import okhttp3.MediaType;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.RequestBody;
import okhttp3.Response;
import okhttp3.ResponseBody;
import okhttp3.Route;
import retrofit2.Call;
import retrofit2.Callback;
import retrofit2.Retrofit;
import retrofit2.converter.gson.GsonConverterFactory;

/**
 * Cliente HTTP de la API. Gestiona los dos tokens de la sesión:
 *
 * <ul>
 * <li>El token de acceso (JWT de 15 minutos) solo se guarda en memoria y va en cada petición en
 * la cabecera {@code Authorization}.</li>
 * <li>Cuando la API responde 401 porque ha caducado, el {@link Authenticator} de OkHttp lo
 * renueva con el token de refresco (POST /sesiones, tipo TOKEN_REFRESCO) y repite la petición.
 * Así la sesión sobrevive a cerrar la app sin pedir otra vez la contraseña. Si el servidor rechaza
 * el token de refresco (dispositivo revocado), se borra la sesión.</li>
 * </ul>
 *
 * <p>No depende de Android, para poder probarlo en la JVM con MockWebServer.</p>
 */
public class ClienteApi {

    private static final MediaType JSON = MediaType.get("application/json; charset=utf-8");

    private final String urlBase;
    private final AlmacenTokens almacen;
    private final Gson gson = new Gson();
    private final OkHttpClient http;
    private final OkHttpClient httpSinRenovar;
    private final Api api;
    private volatile String tokenAcceso;

    public ClienteApi(String urlBase, AlmacenTokens almacen) {
        this.urlBase = urlBase.endsWith("/") ? urlBase : urlBase + "/";
        this.almacen = almacen;
        this.httpSinRenovar = new OkHttpClient();
        this.http = httpSinRenovar.newBuilder()
                .addInterceptor(cadena -> {
                    Request peticion = cadena.request();
                    String token = tokenAcceso;
                    if (token != null && peticion.header("Authorization") == null) {
                        peticion = peticion.newBuilder().header("Authorization", "Bearer " + token).build();
                    }
                    return cadena.proceed(peticion);
                })
                .authenticator(new Renovador())
                .build();
        this.api = new Retrofit.Builder()
                .baseUrl(this.urlBase)
                .client(http)
                .addConverterFactory(GsonConverterFactory.create(gson))
                .build()
                .create(Api.class);
    }

    public Api api() {
        return api;
    }

    /** Guarda la sesión recién creada (login o vinculación) y empieza a usar su token. */
    public void iniciar(Dto.Sesion sesion) {
        almacen.guardar(sesion);
        tokenAcceso = sesion.tokenAcceso;
    }

    public void olvidarSesion() {
        tokenAcceso = null;
        almacen.borrar();
    }

    /** Ejecuta la llamada en este hilo y traduce los errores. En la app se usa {@link #enviar}. */
    public <T> T ejecutar(Call<T> llamada) throws ErrorApi {
        try {
            retrofit2.Response<T> r = llamada.execute();
            if (r.isSuccessful()) {
                return r.body();
            }
            throw error(r);
        } catch (IOException e) {
            throw sinConexion();
        }
    }

    /** Ejecuta la llamada en segundo plano; Retrofit devuelve el resultado en el hilo principal. */
    public <T> void enviar(Call<T> llamada, Resultado<T> resultado) {
        llamada.enqueue(new Callback<T>() {
            @Override
            public void onResponse(Call<T> c, retrofit2.Response<T> r) {
                if (r.isSuccessful()) {
                    resultado.ok(r.body());
                } else {
                    resultado.error(error(r));
                }
            }

            @Override
            public void onFailure(Call<T> c, Throwable t) {
                resultado.error(sinConexion());
            }
        });
    }

    public interface Resultado<T> {
        void ok(T valor);

        void error(ErrorApi error);
    }

    /** Convierte la respuesta de error (application/problem+json) en un ErrorApi. */
    ErrorApi error(retrofit2.Response<?> r) {
        if (r.code() == 401) {
            return new ErrorApi(ErrorApi.NO_AUTENTICADO, "Tu sesión ha caducado");
        }
        try (ResponseBody cuerpo = r.errorBody()) {
            Dto.Problema p = cuerpo == null ? null : gson.fromJson(cuerpo.charStream(), Dto.Problema.class);
            if (p != null && p.codigo != null) {
                return new ErrorApi(p.codigo, p.detail != null ? p.detail : p.title);
            }
        } catch (RuntimeException e) {
            // Cuerpo que no es un Problema: se responde con el genérico de abajo.
        }
        // Sin el código HTTP en el texto: no le dice nada a una familia (queda en codigo()).
        return new ErrorApi("ERROR_" + r.code(), r.code() >= 500
                ? "Algo ha fallado en el servidor. Prueba otra vez dentro de un rato."
                : "No se ha podido hacer. Actualiza la pantalla y prueba otra vez.");
    }

    private static ErrorApi sinConexion() {
        return new ErrorApi(ErrorApi.SIN_CONEXION, "No hay conexión con el servidor");
    }

    /**
     * Se ejecuta cuando una respuesta es 401. Está sincronizado para que, si varias peticiones
     * caducan a la vez, solo una renueve el token (el de refresco se rota en cada uso y el segundo
     * intento con el mismo token fallaría).
     */
    private final class Renovador implements Authenticator {

        @Override
        public Request authenticate(Route ruta, Response respuesta) throws IOException {
            if (respuesta.priorResponse() != null || respuesta.request().url().encodedPath().endsWith("/sesiones")) {
                return null; // ya se reintentó una vez, o era el propio login
            }
            synchronized (this) {
                String usado = respuesta.request().header("Authorization");
                String actual = tokenAcceso;
                if (actual != null && !("Bearer " + actual).equals(usado)) {
                    return conToken(respuesta.request(), actual); // otro hilo ya lo renovó
                }
                return renovar() ? conToken(respuesta.request(), tokenAcceso) : null;
            }
        }

        private boolean renovar() throws IOException {
            String refresco = almacen.tokenRefresco();
            if (refresco == null) {
                return false;
            }
            Request peticion = new Request.Builder()
                    .url(urlBase + "sesiones")
                    .post(RequestBody.create(gson.toJson(Dto.PeticionSesion.conTokenRefresco(refresco)), JSON))
                    .build();
            try (Response r = httpSinRenovar.newCall(peticion).execute()) {
                if (r.isSuccessful() && r.body() != null) {
                    iniciar(gson.fromJson(r.body().charStream(), Dto.Sesion.class));
                    return true;
                }
                if (r.code() == 401 || r.code() == 410) {
                    olvidarSesion(); // dispositivo revocado o token ya usado: hay que volver a entrar
                }
                return false;
            }
        }

        private Request conToken(Request peticion, String token) {
            return peticion.newBuilder().header("Authorization", "Bearer " + token).build();
        }
    }
}
